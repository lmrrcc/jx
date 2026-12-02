package jx.compiler;

import com.sun.source.util.JavacTask;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import javax.lang.model.element.TypeElement;
import javax.tools.*;

/** Read dependency symbols without loading application classes, processors or javac plugins. */
final class ContractSymbols implements AutoCloseable {
    private final StandardJavaFileManager files;
    private final JavacTask task;
    private final DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();

    ContractSymbols(List<Path> classPath) throws IOException {
        files = JavaModel.compiler().getStandardFileManager(diagnostics, Locale.ROOT, StandardCharsets.UTF_8);
        try {
            files.setLocationFromPaths(StandardLocation.CLASS_PATH, List.copyOf(classPath));
            files.setLocationFromPaths(StandardLocation.SOURCE_PATH, List.of());
            files.setLocationFromPaths(StandardLocation.ANNOTATION_PROCESSOR_PATH, List.of());
            var isolated = new ForwardingJavaFileManager<StandardJavaFileManager>(files) {
                @Override public ClassLoader getClassLoader(Location location) { return ClassLoader.getPlatformClassLoader(); }
                @Override public <S> java.util.ServiceLoader<S> getServiceLoader(Location location, Class<S> service) {
                    return java.util.ServiceLoader.load(service, ClassLoader.getPlatformClassLoader());
                }
            };
            task = (JavacTask) JavaModel.compiler().getTask(null, isolated, diagnostics,
                    List.of("-proc:none", "--release", "25"), null,
                    List.of(new JavaModel.MemorySource("JxContractProbe.java", "final class JxContractProbe {}")));
            task.parse(); task.analyze();
        } catch (IOException | RuntimeException | Error failure) {
            try { files.close(); } catch (IOException close) { failure.addSuppressed(close); }
            throw failure;
        }
    }

    TypeElement type(String name) {
        if (name == null || !javax.lang.model.SourceVersion.isName(name))
            throw new IllegalArgumentException("Invalid contract type name: " + name);
        TypeElement type = task.getElements().getTypeElement(name);
        if (type == null) throw new IllegalArgumentException("Contract type is not on the compile class path: " + name);
        return type;
    }

    void check() {
        for (var diagnostic : diagnostics.getDiagnostics()) if (diagnostic.getKind() == javax.tools.Diagnostic.Kind.ERROR)
            throw new IllegalArgumentException("Cannot resolve contract symbols: " + diagnostic.getMessage(Locale.ROOT));
    }

    @Override public void close() throws IOException { files.close(); }
}
