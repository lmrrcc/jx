package jx.compiler.references;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaFileObject;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class ReferenceMetadataTest {
    @TempDir Path directory;
    private int compilation;
    private static final String SOURCE = """
            package producer;
            import jx.*;
            @ClientReference(id="producer.panel", module="producer.ui", exportName="Panel", propsSchema="text-v1")
            public final class References {
                static { System.setProperty("jx.reference.metadata.initialized", "unexpected"); }
                private static final WireCodec<String> TEXT = new WireCodec<>() {
                    public String schema() { return "text-v1"; }
                    public String encode(String value) { return value; }
                    public String decode(String value) { return value; }
                };
                @ServerReference(id="producer.read", module="producer.actions", exportName="read",
                        inputSchema="text-v1", outputSchema="text-v1")
                public static final ServerFunction.Contract<String,String> READ =
                        new ServerFunction.Contract<>("producer.read", TEXT, TEXT);
                @ServerReference(id="producer.save", module="producer.actions", exportName="save",
                        inputSchema="text-v1", outputSchema="text-v1")
                public static final ServerFormAction.Contract<String> SAVE =
                        new ServerFormAction.Contract<>("producer.save", TEXT);
                public static final ComponentType<String> JX = new ComponentType<>("Panel", value -> null);
            }
            """;

    @Test void scansRealClassRetainedDeclarationsWithoutExecutingProducerInitialization() throws Exception {
        assertNull(System.getProperty("jx.reference.metadata.initialized"));
        Path classes = compile(SOURCE);
        byte[] owner = Files.readAllBytes(classes.resolve("producer/References.class"));
        var entries = ReferenceScanner.scan(owner);
        assertEquals(3, entries.size());
        assertEquals(ReferenceDescriptor.Kind.FUNCTION, byId(entries, "producer.read").kind());
        assertEquals(ReferenceDescriptor.Kind.FORM, byId(entries, "producer.save").kind());
        var client = byId(entries, "producer.panel");
        assertEquals(ReferenceDescriptor.Kind.CLIENT, client.kind());
        assertEquals("JX", client.member());
        assertEquals("", client.outputSchema());
        assertEquals("Ljx/ComponentType<Ljava/lang/String;>;", client.signature());
        assertEquals("Ljx/ServerFunction$Contract<Ljava/lang/String;Ljava/lang/String;>;",
                byId(entries, "producer.read").signature());
        for (var entry : entries) {
            assertEquals("producer.References", entry.owner());
            assertEquals("producer/References.class", entry.classPath());
            assertEquals(hash(owner), entry.classHash());
        }
        assertEquals(new ReferenceIndex(entries), ReferenceArchives.scanDirectory(classes));
        assertNull(System.getProperty("jx.reference.metadata.initialized"), "Metadata must not initialize producer classes");
    }

    @Test void classDirectoryDigestIncludesNewPathsAndBytesButNeverResourceContents() throws Exception {
        Path classes = compile(SOURCE);
        var initial = ReferenceArchives.snapshot(classes);
        assertTrue(initial.classes() > 0);
        Files.writeString(classes.resolve("private-resource.txt"), "not part of class input");
        assertEquals(initial, ReferenceArchives.snapshot(classes));
        Path added = classes.resolve("NewUnindexed.class");
        Files.copy(classes.resolve("producer/References$1.class"), added);
        var expanded = ReferenceArchives.snapshot(classes);
        assertEquals(initial.classes() + 1, expanded.classes());
        assertNotEquals(initial.sha256(), expanded.sha256());
        Files.delete(added);
        assertEquals(initial, ReferenceArchives.snapshot(classes));
        Files.createSymbolicLink(added, classes.resolve("producer/References.class"));
        assertThrows(IOException.class, () -> ReferenceArchives.snapshot(classes));
    }

    @Test void sourceLessProducerJarPreservesIndexAndArtifactProvenance() throws Exception {
        Path classes = compile(SOURCE);
        var index = ReferenceArchives.scanDirectory(classes);
        assertTrue(ReferenceArchives.read(classes, "producer:unindexed").isEmpty());
        Path resource = classes.resolve(ReferenceIndex.RESOURCE);
        Files.createDirectories(resource.getParent());
        Files.write(resource, index.bytes());
        var fromDirectory = ReferenceArchives.read(classes, "producer:classes").orElseThrow();
        assertEquals(index, fromDirectory.index());
        assertEquals(2, fromDirectory.inputs().size(), "One index and one declaring class, independent of entry count");
        assertEquals(hash(index.bytes()), fromDirectory.descriptorHash());
        Path jar = archive(classes, index.bytes(), Map.of(), List.of());
        try (var zip = new ZipFile(jar.toFile())) {
            assertTrue(zip.stream().noneMatch(entry -> entry.getName().endsWith(".java")));
        }
        var loaded = ReferenceArchives.read(jar, "producer:library:1").orElseThrow();
        assertEquals("producer:library:1", loaded.artifact());
        assertEquals(index, loaded.index());
        assertEquals(hash(index.bytes()), loaded.descriptorHash());
        assertEquals(List.of(new ReferenceArchives.Input(jar.toRealPath(), Files.size(jar), hash(Files.readAllBytes(jar)))),
                loaded.inputs());
        assertThrows(UnsupportedOperationException.class, () -> loaded.inputs().clear());
        assertNull(System.getProperty("jx.reference.metadata.initialized"));
        assertThrows(IllegalArgumentException.class, () -> ReferenceArchives.read(jar, "untrusted\nidentity"));
    }

    @Test void staleForgedAndIncompleteIndexesFailAgainstPackagedDeclarations() throws Exception {
        Path original = compile(SOURCE);
        var index = ReferenceArchives.scanDirectory(original);
        Path rebuilt = compile(SOURCE.replace("\"unexpected\"", "\"different-build\""));
        Path stale = archive(rebuilt, index.bytes(), Map.of(), List.of());
        assertThrows(IOException.class, () -> ReferenceArchives.read(stale, "producer:stale"));

        var forged = new ArrayList<>(index.entries());
        var value = forged.getFirst();
        forged.set(0, new ReferenceDescriptor(value.kind(), "forged.module", value.exportName(), value.id(),
                value.inputSchema(), value.outputSchema(), value.owner(), value.member(), value.signature(), value.classHash()));
        Path forgedJar = archive(original, new ReferenceIndex(forged).bytes(), Map.of(), List.of());
        assertThrows(IOException.class, () -> ReferenceArchives.read(forgedJar, "producer:forged"));

        Path incomplete = archive(original, new ReferenceIndex(index.entries().subList(1, 3)).bytes(), Map.of(), List.of());
        assertThrows(IOException.class, () -> ReferenceArchives.read(incomplete, "producer:partial-owner"));
        Path missing = archive(original, index.bytes(), Map.of(), List.of("producer/References.class"));
        assertThrows(IOException.class, () -> ReferenceArchives.read(missing, "producer:missing"));
        Path wrongClass = archive(original, index.bytes(),
                Map.of("producer/References.class", Files.readAllBytes(original.resolve("producer/References$1.class"))), List.of());
        assertThrows(IOException.class, () -> ReferenceArchives.read(wrongClass, "producer:wrong-owner"));
    }

    @Test void rejectsRawWildcardWrongDescriptorAndNonPublicDeclarations() throws Exception {
        for (String invalid : List.of(
                SOURCE.replace("ServerFunction.Contract<String,String>", "ServerFunction.Contract"),
                SOURCE.replace("ServerFunction.Contract<String,String>", "ServerFunction.Contract<?,String>"),
                SOURCE.replace("ServerFunction.Contract<String,String>", "Object"),
                SOURCE.replace("ComponentType<String> JX", "ComponentType<?> JX"),
                SOURCE.replace("ComponentType<String> JX", "Object JX"),
                SOURCE.replace("public static final ServerFunction.Contract", "private static final ServerFunction.Contract"),
                SOURCE.replace("public static final ServerFunction.Contract", "public static ServerFunction.Contract"),
                SOURCE.replace("public final class References", "final class References"))) {
            Path classes = compile(invalid);
            byte[] bytes = Files.readAllBytes(classes.resolve("producer/References.class"));
            assertThrows(IllegalArgumentException.class, () -> ReferenceScanner.scan(bytes), invalid);
        }
        String nestedWildcard = SOURCE.replace("ServerFunction.Contract<String,String> READ", "ServerFunction.Contract<java.util.List<?>,String> READ")
                .replace("new ServerFunction.Contract<>(\"producer.read\", TEXT, TEXT)", "null");
        Path wildcard = compile(nestedWildcard);
        assertThrows(IllegalArgumentException.class,
                () -> ReferenceScanner.scan(Files.readAllBytes(wildcard.resolve("producer/References.class"))));
        Path mismatchedPath = compile(SOURCE);
        Files.move(mismatchedPath.resolve("producer/References.class"), mismatchedPath.resolve("Renamed.class"));
        assertThrows(IOException.class, () -> ReferenceArchives.scanDirectory(mismatchedPath));
    }

    @Test void indexEncodingIsDeterministicCanonicalAndDefensivelyOwned() throws Exception {
        var entries = ReferenceArchives.scanDirectory(compile(SOURCE)).entries();
        var mutable = new ArrayList<>(entries.reversed());
        var index = new ReferenceIndex(mutable);
        mutable.clear();
        assertEquals(entries, index.entries());
        assertArrayEquals(new ReferenceIndex(entries).bytes(), index.bytes());
        assertEquals(index, ReferenceIndex.parse(index.bytes()));
        assertThrows(UnsupportedOperationException.class, () -> index.entries().clear());
        byte[] callerBytes = index.bytes();
        callerBytes[0] = 'X';
        assertEquals(index, ReferenceIndex.parse(index.bytes()));
        assertEquals(new ReferenceIndex(List.of()), ReferenceIndex.parse(new ReferenceIndex(List.of()).bytes()));

        String canonical = new String(index.bytes(), StandardCharsets.UTF_8);
        assertThrows(IllegalArgumentException.class,
                () -> ReferenceIndex.parse(canonical.replace("jx-references-v1", "jx-references-v2").getBytes(StandardCharsets.UTF_8)));
        assertThrows(IllegalArgumentException.class,
                () -> ReferenceIndex.parse(canonical.substring(0, canonical.length() - 1).getBytes(StandardCharsets.UTF_8)));
        String[] lines = canonical.split("\n");
        String unsorted = lines[0] + "\n" + lines[3] + "\n" + lines[2] + "\n" + lines[1] + "\n";
        assertThrows(IllegalArgumentException.class, () -> ReferenceIndex.parse(unsorted.getBytes(StandardCharsets.UTF_8)));
        assertThrows(IllegalArgumentException.class,
                () -> ReferenceIndex.parse(canonical.replaceFirst("\t", "\t=").getBytes(StandardCharsets.UTF_8)));
        byte[] malformedUtf8 = index.bytes(); malformedUtf8[0] = (byte) 0xff;
        assertThrows(IllegalArgumentException.class, () -> ReferenceIndex.parse(malformedUtf8));
    }

    @Test void rejectsDuplicateAuthorityAndBoundedMetadataOverflow() throws Exception {
        var entry = ReferenceArchives.scanDirectory(compile(SOURCE)).entries().getFirst();
        assertThrows(IllegalArgumentException.class, () -> new ReferenceIndex(List.of(entry, entry)));
        var exportCollision = new ReferenceDescriptor(entry.kind(), entry.module(), entry.exportName(), "producer.other",
                entry.inputSchema(), entry.outputSchema(), entry.owner(), entry.member(), entry.signature(), entry.classHash());
        assertThrows(IllegalArgumentException.class, () -> new ReferenceIndex(List.of(entry, exportCollision)));
        assertThrows(IllegalArgumentException.class,
                () -> new ReferenceIndex(java.util.Collections.nCopies(ReferenceIndex.MAX_ENTRIES + 1, entry)));
        assertThrows(IllegalArgumentException.class, () -> ReferenceIndex.parse(new byte[ReferenceIndex.MAX_BYTES + 1]));
        assertThrows(IllegalArgumentException.class, () -> ReferenceScanner.scan(new byte[ReferenceScanner.MAX_CLASS_BYTES + 1]));
        var largeEntries = new ArrayList<ReferenceDescriptor>();
        for (int i = 0; i < 256; i++) largeEntries.add(new ReferenceDescriptor(entry.kind(), entry.module(),
                "Export" + i, "producer.large-" + i, entry.inputSchema(), entry.outputSchema(), entry.owner(),
                entry.member(), "S".repeat(4096), entry.classHash()));
        var oversizedEncoding = new ReferenceIndex(largeEntries);
        assertThrows(IllegalArgumentException.class, oversizedEncoding::bytes);
        for (String badExport : List.of("default", "__proto__", "prototype", "constructor", "not-an-identifier"))
            assertThrows(IllegalArgumentException.class, () -> new ReferenceDescriptor(entry.kind(), entry.module(), badExport,
                    entry.id(), entry.inputSchema(), entry.outputSchema(), entry.owner(), entry.member(), entry.signature(), entry.classHash()));
        assertThrows(IllegalArgumentException.class, () -> new ReferenceDescriptor(ReferenceDescriptor.Kind.FORM,
                "producer.actions", "save", "producer.save", "state-v1", "state-v2", entry.owner(), "SAVE", entry.signature(), entry.classHash()));
        Path classes = compile(SOURCE);
        Path oversized = archive(classes, new byte[ReferenceIndex.MAX_BYTES + 1], Map.of(), List.of());
        assertThrows(IOException.class, () -> ReferenceArchives.read(oversized, "producer:oversized"));
    }

    private Path compile(String source) throws Exception {
        Path root = directory.resolve("compile-" + ++compilation);
        Path classes = Files.createDirectories(root.resolve("classes"));
        Path file = root.resolve("References.java"); Files.writeString(file, source);
        var compiler = ToolProvider.getSystemJavaCompiler(); assertNotNull(compiler);
        var diagnostics = new DiagnosticCollector<JavaFileObject>();
        Path core = Path.of(jx.ServerReference.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        try (var files = compiler.getStandardFileManager(diagnostics, null, StandardCharsets.UTF_8)) {
            boolean success = compiler.getTask(null, files, diagnostics,
                    List.of("--release", "25", "-proc:none", "-classpath", core.toString(), "-d", classes.toString()),
                    null, files.getJavaFileObjects(file)).call();
            assertTrue(success, diagnostics.getDiagnostics().toString());
        }
        return classes;
    }

    private Path archive(Path classes, byte[] index, Map<String, byte[]> overrides, List<String> excluded) throws IOException {
        Path archive = Files.createTempFile(directory, "producer-", ".jar");
        try (var output = new ZipOutputStream(Files.newOutputStream(archive)); var paths = Files.walk(classes)) {
            for (Path file : paths.filter(path -> path.toString().endsWith(".class")).sorted().toList()) {
                String name = classes.relativize(file).toString().replace('\\', '/');
                if (excluded.contains(name)) continue;
                output.putNextEntry(new ZipEntry(name));
                output.write(overrides.containsKey(name) ? overrides.get(name) : Files.readAllBytes(file));
                output.closeEntry();
            }
            output.putNextEntry(new ZipEntry(ReferenceIndex.RESOURCE)); output.write(index); output.closeEntry();
        }
        return archive;
    }

    private static ReferenceDescriptor byId(List<ReferenceDescriptor> entries, String id) {
        return entries.stream().filter(entry -> entry.id().equals(id)).findFirst().orElseThrow();
    }
    private static String hash(byte[] bytes) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }
}
