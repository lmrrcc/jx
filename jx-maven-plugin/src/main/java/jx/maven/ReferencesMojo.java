package jx.maven;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import jx.compiler.references.ReferenceArchives;
import jx.compiler.references.ReferenceIndex;
import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugins.annotations.LifecyclePhase;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;
import org.apache.maven.plugins.annotations.ResolutionScope;
import org.apache.maven.project.MavenProject;

/** Index compiled reference declarations into the producer JAR. With explicit
 * module bindings, verify dependency JAR indexes and generate a bounded consumer
 * manifest/bridge registry. No producer or dependency classes are loaded. */
@Mojo(name = "references", defaultPhase = LifecyclePhase.PROCESS_CLASSES,
        requiresDependencyResolution = ResolutionScope.COMPILE, threadSafe = true)
public final class ReferencesMojo extends AbstractMojo {
    @Parameter(defaultValue = "${project}", readonly = true, required = true) private MavenProject project;
    @Parameter(defaultValue = "${project.build.outputDirectory}", readonly = true, required = true) private File classes;
    @Parameter(defaultValue = "${project.build.directory}/jx/references", property = "jx.referenceOutput", required = true) private File output;
    @Parameter(defaultValue = "${maven.multiModuleProjectDirectory}", property = "jx.referenceRoot", required = true) private File root;
    @Parameter(property = "jx.referenceBuild") private String referenceBuild;
    @Parameter private List<ReferenceModule> referenceModules = List.of();
    @Override public void execute() throws MojoExecutionException {
        try {
            var own = ReferenceArchives.scanDirectory(classes.toPath());
            Path descriptor = classes.toPath().resolve(ReferenceIndex.RESOURCE);
            Path ancestor = descriptor.getParent().toAbsolutePath().normalize();
            while (!Files.exists(ancestor)) ancestor = ancestor.getParent();
            if (!ancestor.toRealPath().startsWith(classes.toPath().toRealPath()))
                throw new IOException("Reference producer index escapes its output directory");
            Files.createDirectories(descriptor.getParent());
            if (!descriptor.getParent().toRealPath().startsWith(classes.toPath().toRealPath()) || Files.isSymbolicLink(descriptor))
                throw new IOException("Reference producer index escapes its output directory");
            if (Files.exists(descriptor)) {
                if (Files.size(descriptor) > ReferenceIndex.MAX_BYTES) throw new IOException("Existing reference index exceeds size limit");
                ReferenceIndex.parse(Files.readAllBytes(descriptor));
            }
            ReferenceRegistryGenerator.writeOwned(descriptor, own.bytes());
            if (referenceModules == null || referenceModules.isEmpty()) {
                getLog().info("JX indexed " + own.entries().size() + " producer reference(s)"); return;
            }
            List<ReferenceArchives.Loaded> sources = new ArrayList<>();
            sources.add(ReferenceArchives.read(classes.toPath(), project.getGroupId() + ":" + project.getArtifactId() + ":" + project.getVersion()).orElseThrow());
            var artifacts = project.getArtifacts().stream().sorted(Comparator.comparing(value -> value.getId())).toList();
            for (var artifact : artifacts) {
                if (artifact.getFile() == null) throw new IOException("Unresolved reference dependency " + artifact.getId());
                ReferenceArchives.read(artifact.getFile().toPath(), artifact.getId()).ifPresent(sources::add);
            }
            var result = new ReferenceRegistryGenerator().generate(referenceBuild, root.toPath(), output.toPath(), referenceModules, sources);
            getLog().info("JX reference manifest: " + result);
        } catch (IOException | IllegalArgumentException | IllegalStateException error) {
            throw new MojoExecutionException("Cannot generate JX reference registry; rebuild stale producer artifacts before bundling", error);
        }
    }
}
