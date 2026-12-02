package jx.maven;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import jx.compiler.SourceFile;
import jx.development.PreviewProtocol;
import jx.development.PreviewSession;

/** Immutable source inputs shared by fingerprinting, text planning and javac.
 * No editor overlay is ever written into an application source directory. */
record DevelopmentInputs(DevelopmentSnapshot snapshot, List<SourceFile> jx, List<SourceFile> java,
                         Map<Path, String> css, PreviewSession.Snapshot preview) {
    DevelopmentInputs { jx = List.copyOf(jx); java = List.copyOf(java); css = Map.copyOf(css); }
    record Source(String path, String text) {}
    record Wire(String revision, List<Source> jx, List<Source> java) {
        Wire { jx = List.copyOf(jx); java = List.copyOf(java); }
    }
    static DevelopmentSnapshot observe(Path module, List<Path> watched, PreviewSession.Snapshot preview) throws IOException {
        var hashes = new HashMap<>(DevelopmentSnapshot.read(watched).files());
        for (var buffer : preview.buffers())
            hashes.put(module.resolve(buffer.path()).normalize(), DevelopmentSnapshot.hash(buffer.text().getBytes(StandardCharsets.UTF_8)));
        return new DevelopmentSnapshot(hashes);
    }
    static DevelopmentInputs read(Path module, List<Path> watched, PreviewSession service) throws IOException {
        var preview = service == null ? new PreviewSession.Snapshot("", 0, List.of()) : service.snapshot();
        var disk = DevelopmentSnapshot.read(watched);
        var hashes = new HashMap<>(disk.files());
        var sources = new LinkedHashMap<Path, String>();
        Path markup = module.resolve("src/main/jx"), ordinary = module.resolve("src/main/java");
        for (Path path : disk.files().keySet().stream().sorted().toList()) {
            if (path.startsWith(markup) && path.toString().endsWith(".jx") || path.startsWith(ordinary) && path.toString().endsWith(".java")) {
                String text = Files.readString(path);
                if (!disk.files().get(path).equals(DevelopmentSnapshot.hash(text.getBytes(StandardCharsets.UTF_8))))
                    throw new NoSuchFileException("Source changed while reading: " + path);
                sources.put(path, text);
            }
        }
        var css = new LinkedHashMap<Path, String>();
        for (var buffer : preview.buffers()) {
            Path path = module.resolve(buffer.path()).normalize();
            if (buffer.path().endsWith(".css")) css.put(path, buffer.text()); else sources.put(path, buffer.text());
            hashes.put(path, DevelopmentSnapshot.hash(buffer.text().getBytes(StandardCharsets.UTF_8)));
        }
        var jx = new ArrayList<SourceFile>(); var java = new ArrayList<SourceFile>();
        long total = 0;
        for (var entry : sources.entrySet()) {
            total += entry.getValue().getBytes(StandardCharsets.UTF_8).length;
            if (total > 16L * 1_048_576) throw new IOException("Development Java/JX sources exceed 16 MiB");
            var source = new SourceFile(entry.getKey(), entry.getValue());
            (entry.getKey().toString().endsWith(".jx") ? jx : java).add(source);
        }
        return new DevelopmentInputs(new DevelopmentSnapshot(hashes), jx, java, css, preview);
    }
    Wire wire(Path module) {
        return new Wire(snapshot.revision(), jx.stream().map(s -> new Source(module.relativize(s.path()).toString().replace('\\', '/'), s.content())).toList(),
                java.stream().map(s -> new Source(module.relativize(s.path()).toString().replace('\\', '/'), s.content())).toList());
    }
    /** Temporary assets exist only until the server has captured an immutable publication. */
    WebAssets web(Path original, Path metadata) throws IOException {
        if (css.isEmpty()) return new WebAssets(original, null);
        Path owned = Files.createTempDirectory(metadata, "preview-web-");
        try {
            Path assets = owned.resolve("assets");
            Files.createDirectories(assets);
            BrowserMojo.copyAssets(original, assets, owned.resolve("assets.txt"));
            for (var entry : css.entrySet()) {
                Path relative = original.relativize(entry.getKey());
                if (relative.isAbsolute() || relative.startsWith("..")) throw new IOException("CSS preview escapes the web directory");
                Path target = assets.resolve(relative);
                Files.createDirectories(target.getParent()); Files.writeString(target, entry.getValue());
            }
            return new WebAssets(assets, owned);
        } catch (IOException failure) { DevWorker.clear(owned); throw failure; }
    }
    record WebAssets(Path path, Path owned) implements AutoCloseable {
        @Override public void close() throws IOException { if (owned != null) DevWorker.clear(owned); }
    }
    static List<SourceFile> sources(Path module, List<Source> sources, String prefix, String suffix) throws IOException {
        var result = new ArrayList<SourceFile>(); var seen = new HashSet<Path>();
        long bytes = 0;
        for (Source source : sources) {
            if (!PreviewProtocol.sourcePath(source.path()) || !source.path().startsWith(prefix) || !source.path().endsWith(suffix))
                throw new IOException("Invalid private source snapshot path");
            Path path = module.resolve(source.path()).normalize();
            if (!seen.add(path)) throw new IOException("Duplicate private source snapshot path");
            bytes += source.text().getBytes(StandardCharsets.UTF_8).length;
            if (bytes > 16L * 1_048_576 || seen.size() > 10_000) throw new IOException("Private source snapshot exceeds limits");
            result.add(new SourceFile(path, source.text()));
        }
        return List.copyOf(result);
    }
}
