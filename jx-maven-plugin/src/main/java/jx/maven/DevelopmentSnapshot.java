package jx.maven;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/** Bounded content snapshot: editor saves with unchanged size/time still create a revision. */
record DevelopmentSnapshot(Map<Path, String> files) {
    enum Change { NONE, RESOURCE, RELOAD, JAVA }
    DevelopmentSnapshot { files = Map.copyOf(files); }

    static DevelopmentSnapshot read(List<Path> roots) throws IOException {
        return read(roots, Files::walk);
    }

    /** Lazy filesystem traversal is separate so failures during iteration can be exercised. */
    @FunctionalInterface interface TreeWalker { Stream<Path> walk(Path root) throws IOException; }

    static DevelopmentSnapshot read(List<Path> roots, TreeWalker walker) throws IOException {
        List<Path> paths = new ArrayList<>();
        for (Path root : roots) {
            if (Files.isRegularFile(root)) paths.add(root);
            else if (Files.isDirectory(root)) try (var walk = walker.walk(root)) {
                paths.addAll(walk.filter(Files::isRegularFile).limit(10_001).toList());
            } catch (UncheckedIOException traversal) {
                // Files.walk wraps failures during lazy iteration. Preserve the I/O
                // type so the watcher discards atomic-save races, but not other errors.
                throw traversal.getCause();
            }
        }
        paths = paths.stream().map(p -> p.toAbsolutePath().normalize()).distinct().sorted().toList();
        if (paths.size() > 10_000) throw new IOException("Development watch roots exceed 10,000 files");
        Map<Path, String> hashes = new HashMap<>();
        long total = 0;
        for (Path path : paths) {
            long size = Files.size(path);
            total += size;
            if (size > 32L * 1024 * 1024 || total > 128L * 1024 * 1024)
                throw new IOException("Development watch input exceeds size limits: " + path);
            hashes.put(path, hash(Files.readAllBytes(path)));
        }
        return new DevelopmentSnapshot(hashes);
    }

    Change changeFrom(DevelopmentSnapshot previous, Path web) {
        Set<Path> changed = new HashSet<>(files.keySet());
        changed.addAll(previous.files.keySet());
        changed.removeIf(p -> java.util.Objects.equals(files.get(p), previous.files.get(p)));
        if (changed.isEmpty()) return Change.NONE;
        if (changed.stream().anyMatch(p -> !p.startsWith(web))) return Change.JAVA;
        return changed.stream().allMatch(DevelopmentSnapshot::resource) ? Change.RESOURCE : Change.RELOAD;
    }

    private static boolean resource(Path path) {
        String name = path.toString().toLowerCase(java.util.Locale.ROOT);
        return Set.of("css", "png", "jpg", "jpeg", "gif", "svg", "webp", "ico", "woff", "woff2", "ttf")
                .stream().anyMatch(extension -> name.endsWith("." + extension));
    }

    String revision() {
        StringBuilder value = new StringBuilder();
        files.entrySet().stream().sorted(Map.Entry.comparingByKey())
                .forEach(e -> value.append(e.getKey()).append('\0').append(e.getValue()).append('\n'));
        return hash(value.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    static String hash(byte[] bytes) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
}
