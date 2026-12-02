package jx.maven;

import java.nio.file.*;
import java.util.Set;
import org.apache.maven.model.io.xpp3.MavenXpp3Reader;
import org.apache.maven.project.MavenProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class FastDevelopmentTest {
    @TempDir Path root;
    private MavenProject todoProject() throws Exception {
        Path example = Path.of("../examples/todo-app/pom.xml").toAbsolutePath().normalize();
        try (var input = Files.newBufferedReader(example)) {
            var project = new MavenProject(new MavenXpp3Reader().read(input));
            project.setFile(root.resolve("pom.xml").toFile());
            project.getProperties().setProperty("maven.compiler.release", "25");
            project.getBuild().setSourceDirectory(root.resolve("src/main/java").toString());
            return project;
        }
    }
    @Test void frameworkRecordCodecsAndWebPackagingUseThePersistentWorker() throws Exception {
        var project = todoProject();
        assertNull(FastDevelopment.unsupported(project));
        assertEquals(java.util.List.of("jx.example.contract.Todo", "jx.example.contract.SessionInfo"), FastDevelopment.contractTypes(project));
        var execution = project.getBuildPlugins().stream().filter(p -> p.getArtifactId().equals("jx-maven-plugin"))
                .findFirst().orElseThrow().getExecutions().getFirst();
        var config = (org.codehaus.plexus.util.xml.Xpp3Dom) execution.getConfiguration();
        var output = new org.codehaus.plexus.util.xml.Xpp3Dom("contractOutputDirectory");
        output.setValue(root.resolve("custom-output").toString()); config.addChild(output);
        assertEquals("custom record-codecs configuration or output", FastDevelopment.unsupported(project));
    }
    @Test void customGeneratorsRemainExplicitlyUnsupported() throws Exception {
        var project = todoProject();
        var execution = project.getBuildPlugins().stream().filter(p -> p.getArtifactId().equals("jx-maven-plugin"))
                .findFirst().orElseThrow().getExecutions().getFirst();
        execution.getGoals().add("custom-generator");
        assertEquals("requires one standalone record-codecs execution", FastDevelopment.unsupported(project));
    }
    @Test void authoredCheckpointsRequireTheNeutralEntryAndItsApplicationMain() throws Exception {
        var project = todoProject();
        var teavm = project.getBuildPlugins().stream().filter(p -> p.getArtifactId().equals("teavm-maven-plugin"))
                .findFirst().orElseThrow();
        var config = (org.codehaus.plexus.util.xml.Xpp3Dom) teavm.getConfiguration();
        config.getChild("mainClass").setValue(BrowserBootstrap.ENTRY);
        assertEquals("generated TeaVM entry requires jx.browserMainClass", FastDevelopment.unsupported(project));
        project.getProperties().setProperty("jx.browserMainClass", "example.Application");
        assertNull(FastDevelopment.unsupported(project));
        project.getProperties().setProperty("jx.browserMainClass", BrowserBootstrap.ENTRY);
        assertEquals("class checkpoint bootstrap requires a valid application main and the generated TeaVM entry",
                FastDevelopment.unsupported(project));
    }
    @Test void canonicalHttpClientUsesTheWorkerButSpringAndCustomOutputsDoNot() throws Exception {
        try (var input = Files.newBufferedReader(Path.of("../examples/fullstack-starter/web/pom.xml"))) {
            var project = new MavenProject(new MavenXpp3Reader().read(input));
            project.setFile(root.resolve("pom.xml").toFile());
            project.getProperties().setProperty("maven.compiler.release", "25");
            project.getBuild().setSourceDirectory(root.resolve("src/main/java").toString());
            assertNull(FastDevelopment.unsupported(project));
            assertEquals(java.util.List.of("org.example.starter.contract.GreetingApi"), FastDevelopment.apiTypes(project));
            var execution = project.getBuildPlugins().stream().filter(p -> p.getArtifactId().equals("jx-maven-plugin"))
                    .findFirst().orElseThrow().getExecutions().getFirst();
            var config = (org.codehaus.plexus.util.xml.Xpp3Dom) execution.getConfiguration();
            config.getChild("apiTarget").setValue("spring");
            assertEquals("fast HTTP generation requires the browser target", FastDevelopment.unsupported(project));
            config.getChild("apiTarget").setValue("browser");
            config.addChild(new org.codehaus.plexus.util.xml.Xpp3Dom("apiOutputDirectory"));
            assertEquals("custom http-apis configuration or output", FastDevelopment.unsupported(project));
        }
    }
    @Test void bytecodeIdentityPreservesDatesAndReportsChangedOrDeletedClasses() throws Exception {
        Path stage = Files.createDirectory(root.resolve("stage")), classes = Files.createDirectory(root.resolve("classes"));
        Files.writeString(stage.resolve("App.class"), "first");
        assertEquals(new DevWorker.ClassChanges(Set.of("App"), false), DevWorker.synchronizeClasses(stage, classes));
        var original = Files.getLastModifiedTime(classes.resolve("App.class"));
        assertEquals(new DevWorker.ClassChanges(Set.of(), false), DevWorker.synchronizeClasses(stage, classes));
        assertEquals(original, Files.getLastModifiedTime(classes.resolve("App.class")));
        Files.writeString(stage.resolve("App.class"), "other");
        Files.setLastModifiedTime(stage.resolve("App.class"), original);
        assertEquals(new DevWorker.ClassChanges(Set.of("App"), false), DevWorker.synchronizeClasses(stage, classes));
        Files.delete(stage.resolve("App.class"));
        assertEquals(new DevWorker.ClassChanges(Set.of(), true), DevWorker.synchronizeClasses(stage, classes));
        assertFalse(Files.exists(classes.resolve("App.class")));
    }
    @Test void protocolRejectsOversizedTruncatedAndInvalidRevisionFrames() throws Exception {
        var request = new DevProtocol.Request("a".repeat(64), "b".repeat(64));
        assertEquals(request, DevProtocol.JSON.fromJson(DevProtocol.JSON.toJson(request), DevProtocol.Request.class));
        assertThrows(IllegalArgumentException.class, () -> new DevProtocol.Request("bad", "b".repeat(64)));
        assertThrows(java.io.IOException.class, () -> DevProtocol.line(new java.io.StringReader("x".repeat(262145))));
        assertThrows(java.io.EOFException.class, () -> DevProtocol.line(new java.io.StringReader("{}")));
    }
}
