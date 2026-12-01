package jx.maven;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.FileTime;
import java.util.*;
import javax.tools.ToolProvider;
import jx.compiler.*;
import org.teavm.tooling.*;
import org.teavm.backend.javascript.JSModuleType;

/** Isolated process entry point. Owns compiler/file-manager and TeaVM disk caches for one session. */
public final class DevWorker {
    private DevWorker() {}
    public static void main(String[] arguments) throws Exception {
        var output = System.out;
        System.setOut(System.err); // Library logs must never corrupt the protocol stream.
        var config = DevProtocol.JSON.fromJson(Files.readString(Path.of(arguments[0])), DevProtocol.Config.class);
        Path owned = Path.of(config.owned()), stage = owned.resolve("stage"), classes = owned.resolve("classes"), cache = owned.resolve("cache");
        Files.createDirectories(classes);
        var compiler = new JxCompiler();
        try (var manager = ToolProvider.getSystemJavaCompiler().getStandardFileManager(null, Locale.ROOT, StandardCharsets.UTF_8);
             var input = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8))) {
            long cacheWritten = 0;
            for (String line; (line = DevProtocol.line(input)) != null;) {
                var request = DevProtocol.JSON.fromJson(line, DevProtocol.Request.class);
                if (!request.configuration().equals(config.fingerprint())) throw new IOException("Configuration fingerprint changed");
                long started = System.nanoTime(), checked = started, translated = started;
                var errors = new ArrayList<String>();
                try {
                    clear(stage); Files.createDirectories(stage);
                    var dependencies = config.classpath().stream().map(Path::of).toList();
                    var compilation = compiler.compile(GenerationService.readSources(Path.of(config.root(), "src/main/jx")), dependencies);
                    var diagnostics = compiler.check(compilation, javaSources(Path.of(config.root(), "src/main/java")), dependencies, stage, manager);
                    diagnostics.stream().filter(d -> d.severity() == Diagnostic.Severity.ERROR).limit(100).forEach(d -> errors.add(bounded(d.toString())));
                    checked = System.nanoTime();
                    if (errors.isEmpty()) {
                        synchronizeClasses(stage, classes, cache, cacheWritten);
                        List<Path> classpath = new ArrayList<>(); classpath.add(classes); classpath.addAll(dependencies);
                        try (var loader = new DevClassLoader(classpath)) {
                            var tool = new TeaVMTool();
                            tool.setClassLoader(loader);
                            tool.setMainClass(config.mainClass()); tool.setEntryPointName("main");
                            tool.setTargetType(TeaVMTargetType.JAVASCRIPT); tool.setJsModuleType(JSModuleType.ES2015);
                            tool.setObfuscated(false); tool.setSourceMapsFileGenerated(true);
                            tool.setFastDependencyAnalysis(true);
                            tool.setIncremental(true); tool.setCacheDirectory(cache.toFile());
                            tool.setTargetDirectory(owned.resolve("browser").toFile()); tool.setTargetFileName("application.js");
                            var log = new ConsoleTeaVMToolLog(false); tool.setLog(log);
                            tool.generate();
                            TeaVMProblemRenderer.describeProblems(tool.getDependencyInfo().getCallGraph(), tool.getProblemProvider(), log);
                            if (tool.wasCancelled() || !tool.getProblemProvider().getSevereProblems().isEmpty()) errors.add("TeaVM compilation failed; see compiler diagnostics above");
                        }
                        cacheWritten = System.currentTimeMillis();
                    }
                    translated = System.nanoTime();
                } catch (Exception failure) {
                    failure.printStackTrace(System.err);
                    errors.add(bounded(failure.getClass().getSimpleName() + ": " + failure.getMessage()));
                }
                if (!errors.isEmpty()) clear(cache);
                output.println(DevProtocol.JSON.toJson(new DevProtocol.Result(request.revision(), request.configuration(), errors.isEmpty(),
                        errors, millis(checked - started), millis(translated - checked), 0)));
                output.flush();
            }
        }
    }
    static List<Path> javaSources(Path root) throws IOException {
        if (!Files.exists(root)) return List.of();
        try (var files = Files.walk(root)) { return files.filter(p -> p.toString().endsWith(".java")).filter(Files::isRegularFile).sorted().toList(); }
    }
    /** Only this session's private output tree is reconciled. Unchanged bytes keep their timestamps. */
    static void synchronizeClasses(Path stage, Path classes, Path cache, long cacheWritten) throws IOException {
        try (var files = Files.walk(classes)) {
            for (Path old : files.filter(Files::isRegularFile).toList()) if (!Files.exists(stage.resolve(classes.relativize(old)))) {
                Files.delete(old); clear(cache);
            }
        }
        try (var files = Files.walk(stage)) {
            for (Path source : files.filter(Files::isRegularFile).toList()) {
                Path target = classes.resolve(stage.relativize(source));
                if (Files.exists(target) && Files.mismatch(source, target) == -1) continue;
                Files.createDirectories(target.getParent());
                Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING);
                long stamp = Math.max(System.currentTimeMillis(), cacheWritten + 1);
                Files.setLastModifiedTime(target, FileTime.fromMillis(stamp));
                // TeaVM 0.16 accepts a cache entry only when the class date is strictly older.
                if (Files.getLastModifiedTime(target).toMillis() <= cacheWritten) clear(cache);
            }
        }
    }
    static void clear(Path directory) throws IOException {
        if (!Files.exists(directory)) return;
        if (Files.isSymbolicLink(directory)) throw new IOException("Session output must not be a symlink");
        try (var files = Files.walk(directory)) {
            for (Path file : files.sorted(Comparator.reverseOrder()).toList()) Files.delete(file);
        }
    }
    private static long millis(long value) { return java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(Math.max(0, value)); }
    private static String bounded(String value) { return value.length() <= 2000 ? value : value.substring(0, 2000) + "…"; }
}
