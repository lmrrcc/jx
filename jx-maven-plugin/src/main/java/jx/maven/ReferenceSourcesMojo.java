package jx.maven;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import jx.compiler.references.ReferenceArchives;
import jx.compiler.references.ReferenceJavaGenerator;
import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugins.annotations.LifecyclePhase;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;
import org.apache.maven.plugins.annotations.ResolutionScope;
import org.apache.maven.project.MavenProject;

/** Generates typed native-reference factories from already indexed dependency
 * JARs/directories before this consumer's Java compilation. A producer declares
 * its own contracts; this goal never evaluates application initialization. */
@Mojo(name = "reference-sources", defaultPhase = LifecyclePhase.GENERATE_SOURCES,
        requiresDependencyResolution = ResolutionScope.COMPILE, threadSafe = true)
public final class ReferenceSourcesMojo extends AbstractMojo {
    @Parameter(defaultValue = "${project}", readonly = true, required = true) private MavenProject project;
    @Parameter(defaultValue = "${project.build.directory}/generated-sources/jx-references", property = "jx.referenceSources", required = true) private File output;
    @Override public void execute() throws MojoExecutionException {
        try {
            var artifacts = project.getArtifacts().stream().filter(value -> value.getArtifactHandler().isAddedToClasspath()
                            && !"test".equals(value.getScope()) && !"runtime".equals(value.getScope()))
                    .sorted(Comparator.comparing(value -> value.getId())).toList();
            List<ReferenceArchives.Loaded> producers = new ArrayList<>(); List<Path> classpath = new ArrayList<>();
            for (var artifact : artifacts) {
                if (artifact.getFile() == null) throw new IOException("Unresolved reference dependency: " + artifact.getId());
                Path file = artifact.getFile().toPath(); classpath.add(file);
                ReferenceArchives.read(file, artifact.getId()).ifPresent(producers::add);
            }
            var sources = ReferenceJavaGenerator.generate(producers, classpath);
            writeSources(project.getBasedir().toPath(), Path.of(project.getBuild().getDirectory()), output.toPath(), sources);
            project.addCompileSourceRoot(output.getAbsolutePath());
            getLog().info("JX generated " + sources.size() + " typed reference companion(s)");
        } catch (IOException | IllegalArgumentException | IllegalStateException error) {
            throw new MojoExecutionException("Cannot generate typed JX reference sources: " + error.getMessage(), error);
        }
    }
    private static final String HEADER = "jx-reference-java-sources-v1";
    private static final String SOURCE_HEADER = "// Generated from verified JX producer metadata. Do not edit.\n";
    static void writeSources(Path project, Path build, Path directory, List<ReferenceJavaGenerator.Source> sources) throws IOException {
        Path root = project.toRealPath();
        Path spelling = project.toAbsolutePath().normalize();
        Path target = canonicalProjectPath(root, spelling, build), requested = canonicalProjectPath(root, spelling, directory);
        if (!target.startsWith(root) || !requested.startsWith(target) || requested.equals(target)) throw new IOException("Reference sources must be inside the project's build directory");
        Path ancestor = requested;
        while (!Files.exists(ancestor) && !Files.isSymbolicLink(ancestor)) ancestor = ancestor.getParent();
        if (Files.isSymbolicLink(ancestor) || !ancestor.toRealPath().equals(ancestor)) throw new IOException("Reference source directory cannot traverse symbolic links");
        Files.createDirectories(requested);
        Path output = requested.toRealPath();
        Path ownership = output.resolve(".jx-reference-sources");
        if (Files.isSymbolicLink(ownership) || Files.exists(ownership) && Files.size(ownership) > 128 * 1024) throw new IOException("Invalid reference source ownership ledger");
        List<String> lines = Files.exists(ownership) ? Files.readAllLines(ownership, StandardCharsets.UTF_8) : List.of(HEADER);
        if (lines.isEmpty() || !lines.getFirst().equals(HEADER) || lines.size() > 1025) throw new IOException("Unknown reference source ownership");
        Map<Path,Boolean> previous = new LinkedHashMap<>();
        for (String line : lines.subList(1, lines.size())) {
            if (!line.matches("[A-Za-z0-9_-]+")) throw new IOException("Invalid owned source path encoding");
            String decoded = new String(Base64.getUrlDecoder().decode(line), StandardCharsets.UTF_8);
            if (!Base64.getUrlEncoder().withoutPadding().encodeToString(decoded.getBytes(StandardCharsets.UTF_8)).equals(line)) throw new IOException("Noncanonical owned source path");
            Path path = checked(output, Path.of(decoded));
            if (previous.putIfAbsent(path, Boolean.TRUE) != null) throw new IOException("Duplicate owned reference source");
        }
        Map<Path,byte[]> next = new java.util.TreeMap<>(); long total = 0;
        if (sources.size() > 1024) throw new IOException("Too many generated reference source files");
        for (var source : sources) {
            if (!source.content().startsWith(SOURCE_HEADER)) throw new IOException("Unknown reference source generator");
            byte[] bytes = source.content().getBytes(StandardCharsets.UTF_8); total += bytes.length;
            if (total > 16 * 1024 * 1024) throw new IOException("Reference sources exceed 16 MiB");
            Path path = checked(output, source.path());
            if (next.putIfAbsent(path, bytes) != null) throw new IOException("Duplicate generated reference source");
            if (Files.exists(path) && !previous.containsKey(path)) throw new IOException("Refusing to overwrite an unowned source: " + source.path());
        }
        for (Path path : previous.keySet()) {
            if (Files.exists(path)) {
                try (var input = Files.newInputStream(path)) {
                    if (!new String(input.readNBytes(SOURCE_HEADER.length()), StandardCharsets.UTF_8).equals(SOURCE_HEADER))
                        throw new IOException("Owned source header changed; refusing to replace: " + path);
                }
            }
        }
        for (var source : next.entrySet()) ReferenceRegistryGenerator.writeOwned(source.getKey(), source.getValue());
        for (Path path : previous.keySet()) if (!next.containsKey(path)) Files.deleteIfExists(path);
        String contents = HEADER + "\n" + next.keySet().stream().map(path -> Base64.getUrlEncoder().withoutPadding()
                .encodeToString(output.relativize(path).toString().getBytes(StandardCharsets.UTF_8))).collect(java.util.stream.Collectors.joining("\n"));
        if (!next.isEmpty()) contents += "\n";
        ReferenceRegistryGenerator.writeOwned(ownership, contents.getBytes(StandardCharsets.UTF_8));
    }
    private static Path canonicalProjectPath(Path root, Path spelling, Path value) {
        Path normalized = value.toAbsolutePath().normalize();
        return normalized.startsWith(spelling) ? root.resolve(spelling.relativize(normalized)) : normalized;
    }
    private static Path checked(Path output, Path relative) throws IOException {
        if (relative.isAbsolute() || !relative.normalize().equals(relative) || relative.startsWith("..") || !relative.toString().endsWith(".java")) throw new IOException("Invalid owned Java source path");
        Path path = output.resolve(relative), ancestor = path;
        while (!Files.exists(ancestor) && !Files.isSymbolicLink(ancestor)) ancestor = ancestor.getParent();
        if (Files.isSymbolicLink(ancestor) || !ancestor.toRealPath().equals(ancestor)) throw new IOException("Owned reference source traverses a symbolic link");
        return path;
    }
}
