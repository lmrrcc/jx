package jx.development;

import com.google.gson.Gson;
import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static jx.development.PreviewProtocol.*;
import static org.junit.jupiter.api.Assertions.*;

class PreviewSessionTest {
    @TempDir Path root;
    @Test void oneOwnerImmutableBatchesAndRevisionMatchedCompletionNeverSaveSource() throws Exception {
        Path source = root.resolve("src/main/jx/App.jx"); Files.createDirectories(source.getParent()); Files.writeString(source, "saved");
        try (var session = new PreviewSession(root)) {
            session.phase(Phase.READY);
            try (var first = new PreviewClient(root); var second = new PreviewClient(root)) {
                first.claim();
                assertTrue(assertThrows(IOException.class, second::claim).getMessage().contains("OWNED"));
                var accepted = first.replace(List.of(new Buffer("src/main/jx/App.jx", 1, "unsaved")));
                assertEquals(1, accepted.acceptedRevision()); assertEquals(0, accepted.completedRevision());
                var stale = session.snapshot();
                first.replace(List.of(new Buffer("src/main/jx/App.jx", 2, "newest")));
                session.completed(stale, "a".repeat(64), true, List.of(), "");
                assertEquals(0, first.status().completedRevision());
                var current = session.snapshot();
                var problem = new Problem("src/main/jx/App.jx", 2, 4, "ERROR", "JAVA_PARSE", "invalid source");
                session.completed(current, "b".repeat(64), false, List.of(problem), "Build failed");
                var status = first.status();
                assertEquals(2, status.completedRevision()); assertEquals(Phase.FAILED, status.phase());
                assertEquals(List.of(problem), status.problems());
                assertEquals("saved", Files.readString(source));
                assertTrue(assertThrows(IOException.class, () -> first.replace(List.of(new Buffer("src/main/jx/App.jx", 1, "old"))))
                        .getMessage().contains("STALE"));
                first.release(); assertTrue(session.snapshot().buffers().isEmpty());
                second.claim(); second.release();
                assertThrows(IOException.class, () -> new PreviewSession(root), "A second frontend cannot overwrite this descriptor");
            }
        }
        assertFalse(Files.exists(root.resolve(DISCOVERY)));
        try (var restarted = new PreviewSession(root)) { assertNotNull(restarted.snapshot()); }
    }
    @Test void leasesExpireAndOldOwnerCannotPublishOrClearANewEditor() throws Exception {
        var nanos = new AtomicLong();
        try (var session = new PreviewSession(root, nanos::get)) {
            session.phase(Phase.READY);
            try (var first = new PreviewClient(root); var next = new PreviewClient(root)) {
                first.claim(); first.replace(List.of(new Buffer("src/main/java/New.java", 7, "class New {}")));
                var stale = session.snapshot();
                nanos.set(TimeUnit.SECONDS.toNanos(31));
                assertTrue(session.snapshot().buffers().isEmpty());
                next.claim();
                session.completed(stale, "a".repeat(64), false, List.of(), "stale");
                assertEquals("", next.status().message());
                assertThrows(IOException.class, first::release);
                next.replace(List.of(new Buffer("src/main/java/New.java", 1, "class New {}")));
                assertEquals(1, next.status().acceptedRevision());
            }
        }
    }
    @Test void authenticationOriginAndFilesystemBoundariesAreEnforced() throws Exception {
        try (var session = new PreviewSession(root); var http = HttpClient.newHttpClient()) {
            var descriptor = new Gson().fromJson(Files.readString(root.resolve(DISCOVERY)), Discovery.class);
            assertFalse(descriptor.toString().contains(descriptor.token()));
            String body = new Gson().toJson(new Command(VERSION, Action.CLAIM, "", 0, List.of()));
            assertEquals(401, post(http, descriptor, body, null, null));
            assertEquals(401, post(http, descriptor, body, "wrong", null));
            assertEquals(403, post(http, descriptor, body, descriptor.token(), "https://foreign.example"));
            assertEquals(409, post(http, descriptor, body, descriptor.token(), null), "Startup does not accept previews");
            session.phase(Phase.READY);
            assertEquals(400, post(http, descriptor, "{\"protocol\":2}", descriptor.token(), null));
            try (var client = new PreviewClient(root)) {
                client.claim();
                Path outside = Files.createTempDirectory(root.getParent(), "jx-other-module-");
                try {
                    Files.createDirectories(root.resolve("src/main/jx"));
                    Files.createSymbolicLink(root.resolve("src/main/jx/linked"), outside);
                    assertTrue(assertThrows(IOException.class, () -> client.replace(List.of(new Buffer("src/main/jx/linked/App.jx", 1, "secret"))))
                            .getMessage().contains("PATH"));
                } finally { Files.deleteIfExists(root.resolve("src/main/jx/linked")); Files.delete(outside); }
            }
            if (Files.getFileStore(root).supportsFileAttributeView("posix")) {
                Path file = root.resolve(DISCOVERY);
                Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("rw-r--r--"));
                assertThrows(IOException.class, () -> new PreviewClient(root));
                Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("rw-------"));
            }
        }
    }
    @Test void buffersHaveExplicitPortablePathsAndBoundedContent() {
        for (String path : List.of("../App.jx", "/src/main/jx/App.jx", "src/main/jx/../App.jx",
                "src/main/jx/A:stream.java", "src/main/jx/a\\b.jx", "src/main/jx//App.jx", "pom.xml", "src/main/web/application.js"))
            assertThrows(IllegalArgumentException.class, () -> new Buffer(path, 1, ""), path);
        assertThrows(IllegalArgumentException.class, () -> new Buffer("src/main/jx/App.jx", -1, ""));
        assertThrows(IllegalArgumentException.class, () -> new Buffer("src/main/jx/App.jx", 1, "x".repeat(MAX_TEXT + 1)));
        var buffer = new Buffer("src/main/jx/App.jx", 1, "");
        assertThrows(IllegalArgumentException.class, () -> new Command(VERSION, Action.REPLACE, "a".repeat(64), 1, List.of(buffer, buffer)));
    }
    private static int post(HttpClient client, Discovery descriptor, String body, String token, String origin) throws Exception {
        var builder = HttpRequest.newBuilder(URI.create(descriptor.endpoint())).timeout(Duration.ofSeconds(3))
                .POST(HttpRequest.BodyPublishers.ofString(body));
        if (token != null) builder.header("Authorization", "Bearer " + token);
        if (origin != null) builder.header("Origin", origin);
        return client.send(builder.build(), HttpResponse.BodyHandlers.discarding()).statusCode();
    }
}
