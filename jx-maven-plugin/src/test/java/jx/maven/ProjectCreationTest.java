package jx.maven;

import java.nio.file.*;
import java.util.*;
import org.apache.maven.model.io.xpp3.MavenXpp3Reader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class ProjectCreationTest {
    @TempDir Path root;
    private static final ProjectCreation.Coordinates CUSTOM =
            new ProjectCreation.Coordinates("com.acme", "demo", "com.acme.hello", "0.1.0-SNAPSHOT");

    @Test void generatesIndependentRenamedReactorAndLockedToolsWithoutRunningAnything() throws Exception {
        Path project = new ProjectCreation().create(root.resolve("demo"), CUSTOM);
        try (var input = Files.newBufferedReader(project.resolve("pom.xml"))) {
            var model = new MavenXpp3Reader().read(input);
            assertEquals("com.acme", model.getGroupId());
            assertEquals("demo", model.getArtifactId());
            assertNull(model.getParent());
            assertEquals(List.of("contract", "web", "server"), model.getModules());
        }
        for (String module : List.of("contract", "web", "server")) try (var input = Files.newBufferedReader(project.resolve(module + "/pom.xml"))) {
            var model = new MavenXpp3Reader().read(input);
            assertEquals("demo-" + module, model.getArtifactId());
            assertEquals("demo", model.getParent().getArtifactId());
            assertEquals("com.acme", model.getParent().getGroupId());
        }
        assertTrue(Files.readString(project.resolve("contract/src/main/java/com/acme/hello/contract/GreetingApi.java"))
                .contains("@Post(\"/api/greeting\")"));
        assertTrue(Files.readString(project.resolve("package-lock.json")).contains("\"name\": \"demo\""));
        assertTrue(Files.readString(project.resolve(".mvn/wrapper/maven-wrapper.properties")).contains("distributionSha256Sum="));
        assertTrue(Files.isRegularFile(project.resolve("mvnw.cmd")));
        if (Files.getFileStore(project).supportsFileAttributeView("posix")) assertTrue(Files.isExecutable(project.resolve("mvnw")));
        assertFalse(Files.exists(project.resolve("node_modules")));
        assertFalse(Files.exists(project.resolve("web/target")));
        var twin = new ProjectCreation().create(Files.createDirectory(root.resolve("empty")), CUSTOM);
        try (var files = Files.walk(project)) {
            for (Path file : files.filter(Files::isRegularFile).toList())
                assertEquals(-1, Files.mismatch(file, twin.resolve(project.relativize(file))), file.toString());
        }
        try (var files = Files.list(root)) { assertEquals(Set.of("demo", "empty"), new HashSet<>(files.map(p -> p.getFileName().toString()).toList())); }
    }

    @Test void canonicalExampleAndBundledTemplateAreTheSameBytes() throws Exception {
        var identity = new ProjectCreation.Coordinates("org.example", "jx-starter", "org.example.starter", "0.1.0-SNAPSHOT");
        Path source = Path.of("../examples/fullstack-starter").toAbsolutePath().normalize();
        var rendered = new ProjectCreation().render(identity);
        for (var entry : rendered.entrySet()) assertEquals(Files.readString(source.resolve(entry.getKey())), entry.getValue(), entry.getKey().toString());
        assertTrue(rendered.containsKey(Path.of("web/src/main/jx/org/example/starter/web/App.jx")));
        assertTrue(rendered.containsKey(Path.of("server/src/test/java/org/example/starter/server/GreetingHttpTest.java")));
    }

    @Test void rejectsNonemptySymlinkAndInvalidCoordinatesWithoutTouchingUserFiles() throws Exception {
        Path occupied = Files.createDirectory(root.resolve("occupied"));
        Files.writeString(occupied.resolve("user.txt"), "keep");
        assertThrows(java.io.IOException.class, () -> new ProjectCreation().create(occupied, CUSTOM));
        assertEquals("keep", Files.readString(occupied.resolve("user.txt")));
        Path link = Files.createSymbolicLink(root.resolve("link"), occupied);
        assertThrows(java.io.IOException.class, () -> new ProjectCreation().create(link, CUSTOM));
        assertTrue(Files.isSymbolicLink(link));
        for (String name : List.of("../escape", "/absolute", "a/b", "a\\b", "bad\"name", "NUL"))
            assertThrows(IllegalArgumentException.class, () -> new ProjectCreation.Coordinates("com.acme", name, "com.acme", "0.1.0-SNAPSHOT"));
        for (String name : List.of("a.class", "java.demo", "a..b", "../escape", "a;import evil"))
            assertThrows(IllegalArgumentException.class, () -> new ProjectCreation.Coordinates("com.acme", "demo", name, "0.1.0-SNAPSHOT"));
    }
}
