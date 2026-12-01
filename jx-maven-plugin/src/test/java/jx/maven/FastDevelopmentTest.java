package jx.maven;

import java.nio.file.*;
import java.nio.file.attribute.FileTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class FastDevelopmentTest {
    @TempDir Path root;
    @Test void bytecodeIdentityPreservesDatesAndChangedBytesInvalidateTeaVmDates() throws Exception {
        Path stage = Files.createDirectory(root.resolve("stage")), classes = Files.createDirectory(root.resolve("classes"));
        Path cache = Files.createDirectory(root.resolve("cache"));
        Files.writeString(stage.resolve("App.class"), "first");
        DevWorker.synchronizeClasses(stage, classes, cache, 0);
        var original = Files.getLastModifiedTime(classes.resolve("App.class"));
        DevWorker.synchronizeClasses(stage, classes, cache, original.toMillis() + 100);
        assertEquals(original, Files.getLastModifiedTime(classes.resolve("App.class")));
        Files.writeString(stage.resolve("App.class"), "other");
        Files.setLastModifiedTime(stage.resolve("App.class"), original);
        long cacheDate = System.currentTimeMillis() + 1000;
        DevWorker.synchronizeClasses(stage, classes, cache, cacheDate);
        assertTrue(Files.getLastModifiedTime(classes.resolve("App.class")).toMillis() > cacheDate);
        Files.writeString(cache.resolve("owned"), "cache");
        Files.delete(stage.resolve("App.class"));
        DevWorker.synchronizeClasses(stage, classes, cache, cacheDate);
        assertFalse(Files.exists(cache)); assertFalse(Files.exists(classes.resolve("App.class")));
    }
    @Test void protocolRejectsOversizedTruncatedAndInvalidRevisionFrames() throws Exception {
        var request = new DevProtocol.Request("a".repeat(64), "b".repeat(64));
        assertEquals(request, DevProtocol.JSON.fromJson(DevProtocol.JSON.toJson(request), DevProtocol.Request.class));
        assertThrows(IllegalArgumentException.class, () -> new DevProtocol.Request("bad", "b".repeat(64)));
        assertThrows(java.io.IOException.class, () -> DevProtocol.line(new java.io.StringReader("x".repeat(262145))));
        assertThrows(java.io.EOFException.class, () -> DevProtocol.line(new java.io.StringReader("{}")));
    }
}
