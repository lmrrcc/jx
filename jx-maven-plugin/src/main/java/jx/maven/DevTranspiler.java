package jx.maven;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.*;
import java.util.*;
import org.teavm.backend.javascript.*;
import org.teavm.cache.*;
import org.teavm.debugging.information.DebugInformationBuilder;
import org.teavm.dependency.FastDependencyAnalyzer;
import org.teavm.model.*;
import org.teavm.parsing.ClasspathClassHolderSource;
import org.teavm.parsing.resource.ResourceProvider;
import org.teavm.parsing.substitution.DefaultSubstituteClassNameMapping;
import org.teavm.tooling.*;
import org.teavm.vm.*;

/** Single worker-thread owner of TeaVM compiler caches, never of application instances. */
final class DevTranspiler {
    // Bound history retained by TeaVM's symbol/reference tables during long editing sessions.
    static final int MAX_GENERATIONS = 256;
    private Cache cache = new Cache();
    private int generations;

    void invalidate() { cache = new Cache(); generations = 0; }
    int generations() { return generations; }

    boolean generate(List<Path> classpath, String mainClass, Path output, DevWorker.ClassChanges changes) throws IOException {
        long started = System.nanoTime();
        if (changes.deleted() || generations >= MAX_GENERATIONS) invalidate();
        URL[] urls = new URL[classpath.size()];
        for (int i = 0; i < urls.length; i++) urls[i] = classpath.get(i).toUri().toURL();
        boolean success = false;
        try (var loader = new URLClassLoader(urls, DevTranspiler.class.getClassLoader());
             var resources = ResourceProvider.ofClassPath(classpath.stream().map(Path::toFile).toList())) {
            var mapping = DefaultSubstituteClassNameMapping.createWithSPI(loader);
            Set<String> changed = new HashSet<>(changes.modified());
            changes.modified().forEach(name -> changed.add(mapping.substituteToOriginal(name)));
            cache.classes.evict(changed);
            var source = new PreOptimizingClassHolderSource(new ClasspathClassHolderSource(resources, cache.references, loader));
            cache.classes.setProvider(source::get);
            var target = new JavaScriptTarget();
            var debug = new DebugInformationBuilder(cache.references);
            target.setObfuscated(false); target.setModuleType(JSModuleType.ES2015);
            target.setDebugEmitter(debug); target.setAstCache(cache.ast);
            var vm = new TeaVMBuilder(target).setReferenceCache(cache.references).setClassLoader(loader)
                    .setClassSource(cache.classes).setResourceProvider(resources)
                    .setDependencyAnalyzerFactory(FastDependencyAnalyzer::new).setObfuscated(false).build();
            vm.setProgramCache(cache.programs); vm.setCacheStatus(cache.classes);
            vm.setOptimizationLevel(TeaVMOptimizationLevel.SIMPLE); vm.addVirtualMethods(method -> true);
            vm.installPlugins(); vm.setEntryPoint(mainClass); vm.setEntryPointName("main");
            var phases = new Phases();
            vm.setProgressListener(phases);
            Files.createDirectories(output);
            long prepared = System.nanoTime();
            vm.build(new DirectoryBuildTarget(output.toFile()), "application.js");
            long compiled = System.nanoTime();
            TeaVMProblemRenderer.describeProblems(vm, new ConsoleTeaVMToolLog(false));
            if (vm.wasCancelled() || !vm.getProblemProvider().getSevereProblems().isEmpty()) return false;
            try (var writer = Files.newBufferedWriter(output.resolve("application.js.map"))) {
                debug.getDebugInformation().writeAsSourceMaps(writer, "src", "application.js");
            }
            Files.writeString(output.resolve("application.js"), "\n//# sourceMappingURL=application.js.map\n", StandardOpenOption.APPEND);
            long mapped = System.nanoTime();
            int recompiled = cache.programs.getPendingItemsCount();
            cache.classes.commit(); cache.programs.commit(); cache.ast.commit();
            System.err.println("JX TeaVM memory cache: recompiledMethods=" + recompiled + " generation=" + ++generations);
            var heap = java.lang.management.ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
            System.err.println("JX TeaVM stages: prepareMs=" + millis(prepared - started)
                    + " dependencyMs=" + millis(phases.compiling - prepared)
                    + " compileMs=" + millis(compiled - phases.compiling) + " mapMs=" + millis(mapped - compiled)
                    + " commitMs=" + millis(System.nanoTime() - mapped)
                    + " heapUsedBytes=" + heap.getUsed() + " heapMaxBytes=" + heap.getMax());
            success = true;
            return true;
        } finally {
            cache.classes.setProvider(null); // Release this generation's resource provider and classloader.
            cache.programs.discard(); cache.ast.discard();
            if (!success) invalidate();
        }
    }

    private static long millis(long nanos) { return java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(Math.max(0, nanos)); }
    private static final class Phases implements TeaVMProgressListener {
        long compiling;
        @Override public TeaVMProgressFeedback phaseStarted(TeaVMPhase phase, int count) {
            if (phase == TeaVMPhase.COMPILING) compiling = System.nanoTime();
            return TeaVMProgressFeedback.CONTINUE;
        }
        @Override public TeaVMProgressFeedback progressReached(int progress) { return TeaVMProgressFeedback.CONTINUE; }
    }

    private static final class Cache {
        final ReferenceCache references = new ReferenceCache();
        final InMemorySymbolTable symbols = new InMemorySymbolTable();
        final InMemorySymbolTable files = new InMemorySymbolTable();
        final InMemorySymbolTable variables = new InMemorySymbolTable();
        final MemoryCachedClassReaderSource classes = new MemoryCachedClassReaderSource(references, symbols, files, variables);
        final InMemoryProgramCache programs = new InMemoryProgramCache(references, symbols, files, variables);
        final InMemoryMethodNodeCache ast = new InMemoryMethodNodeCache(references, symbols, files, variables);
    }
}
