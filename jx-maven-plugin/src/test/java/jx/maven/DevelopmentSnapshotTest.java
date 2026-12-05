package jx.maven;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class DevelopmentSnapshotTest {
    @TempDir Path root;

    @Test void aRenameDuringTraversalDiscardsTheScanAndTheNextScanCapturesTheNewSources() throws Exception {
        Path old = root.resolve("Label.java"), renamed = root.resolve("Renamed.java");
        Files.writeString(old, "class Label {}");
        var published = DevelopmentSnapshot.read(List.of(root));
        Files.move(old, renamed);
        Files.writeString(renamed, "class Renamed {}");
        var missing = new NoSuchFileException(old.toString());
        var closed = new AtomicBoolean();
        // Files.walk reports failures from lazy iteration as UncheckedIOException.
        // Supply one valid entry first, then the directory entry removed by an editor.
        assertSame(missing, assertThrows(NoSuchFileException.class, () ->
                DevelopmentSnapshot.read(List.of(root), ignored -> interruptedWalk(renamed, missing, closed))));
        assertTrue(closed.get());
        assertEquals(1, published.files().size());
        assertTrue(published.files().containsKey(old));
        assertFalse(published.files().containsKey(renamed));

        var recovered = DevelopmentSnapshot.read(List.of(root));
        assertEquals(1, recovered.files().size());
        assertFalse(recovered.files().containsKey(old));
        assertEquals(DevelopmentSnapshot.hash(Files.readAllBytes(renamed)), recovered.files().get(renamed));
        assertEquals(DevelopmentSnapshot.Change.JAVA, recovered.changeFrom(published, root.resolve("web")));
        assertNotEquals(published.revision(), recovered.revision());
    }

    @Test void aPersistentFilesystemFailureIsPreservedInsteadOfBecomingAnEmptyOrPartialSnapshot() throws Exception {
        Path source = root.resolve("App.java");
        Files.writeString(source, "class App {}");
        var denied = new AccessDeniedException(root.resolve("private").toString());
        var closed = new AtomicBoolean();
        assertSame(denied, assertThrows(AccessDeniedException.class, () ->
                DevelopmentSnapshot.read(List.of(root), ignored -> interruptedWalk(source, denied, closed))));
        assertTrue(closed.get());
    }

    private static Stream<Path> interruptedWalk(Path first, IOException failure, AtomicBoolean closed) {
        return Stream.concat(Stream.of(first), Stream.<Path>generate(() -> {
            throw new UncheckedIOException(failure);
        })).onClose(() -> closed.set(true));
    }
}
