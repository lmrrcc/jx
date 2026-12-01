package jx.maven;

import java.nio.file.*;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class FastDevelopmentTest {
    @TempDir Path root;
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
