package jx.maven;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import jx.compiler.references.ReferenceJavaGenerator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class ReferenceSourcesOwnershipTest {
    @TempDir Path temporary;
    private static final String HEADER = "// Generated from verified JX producer metadata. Do not edit.\n";
    private static ReferenceJavaGenerator.Source source(String name) {
        return new ReferenceJavaGenerator.Source(Path.of("example/" + name + ".java"), HEADER + "package example; public final class " + name + " {}\n");
    }
    @Test void updatesAndRemovesOnlyItsOwnedSourcesLeavingOtherFilesUntouched() throws Exception {
        Path root = Files.createDirectories(temporary.resolve("project"));
        Path build = root.resolve("target"), generated = build.resolve("generated-sources/references");
        ReferenceSourcesMojo.writeSources(root, build, generated, List.of(source("First"), source("Second")));
        Path unrelated = generated.resolve("User.java"); Files.writeString(unrelated, "class User {}\n");
        byte[] ownership = Files.readAllBytes(generated.resolve(".jx-reference-sources"));
        ReferenceSourcesMojo.writeSources(root, build, generated, List.of(source("Second"), source("First")));
        assertArrayEquals(ownership, Files.readAllBytes(generated.resolve(".jx-reference-sources")));
        ReferenceSourcesMojo.writeSources(root, build, generated, List.of(source("Second")));
        assertFalse(Files.exists(generated.resolve("example/First.java")));
        assertTrue(Files.exists(generated.resolve("example/Second.java")));
        assertEquals("class User {}\n", Files.readString(unrelated));
        ReferenceSourcesMojo.writeSources(root, build, generated, List.of());
        assertFalse(Files.exists(generated.resolve("example/Second.java")));
        assertTrue(Files.exists(unrelated));
    }
    @Test void neverAdoptsOrOverwritesUserFilesOrAnUnrecognizedOwnershipLedger() throws Exception {
        Path root = Files.createDirectories(temporary.resolve("project"));
        Path build = root.resolve("target"), generated = build.resolve("generated");
        Files.createDirectories(generated.resolve("example"));
        Path user = generated.resolve("example/First.java"); Files.writeString(user, "// user file\n");
        assertThrows(IOException.class, () -> ReferenceSourcesMojo.writeSources(root, build, generated, List.of(source("First"))));
        assertEquals("// user file\n", Files.readString(user));
        Files.writeString(generated.resolve(".jx-reference-sources"), "unknown-v2\n");
        assertThrows(IOException.class, () -> ReferenceSourcesMojo.writeSources(root, build, generated, List.of()));
        assertTrue(Files.exists(user));
    }
    @Test void changedOwnedHeaderPreventsDeletionAndReplacement() throws Exception {
        Path root = Files.createDirectories(temporary.resolve("project"));
        Path build = root.resolve("target"), generated = build.resolve("generated");
        ReferenceSourcesMojo.writeSources(root, build, generated, List.of(source("First")));
        Path modified = generated.resolve("example/First.java"); Files.writeString(modified, "// now maintained by the user\n");
        assertThrows(IOException.class, () -> ReferenceSourcesMojo.writeSources(root, build, generated, List.of()));
        assertThrows(IOException.class, () -> ReferenceSourcesMojo.writeSources(root, build, generated, List.of(source("First"))));
        assertEquals("// now maintained by the user\n", Files.readString(modified));
    }
    @Test void invalidOutputAndSymlinkEscapesFailBeforeWritingOrDeleting() throws Exception {
        Path root = Files.createDirectories(temporary.resolve("project"));
        Path build = root.resolve("target"), outside = temporary.resolve("outside");
        assertThrows(IOException.class, () -> ReferenceSourcesMojo.writeSources(root, build, outside.resolve("generated"), List.of(source("First"))));
        assertFalse(Files.exists(outside));
        Files.createDirectories(outside); Files.createDirectories(build);
        Files.createSymbolicLink(build.resolve("linked"), outside);
        assertThrows(IOException.class, () -> ReferenceSourcesMojo.writeSources(root, build, build.resolve("linked/generated"), List.of(source("First"))));
        assertFalse(Files.exists(outside.resolve("generated")));
    }
    @Test void neverDeletesAnOwnedPathReplacedWithADanglingUserLink() throws Exception {
        Path root = Files.createDirectories(temporary.resolve("project"));
        Path build = root.resolve("target"), generated = build.resolve("generated");
        ReferenceSourcesMojo.writeSources(root, build, generated, List.of(source("First")));
        Path owned = generated.resolve("example/First.java"), missing = temporary.resolve("user-source-not-present.java");
        Files.delete(owned);
        Files.createSymbolicLink(owned, missing);
        assertThrows(IOException.class, () -> ReferenceSourcesMojo.writeSources(root, build, generated, List.of()));
        assertTrue(Files.isSymbolicLink(owned));
        assertEquals(missing, Files.readSymbolicLink(owned));
    }
}
