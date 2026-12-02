package jx.maven;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import javax.tools.ToolProvider;
import jx.compiler.*;

/** Isolated process entry point. Owns compiler/file-manager and TeaVM memory caches for one session. */
public final class DevWorker {
    private DevWorker() {}
    public static void main(String[] arguments) throws Exception {
        var output = System.out;
        System.setOut(System.err); // Library logs must never corrupt the protocol stream.
        var config = DevProtocol.JSON.fromJson(Files.readString(Path.of(arguments[0])), DevProtocol.Config.class);
        Path owned = Path.of(config.owned()), stage = owned.resolve("stage"), classes = owned.resolve("classes");
        Files.createDirectories(classes);
        var compiler = new JxCompiler();
        var transpiler = new DevTranspiler();
        var dependencies = config.classpath().stream().map(Path::of).toList();
        Path contracts = owned.resolve("contracts");
        // Dependency bytes and selected types are immutable for a worker session. Reuse the
        // same generator as Maven, never its potentially stale target/generated-sources tree.
        new RecordCodecGeneration().generate(config.contractTypes(), dependencies, contracts,
                owned.resolve("contract-metadata"), classes);
        Path http = owned.resolve("http");
        new ContractSourceOutput().write(ContractSourceOutput.Profile.HTTP,
                new HttpApiGenerator().generate(config.apiTypes(), dependencies, HttpApiGenerator.Target.BROWSER),
                http, owned.resolve("http-metadata"), classes);
        var contractSources = new ArrayList<>(javaSources(contracts));
        contractSources.addAll(javaSources(http));
        try (var manager = ToolProvider.getSystemJavaCompiler().getStandardFileManager(null, Locale.ROOT, StandardCharsets.UTF_8);
             var input = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8))) {
            for (String line; (line = DevProtocol.line(input)) != null;) {
                var request = DevProtocol.JSON.fromJson(line, DevProtocol.Request.class);
                if (!request.configuration().equals(config.fingerprint())) throw new IOException("Configuration fingerprint changed");
                long started = System.nanoTime(), checked = started, translated = started;
                var errors = new ArrayList<String>();
                var problems = new ArrayList<jx.development.PreviewProtocol.Problem>();
                try {
                    clear(stage); Files.createDirectories(stage);
                    Path inputFile = owned.resolve("sources.json");
                    if (Files.size(inputFile) > 128L * 1_048_576) throw new IOException("Private source frame exceeds limit");
                    var inputs = DevProtocol.JSON.fromJson(Files.readString(inputFile), DevelopmentInputs.Wire.class);
                    if (!request.revision().equals(inputs.revision())) throw new IOException("Private source revision does not match the request");
                    var markup = DevelopmentInputs.sources(Path.of(config.root()), inputs.jx(), "src/main/jx/", ".jx");
                    var ordinary = new ArrayList<>(DevelopmentInputs.sources(Path.of(config.root()), inputs.java(), "src/main/java/", ".java"));
                    for (Path path : contractSources) ordinary.add(new SourceFile(path, Files.readString(path)));
                    var compilation = compiler.compileDevelopment(markup, dependencies);
                    if (compilation.successful()) {
                        Path bootstrap = owned.resolve("bootstrap");
                        new BrowserBootstrap().generate(compilation, config.browserMainClass(), List.of(),
                                bootstrap, owned.resolve("bootstrap-metadata"), stage);
                        for (Path path : javaSources(bootstrap)) ordinary.add(new SourceFile(path, Files.readString(path)));
                    }
                    var diagnostics = compiler.checkSnapshots(compilation, ordinary, dependencies, stage, manager);
                    diagnostics.stream().filter(d -> d.severity() == Diagnostic.Severity.ERROR).limit(100).forEach(d -> errors.add(bounded(d.toString())));
                    diagnostics.stream().limit(100).forEach(d -> {
                        Path source = d.source().toAbsolutePath().normalize(), root = Path.of(config.root());
                        if (source.startsWith(root)) problems.add(new jx.development.PreviewProtocol.Problem(
                                root.relativize(source).toString().replace('\\', '/'), d.span().start(), d.span().end(),
                                d.severity().name(), d.code(), bounded(d.message())));
                    });
                    checked = System.nanoTime();
                    // Rejected javac output stays in stage; the committed class tree
                    // and TeaVM caches still describe the last successful generation.
                    if (errors.isEmpty()) {
                        var changes = synchronizeClasses(stage, classes);
                        List<Path> classpath = new ArrayList<>(); classpath.add(classes); classpath.addAll(dependencies);
                        if (!transpiler.generate(classpath, config.mainClass(), owned.resolve("browser"), changes))
                            errors.add("TeaVM compilation failed; see compiler diagnostics above");
                    }
                    translated = System.nanoTime();
                } catch (Exception failure) {
                    // An exception may have interrupted class synchronization. TeaVM
                    // also invalidates its own caches if generation does not complete.
                    transpiler.invalidate();
                    failure.printStackTrace(System.err);
                    errors.add(bounded(failure.getClass().getSimpleName() + ": " + failure.getMessage()));
                }
                output.println(DevProtocol.JSON.toJson(new DevProtocol.Result(request.revision(), request.configuration(), errors.isEmpty(),
                        errors, millis(checked - started), millis(translated - checked), 0, problems)));
                output.flush();
            }
        }
    }
    static List<Path> javaSources(Path root) throws IOException {
        if (!Files.exists(root)) return List.of();
        try (var files = Files.walk(root)) { return files.filter(p -> p.toString().endsWith(".java")).filter(Files::isRegularFile).sorted().toList(); }
    }
    record ClassChanges(Set<String> modified, boolean deleted) {
        ClassChanges { modified = Set.copyOf(modified); }
    }
    /** Only this session's private output tree is reconciled. Unchanged bytes keep their timestamps. */
    static ClassChanges synchronizeClasses(Path stage, Path classes) throws IOException {
        boolean deleted = false;
        Set<String> modified = new HashSet<>();
        try (var files = Files.walk(classes)) {
            for (Path old : files.filter(Files::isRegularFile).toList()) if (!Files.exists(stage.resolve(classes.relativize(old)))) {
                Files.delete(old); deleted = true;
            }
        }
        try (var files = Files.walk(stage)) {
            for (Path source : files.filter(Files::isRegularFile).toList()) {
                Path target = classes.resolve(stage.relativize(source));
                if (Files.exists(target) && Files.mismatch(source, target) == -1) continue;
                Files.createDirectories(target.getParent());
                Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING);
                String name = stage.relativize(source).toString().replace('\\', '/');
                if (name.endsWith(".class")) modified.add(name.substring(0, name.length() - 6).replace('/', '.'));
            }
        }
        return new ClassChanges(modified, deleted);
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
