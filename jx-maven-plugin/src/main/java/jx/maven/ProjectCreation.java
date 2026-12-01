package jx.maven;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.*;
import javax.lang.model.SourceVersion;

/** Materializes the bundled canonical example. Generation never starts a process. */
final class ProjectCreation {
    private static final String ROOT = "/templates/react-spring-v1/";
    record Coordinates(String group, String artifact, String packageName, String frameworkVersion) {
        Coordinates {
            Objects.requireNonNull(group); Objects.requireNonNull(artifact);
            Objects.requireNonNull(packageName); Objects.requireNonNull(frameworkVersion);
            if (group.length() > 128 || !group.matches("[A-Za-z][A-Za-z0-9_-]*(?:\\.[A-Za-z][A-Za-z0-9_-]*)*"))
                throw new IllegalArgumentException("groupId must be a dotted Maven coordinate, at most 128 characters");
            if (!artifact.matches("[A-Za-z][A-Za-z0-9_-]{0,63}")
                    || artifact.toUpperCase(Locale.ROOT).matches("CON|PRN|AUX|NUL|COM[1-9]|LPT[1-9]"))
                throw new IllegalArgumentException("artifactId must be a portable 1–64 character project name");
            if (packageName.length() > 192 || !SourceVersion.isName(packageName)
                    || packageName.equals("java") || packageName.startsWith("java."))
                throw new IllegalArgumentException("package must be a valid non-JDK Java package, at most 192 characters");
            if (!frameworkVersion.matches("[0-9]+\\.[0-9]+\\.[0-9]+(?:-[A-Za-z0-9.-]+)?"))
                throw new IllegalArgumentException("Invalid bundled framework version");
        }
    }

    Path create(Path requested, Coordinates coordinates) throws IOException {
        Path absolute = requested.toAbsolutePath().normalize();
        if (absolute.getParent() == null) throw new IOException("A project destination directory is required");
        Path parent = absolute.getParent().toRealPath();
        Path destination = parent.resolve(absolute.getFileName());
        empty(destination);
        var files = render(coordinates);
        Path staging = Files.createTempDirectory(parent, ".jx-create-");
        boolean published = false;
        try {
            for (var entry : files.entrySet()) {
                Path file = staging.resolve(entry.getKey());
                Files.createDirectories(file.getParent());
                Files.writeString(file, entry.getValue(), StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
            }
            if (Files.getFileStore(staging).supportsFileAttributeView("posix"))
                Files.setPosixFilePermissions(staging.resolve("mvnw"), PosixFilePermissions.fromString("rwxr-xr-x"));
            empty(destination);
            // Publish a complete directory on its own filesystem. No non-atomic fallback.
            Files.move(staging, destination, StandardCopyOption.ATOMIC_MOVE);
            published = true;
            return destination;
        } finally {
            if (!published) try (var paths = Files.walk(staging)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
            }
        }
    }

    Map<Path, String> render(Coordinates coordinates) throws IOException {
        String index = resource("template.index");
        var lines = index.lines().toList();
        if (lines.isEmpty() || !lines.getFirst().equals("jx-react-spring-template-v1") || lines.size() > 129)
            throw new IOException("Invalid bundled starter inventory");
        var result = new LinkedHashMap<Path, String>();
        int total = 0;
        for (String name : lines.subList(1, lines.size())) {
            Path relative = safe(name.replace("org/example/starter", coordinates.packageName().replace('.', '/')));
            String original = resource(name);
            String content = original.replace("org.example.starter", coordinates.packageName())
                    .replace("org/example/starter", coordinates.packageName().replace('.', '/'))
                    .replace("<groupId>org.example</groupId>", "<groupId>" + coordinates.group() + "</groupId>")
                    .replace("<artifactId>jx-starter", "<artifactId>" + coordinates.artifact())
                    .replace("\"name\": \"jx-starter\"", "\"name\": \"" + coordinates.artifact() + "\"")
                    .replace("target/jx-starter-server-", "target/" + coordinates.artifact() + "-server-")
                    .replace("<jx.version>0.1.0-SNAPSHOT</jx.version>", "<jx.version>" + coordinates.frameworkVersion() + "</jx.version>");
            if ((total += content.length()) > 2_097_152 || result.putIfAbsent(relative, content) != null)
                throw new IOException("Oversized or duplicate starter output");
        }
        return Collections.unmodifiableMap(result);
    }

    private static Path safe(String name) throws IOException {
        Path path = Path.of(name);
        if (name.length() > 512 || name.isBlank() || name.contains("\\") || path.isAbsolute()
                || !path.normalize().equals(path) || path.startsWith(".."))
            throw new IOException("Invalid starter path: " + name);
        return path;
    }
    private static String resource(String name) throws IOException {
        safe(name);
        try (var input = ProjectCreation.class.getResourceAsStream(ROOT + name)) {
            if (input == null) throw new IOException("Missing bundled starter resource: " + name);
            byte[] bytes = input.readNBytes(1_048_577);
            if (bytes.length > 1_048_576) throw new IOException("Oversized starter resource: " + name);
            return new String(bytes, StandardCharsets.UTF_8);
        }
    }
    private static void empty(Path destination) throws IOException {
        if (!Files.exists(destination, LinkOption.NOFOLLOW_LINKS)) return;
        if (Files.isSymbolicLink(destination) || !Files.isDirectory(destination))
            throw new IOException("Destination must be an absent or empty real directory: " + destination);
        try (var entries = Files.list(destination)) {
            if (entries.findAny().isPresent()) throw new IOException("Refusing non-empty project destination: " + destination);
        }
    }
}
