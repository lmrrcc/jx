package jx.maven;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.List;
import org.apache.maven.project.MavenProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class DevelopmentSessionTest {
    @TempDir Path root;
    @Test void onlyAnExplicitLoadedDescendantModuleCanBeSelected() throws Exception {
        var parent = project(root);
        var child = project(Files.createDirectory(root.resolve("web")));
        parent.getProperties().setProperty("jx.webModule", "web");
        assertSame(child, SpringDevelopment.module(parent, List.of(parent, child), root, "jx.webModule"));
        assertThrows(IOException.class, () -> SpringDevelopment.module(parent, List.of(parent), root, "jx.webModule"));
        parent.getProperties().setProperty("jx.webModule", "../escape");
        assertThrows(IOException.class, () -> SpringDevelopment.module(parent, List.of(parent, child), root, "jx.webModule"));
        assertThrows(IOException.class, () -> SpringDevelopment.module(parent, List.of(parent, child), root, "jx.serverModule"));
    }
    @Test void pipeRejectsOutOfOrderCommandsAndRetainsOnlyOneRequest() throws Exception {
        try (var input = new PipedInputStream(); var parent = new PipedOutputStream(input)) {
            var output = new ByteArrayOutputStream();
            // The owner is a separate inert thread so a rejected protocol cannot interrupt JUnit.
            try (var control = new DevControl(input, new PrintStream(output, true, StandardCharsets.UTF_8), new Thread())) {
                write(parent, new DevSessionProtocol.Request(1, 1, DevSessionProtocol.Action.PAUSE));
                DevSessionProtocol.Request request = null;
                for (int i = 0; i < 100 && request == null; i++) { request = control.poll(); Thread.sleep(5); }
                assertNotNull(request);
                assertEquals(DevSessionProtocol.Action.PAUSE, request.action());
                control.reply(new DevSessionProtocol.Reply(1, 1, DevSessionProtocol.Phase.PAUSED, "", "", 4173, 1));
                assertTrue(output.toString(StandardCharsets.UTF_8).startsWith(DevSessionProtocol.PREFIX));
                write(parent, new DevSessionProtocol.Request(1, 1, DevSessionProtocol.Action.COMMIT));
                for (int i = 0; i < 100 && control.failure() == null; i++) Thread.sleep(5);
                assertNotNull(control.failure());
                assertThrows(IOException.class, control::poll);
            }
        }
    }
    private static void write(OutputStream output, DevSessionProtocol.Request request) throws IOException {
        output.write((DevProtocol.JSON.toJson(request) + "\n").getBytes(StandardCharsets.UTF_8)); output.flush();
    }
    private MavenProject project(Path directory) throws IOException {
        Files.writeString(directory.resolve("pom.xml"), "<project/>");
        var result = new MavenProject(); result.setFile(directory.resolve("pom.xml").toFile()); return result;
    }
}
