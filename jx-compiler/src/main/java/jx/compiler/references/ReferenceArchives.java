package jx.compiler.references;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.zip.ZipFile;

/** Producer/consumer boundary for explicit reference indexes in class directories
 * or JARs. Imports verify indexed declarations and their class digests without
 * class loading. Source files and application static initialization are unnecessary.
 * No archive entry is extracted. Missing indexes mean no advertised references;
 * malformed, stale, oversized or unsupported indexes fail rather than being skipped. */
public final class ReferenceArchives {
    public static final long MAX_ARCHIVE_BYTES = 64L * 1024 * 1024;
    public record Input(Path path, long bytes, String sha256) {
        public Input { validatePath(path); validateDigest(sha256); if (bytes < 0 || bytes > MAX_ARCHIVE_BYTES) throw new IllegalArgumentException("Invalid reference input size"); }
    }
    /** Digest of owned class paths and bytes, excluding resources and generated indexes. */
    public record ClassDirectory(Path path, int classes, long bytes, String sha256) {
        public ClassDirectory {
            validatePath(path); validateDigest(sha256);
            if (classes < 0 || classes > 16384 || bytes < 0 || bytes > MAX_ARCHIVE_BYTES) throw new IllegalArgumentException("Invalid reference class directory bounds");
        }
    }
    public record Loaded(String artifact, String descriptorHash, ReferenceIndex index, List<Input> inputs,
            List<ClassDirectory> directories) {
        public Loaded {
            validateIdentity(artifact); validateDigest(descriptorHash); java.util.Objects.requireNonNull(index, "index");
            inputs = List.copyOf(inputs); directories = List.copyOf(directories);
            if (inputs.size() > 4096 || directories.size() > 256) throw new IllegalArgumentException("Too many reference inputs");
        }
        public Loaded(String artifact, String descriptorHash, ReferenceIndex index, List<Input> inputs) {
            this(artifact, descriptorHash, index, inputs, List.of());
        }
    }
    private ReferenceArchives() {}
    public static ReferenceIndex scanDirectory(Path directory) throws IOException {
        if (!Files.isDirectory(directory)) throw new IOException("Missing compiled reference classes: " + directory);
        Path root = directory.toRealPath();
        List<ReferenceDescriptor> entries = new ArrayList<>(); long total = 0;
        try (var walk = Files.walk(root)) {
            var paths = walk.filter(path -> !path.equals(root)).limit(65537).toList();
            if (paths.size() > 65536) throw new IOException("Too many reference producer entries");
            var classes = paths.stream().filter(path -> path.toString().endsWith(".class")).sorted().limit(16385).toList();
            if (classes.size() > 16384) throw new IOException("Too many reference producer classes");
            for (Path path : classes) {
                if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) throw new IOException("Reference class must be a regular owned file");
                byte[] bytes = bounded(path, ReferenceScanner.MAX_CLASS_BYTES);
                total += bytes.length;
                if (total > MAX_ARCHIVE_BYTES) throw new IOException("Reference producer classes exceed 64 MiB");
                for (var entry : ReferenceScanner.scan(bytes)) {
                    if (!root.resolve(entry.classPath()).equals(path)) throw new IOException("Reference class name/path mismatch");
                    entries.add(entry);
                    if (entries.size() > ReferenceIndex.MAX_ENTRIES) throw new IOException("Too many reference declarations");
                }
            }
        }
        return new ReferenceIndex(entries);
    }
    public static Optional<Loaded> read(Path artifact, String identity) throws IOException {
        validateIdentity(identity);
        Path canonical = artifact.toRealPath();
        if (Files.isDirectory(canonical)) {
            Path descriptor = canonical.resolve(ReferenceIndex.RESOURCE);
            if (!Files.exists(descriptor)) return Optional.empty();
            if (!Files.isRegularFile(descriptor, LinkOption.NOFOLLOW_LINKS) || !descriptor.toRealPath().startsWith(canonical))
                throw new IOException("Reference index must be an owned regular file");
            byte[] bytes = bounded(descriptor, ReferenceIndex.MAX_BYTES);
            var index = ReferenceIndex.parse(bytes);
            List<Input> inputs = new ArrayList<>(); inputs.add(input(descriptor, bytes));
            verify(index, path -> {
                Path file = canonical.resolve(path).normalize();
                if (!file.startsWith(canonical) || !Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS) || !file.toRealPath().startsWith(canonical))
                    throw new IOException("Missing or unowned indexed reference class");
                byte[] value = bounded(file, ReferenceScanner.MAX_CLASS_BYTES); inputs.add(input(file, value)); return value;
            });
            return Optional.of(new Loaded(identity, ReferenceScanner.hash(bytes), index, inputs, List.of(snapshot(canonical))));
        }
        if (Files.size(canonical) > MAX_ARCHIVE_BYTES) throw new IOException("Reference dependency JAR exceeds 64 MiB");
        try (var jar = new ZipFile(canonical.toFile())) {
            var descriptor = jar.getEntry(ReferenceIndex.RESOURCE);
            if (descriptor == null) return Optional.empty();
            java.util.Set<String> names = new java.util.HashSet<>();
            var archiveEntries = jar.entries();
            while (archiveEntries.hasMoreElements()) {
                if (names.size() >= 65536 || !names.add(archiveEntries.nextElement().getName()))
                    throw new IOException("Reference JAR has too many or duplicate entries");
            }
            byte[] bytes;
            try (var input = jar.getInputStream(descriptor)) { bytes = bounded(input, ReferenceIndex.MAX_BYTES); }
            var index = ReferenceIndex.parse(bytes);
            verify(index, path -> {
                var entry = jar.getEntry(path);
                if (entry == null || entry.isDirectory()) throw new IOException("Missing indexed reference class in JAR");
                try (var input = jar.getInputStream(entry)) { return bounded(input, ReferenceScanner.MAX_CLASS_BYTES); }
            });
            byte[] archive = bounded(canonical, (int) MAX_ARCHIVE_BYTES);
            return Optional.of(new Loaded(identity, ReferenceScanner.hash(bytes), index, List.of(input(canonical, archive))));
        }
    }
    /** Snapshot all compiled classes without following symbolic links. Resource
     * bytes are intentionally excluded; paths and lengths frame the digest. */
    public static ClassDirectory snapshot(Path directory) throws IOException {
        Path root = directory.toRealPath();
        if (!Files.isDirectory(root)) throw new IOException("Missing compiled reference directory");
        java.security.MessageDigest digest;
        try { digest = java.security.MessageDigest.getInstance("SHA-256"); }
        catch (java.security.NoSuchAlgorithmException error) { throw new IllegalStateException(error); }
        long total = 0;
        List<Path> classes;
        try (var walk = Files.walk(root)) {
            var paths = walk.filter(path -> !path.equals(root)).limit(65537).toList();
            if (paths.size() > 65536) throw new IOException("Too many reference producer entries");
            classes = paths.stream().filter(path -> path.toString().endsWith(".class"))
                    .sorted(java.util.Comparator.comparing(path -> path.toString())).limit(16385).toList();
        }
        if (classes.size() > 16384) throw new IOException("Too many reference producer classes");
        for (Path path : classes) {
            if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) throw new IOException("Reference class must be a regular owned file");
            byte[] bytes = bounded(path, ReferenceScanner.MAX_CLASS_BYTES);
            total += bytes.length;
            if (total > MAX_ARCHIVE_BYTES) throw new IOException("Reference producer classes exceed 64 MiB");
            byte[] name = root.relativize(path).toString().replace(java.io.File.separatorChar, '/').getBytes(StandardCharsets.UTF_8);
            digest.update(ByteBuffer.allocate(4).putInt(name.length).array()); digest.update(name);
            digest.update(ByteBuffer.allocate(8).putLong(bytes.length).array()); digest.update(bytes);
        }
        return new ClassDirectory(root, classes.size(), total, java.util.HexFormat.of().formatHex(digest.digest()));
    }
    @FunctionalInterface private interface ClassReader { byte[] read(String path) throws IOException; }
    private static void verify(ReferenceIndex index, ClassReader reader) throws IOException {
        var owners = new HashMap<String,List<ReferenceDescriptor>>();
        long total = 0;
        for (var entry : index.entries()) if (!owners.containsKey(entry.owner())) {
            byte[] bytes = reader.read(entry.classPath()); total += bytes.length;
            if (total > MAX_ARCHIVE_BYTES) throw new IOException("Indexed reference classes exceed 64 MiB");
            owners.put(entry.owner(), new ReferenceIndex(ReferenceScanner.scan(bytes)).entries());
        }
        for (var owner : owners.entrySet()) {
            var declared = index.entries().stream().filter(value -> value.owner().equals(owner.getKey())).toList();
            if (!declared.equals(owner.getValue())) throw new IOException("Stale or forged reference index for " + owner.getKey());
        }
    }
    private static Input input(Path path, byte[] bytes) throws IOException {
        return new Input(path.toRealPath(), bytes.length, ReferenceScanner.hash(bytes));
    }
    private static void validatePath(Path path) {
        if (!java.util.Objects.requireNonNull(path, "path").isAbsolute() || !path.normalize().equals(path)) throw new IllegalArgumentException("Reference input path must be absolute and normalized");
    }
    private static void validateDigest(String digest) {
        if (!java.util.Objects.requireNonNull(digest, "digest").matches("[0-9a-f]{64}")) throw new IllegalArgumentException("Invalid reference digest");
    }
    private static void validateIdentity(String identity) {
        if (identity == null || identity.isBlank() || identity.length() > 512 || identity.indexOf('\n') >= 0 || identity.indexOf('\r') >= 0 || identity.indexOf('\t') >= 0 ||
                !StandardCharsets.UTF_8.newEncoder().canEncode(identity)) throw new IllegalArgumentException("Invalid artifact identity");
    }
    private static byte[] bounded(Path path, int limit) throws IOException {
        if (Files.size(path) > limit) throw new IOException("Reference input exceeds size limit");
        try (var input = Files.newInputStream(path)) { return bounded(input, limit); }
    }
    private static byte[] bounded(InputStream input, int limit) throws IOException {
        byte[] bytes = input.readNBytes(limit + 1);
        if (bytes.length > limit) throw new IOException("Reference input exceeds size limit");
        return bytes;
    }
}
