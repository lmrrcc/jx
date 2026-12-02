import java.nio.file.*;
import java.io.File;
import java.util.*;
import jx.compiler.*;
import jx.development.*;

/** Native-adapter test boundary: the real shared compiler and authenticated
 * transport, without TeaVM/browser work already exercised by test:hot. */
public final class PreviewFixture {
    public static void main(String[] args) throws Exception {
        Path module = Path.of(args[0]).toRealPath();
        try (var session = new PreviewSession(module);
             var manager = javax.tools.ToolProvider.getSystemJavaCompiler().getStandardFileManager(null, Locale.ROOT, java.nio.charset.StandardCharsets.UTF_8)) {
            Runtime.getRuntime().addShutdownHook(new Thread(() -> { try { session.close(); } catch (Exception ignored) {} }));
            var compiler = new JxCompiler();
            session.phase(PreviewProtocol.Phase.READY);
            PreviewSession.Snapshot previous = null;
            while (true) {
                var snapshot = session.snapshot();
                if (!snapshot.equals(previous)) {
                    previous = snapshot;
                    var sources = new LinkedHashMap<Path, String>();
                    try (var walk = Files.walk(module.resolve("src"))) {
                        for (Path file : walk.filter(Files::isRegularFile).toList())
                            if (file.toString().endsWith(".jx") || file.toString().endsWith(".java")) sources.put(file, Files.readString(file));
                    }
                    snapshot.buffers().forEach(buffer -> {
                        if (!buffer.path().endsWith(".css")) sources.put(module.resolve(buffer.path()), buffer.text());
                    });
                    var markup = new ArrayList<SourceFile>(); var java = new ArrayList<SourceFile>();
                    sources.forEach((path, text) -> (path.toString().endsWith(".jx") ? markup : java).add(new SourceFile(path, text)));
                    var compiled = compiler.compile(markup);
                    var classpath = Arrays.stream(System.getProperty("java.class.path").split(File.pathSeparator)).map(Path::of).toList();
                    var checked = compiler.checkSnapshots(compiled, java, classpath, module.resolve("target/preview-classes"), manager);
                    var problems = checked.stream().map(d -> new PreviewProtocol.Problem(
                            module.relativize(d.source()).toString().replace('\\', '/'), d.span().start(), d.span().end(),
                            d.severity().name(), d.code(), d.message())).toList();
                    session.completed(snapshot, "a".repeat(64), checked.stream().noneMatch(d -> d.severity() == Diagnostic.Severity.ERROR),
                            problems, "");
                    Files.writeString(module.resolve("target/preview-fixture-ready"), "ready");
                }
                Thread.sleep(20);
            }
        }
    }
}
