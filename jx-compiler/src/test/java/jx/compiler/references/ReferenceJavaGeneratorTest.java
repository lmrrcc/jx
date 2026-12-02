package jx.compiler.references;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaFileObject;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class ReferenceJavaGeneratorTest {
    @TempDir Path directory;
    private int sequence;
    private static final String INITIALIZED = "jx.reference.factories.initialized";
    private static final String PRODUCER = """
            package producer;
            import jx.*;
            public final class Actions {
                static { System.setProperty("jx.reference.factories.initialized", "unexpected"); }
                public record Request(String text) {}
                public record Response(String text) {}
                public record Model(int count) {}
                public static final class Box<T> { public final class Nested<U> {} }
                @ServerReference(id="producer.fetch", module="producer.actions", exportName="fetch",
                        inputSchema="requests-v1", outputSchema="responses-v1")
                public static final ServerFunction.Contract<java.util.List<Request>,Response[]> FETCH = null;
                @ServerReference(id="producer.save", module="producer.actions", exportName="save",
                        inputSchema="model-v1", outputSchema="model-v1")
                public static final ServerFormAction.Contract<Model> SAVE = null;
                @ClientReference(id="producer.panel", module="producer.client", exportName="Panel", propsSchema="model-v1")
                public static final ClientPropsContract<Model> PANEL = null;
                public record NativeModel(View children, ServerFunction<java.util.List<Request>,Response[]> action) {}
                @ClientReference(id="producer.native", module="producer.client", exportName="NativePanel", propsSchema="native-v1")
                public static final NativeClientPropsContract<NativeModel,Model> NATIVE = null;
                public static final class Nested {
                    @ServerReference(id="producer.nested", module="producer.actions", exportName="nested",
                            inputSchema="nested-v1", outputSchema="text-v1")
                    public static final ServerFunction.Contract<Box<String>.Nested<Request[]>,String> NESTED = null;
                }
                public static final class Inner$Part {
                    @ServerReference(id="producer.dollar", module="producer.actions", exportName="dollar",
                            inputSchema="text-v1", outputSchema="text-v1")
                    public static final ServerFunction.Contract<String,String> DOLLAR = null;
                }
            }
            """;

    @Test void generatesRealTypedConsumersFromSourceLessJarWithoutInitializingProducer() throws Exception {
        assertNull(System.getProperty(INITIALIZED));
        Path classes = compile(Map.of("producer/Actions.java", PRODUCER), runtimeClasspath());
        Path jar = archive(classes);
        try (var zip = new ZipFile(jar.toFile())) {
            assertTrue(zip.stream().noneMatch(entry -> entry.getName().endsWith(".java")));
        }
        var loaded = ReferenceArchives.read(jar, "producer:actions:1").orElseThrow();
        var sources = ReferenceJavaGenerator.generate(List.of(loaded), with(jar));
        assertEquals(Set.of(Path.of("producer/ActionsReferences.java"), Path.of("producer/Actions$NestedReferences.java"),
                        Path.of("producer/Actions$Inner$PartReferences.java")),
                sources.stream().map(ReferenceJavaGenerator.Source::path).collect(java.util.stream.Collectors.toSet()));
        assertThrows(UnsupportedOperationException.class, () -> sources.clear());

        var consumer = new java.util.LinkedHashMap<String,String>();
        for (var source : sources) consumer.put(source.path().toString(), source.content());
        consumer.put("consumer/Consumer.java", """
                package consumer;
                import java.util.List;
                import jx.*;
                import org.teavm.jso.JSObject;
                import producer.Actions;
                import producer.ActionsReferences;
                import producer.Actions$NestedReferences;
                import producer.Actions$Inner$PartReferences;
                public final class Consumer {
                    public record VerifiedRequest(String user) {}
                    public static ServerFunction<List<Actions.Request>,Actions.Response[]> bind(JSObject reference) {
                        return ActionsReferences.bindFETCH(reference);
                    }
                    public static ServerFormAction<Actions.Model> form(JSObject reference) {
                        return ActionsReferences.bindSAVE(reference);
                    }
                    public static ComponentType<Actions.Model> client(JSObject reference) {
                        return ActionsReferences.bindPANEL(reference);
                    }
                    public static jx.react.ReactClientReferences.Export exportClient(ComponentType<Actions.Model> component) {
                        return ActionsReferences.exportPANEL(component, java.util.function.Function.identity());
                    }
                    public static ComponentType<Actions.NativeModel> nativeClient(JSObject reference) {
                        return ActionsReferences.bindNATIVE(reference);
                    }
                    public static jx.react.ReactClientReferences.Export nativeExport(ComponentType<Actions.NativeModel> component) {
                        return ActionsReferences.exportNATIVE(component, java.util.function.Function.identity());
                    }
                    public static ServerFunction<Actions.Box<String>.Nested<Actions.Request[]>,String> nested(JSObject reference) {
                        return Actions$NestedReferences.bindNESTED(reference);
                    }
                    public static ServerFunction<String,String> dollar(JSObject reference) {
                        return Actions$Inner$PartReferences.bindDOLLAR(reference);
                    }
                    public static JSObject export(java.util.function.Supplier<VerifiedRequest> context) {
                        return ActionsReferences.exportFETCH(context, (request, input) ->
                                Promise.resolved(new Actions.Response[] {new Actions.Response(request.user() + input.size())}));
                    }
                    public static JSObject exportForm(java.util.function.Supplier<VerifiedRequest> context) {
                        return ActionsReferences.exportSAVE(context, (request, previous, fields) ->
                                Promise.resolved(new Actions.Model(previous.count() + fields.getAll("value").size())));
                    }
                }
                """);
        compile(consumer, with(jar));
        assertNull(System.getProperty(INITIALIZED), "Scanning, symbol resolution and consumer javac must not initialize producers");
    }

    @Test void generationIsDeterministicAcrossProducerOrderAndOwnsItsOutput() throws Exception {
        Path first = indexed(compile(Map.of("producer/Actions.java", PRODUCER), runtimeClasspath()));
        Path second = indexed(compile(Map.of("other/Other.java", single("other", "Other", "String", "")), runtimeClasspath()));
        var a = ReferenceArchives.read(first, "producer:first").orElseThrow();
        var b = ReferenceArchives.read(second, "producer:second").orElseThrow();
        var inputs = new ArrayList<>(List.of(a, b));
        var paths = new ArrayList<>(with(first)); paths.add(second);
        var generated = ReferenceJavaGenerator.generate(inputs, paths);
        inputs.clear(); paths.clear();
        var reversedClasspath = new ArrayList<>(with(second)); reversedClasspath.add(first);
        assertEquals(generated, ReferenceJavaGenerator.generate(List.of(b, a), reversedClasspath));
        assertEquals(generated.stream().map(ReferenceJavaGenerator.Source::path).sorted().toList(),
                generated.stream().map(ReferenceJavaGenerator.Source::path).toList());
        assertEquals(List.of(), ReferenceJavaGenerator.generate(List.of(), runtimeClasspath()));
        assertThrows(UnsupportedOperationException.class, () -> generated.add(generated.getFirst()));
        assertThrows(IllegalArgumentException.class, () -> ReferenceJavaGenerator.generate(
                Collections.nCopies(257, a), runtimeClasspath()));
        assertThrows(IllegalArgumentException.class, () -> ReferenceJavaGenerator.generate(List.of(a), Collections.nCopies(513, first)));
        for (Path path : List.of(directory.resolve("Absolute.java"), Path.of("../Escape.java"),
                Path.of("x/../Unnormalized.java"), Path.of("Generated.class")))
            assertThrows(IllegalArgumentException.class, () -> new ReferenceJavaGenerator.Source(path, ""), path.toString());
        assertThrows(IllegalArgumentException.class,
                () -> new ReferenceJavaGenerator.Source(Path.of("TooLarge.java"), "x".repeat(1024 * 1024 + 1)));
        assertThrows(NullPointerException.class, () -> new ReferenceJavaGenerator.Source(Path.of("Null.java"), null));
    }

    @Test void rejectsRawOrInaccessibleValueTypesAndExistingCompanionWithReferenceDiagnostic() throws Exception {
        for (String source : List.of(
                single("producer", "Actions", "java.util.List", ""),
                single("producer", "Actions", "Hidden", "private static final class Hidden {}"),
                single("producer", "Actions", "Hidden.Visible", "static final class Hidden { public static final class Visible {} }"))) {
            Path classes = indexed(compile(Map.of("producer/Actions.java", source), runtimeClasspath()));
            var loaded = ReferenceArchives.read(classes, "producer:invalid-shape").orElseThrow();
            var failure = assertThrows(IllegalArgumentException.class,
                    () -> ReferenceJavaGenerator.generate(List.of(loaded), with(classes)));
            assertTrue(failure.getMessage().contains("producer.Actions#FETCH [producer.fetch]"), failure.getMessage());
            assertTrue(failure.getMessage().contains("Raw generic") || failure.getMessage().contains("publicly accessible"), failure.getMessage());
        }
        Path collision = indexed(compile(Map.of(
                "producer/Actions.java", single("producer", "Actions", "String", ""),
                "producer/ActionsReferences.java", "package producer; public final class ActionsReferences {}"), runtimeClasspath()));
        var loaded = ReferenceArchives.read(collision, "producer:collision").orElseThrow();
        var failure = assertThrows(IllegalArgumentException.class,
                () -> ReferenceJavaGenerator.generate(List.of(loaded), with(collision)));
        assertTrue(failure.getMessage().contains("producer.Actions#FETCH [producer.fetch]"), failure.getMessage());
        assertTrue(failure.getMessage().contains("companion conflicts"), failure.getMessage());
    }

    @Test void missingStaleAndShadowedClasspathOwnersFailBeforeEmittingFactories() throws Exception {
        String source = single("producer", "Actions", "String", "");
        Path original = indexed(compile(Map.of("producer/Actions.java", source), runtimeClasspath()));
        var loaded = ReferenceArchives.read(original, "producer:original").orElseThrow();
        var absent = assertThrows(IllegalArgumentException.class,
                () -> ReferenceJavaGenerator.generate(List.of(loaded), runtimeClasspath()));
        assertTrue(absent.getMessage().contains("producer.Actions#FETCH [producer.fetch]"), absent.getMessage());
        assertTrue(absent.getMessage().contains("missing"), absent.getMessage());

        // The owner keeps the same Java name but changes its real field type and bytes.
        Path replacement = compile(Map.of("producer/Actions.java", source.replace("Contract<String,String>", "Contract<Integer,String>")), runtimeClasspath());
        var shadowing = new ArrayList<>(with(replacement)); shadowing.add(original);
        var stale = assertThrows(IllegalArgumentException.class,
                () -> ReferenceJavaGenerator.generate(List.of(loaded), shadowing));
        assertTrue(stale.getMessage().contains("producer.Actions#FETCH [producer.fetch]"), stale.getMessage());
        assertTrue(stale.getMessage().contains("stale or shadowed"), stale.getMessage());
    }

    @Test void aProducerExportOverrideDoesNotGrantGeneratedConsumersAccessToJdkInternals() throws Exception {
        Path owner = indexed(compile(Map.of("producer/Actions.java",
                single("producer", "Actions", "jdk.internal.misc.Unsafe", "")), runtimeClasspath(),
                List.of("-source", "25", "-target", "25", "--add-exports", "java.base/jdk.internal.misc=ALL-UNNAMED")));
        var loaded = ReferenceArchives.read(owner, "producer:unexported-jdk-type").orElseThrow();
        var failure = assertThrows(IllegalArgumentException.class,
                () -> ReferenceJavaGenerator.generate(List.of(loaded), with(owner)));
        assertTrue(failure.getMessage().contains("producer.Actions#FETCH [producer.fetch]"), failure.getMessage());
    }

    @Test void generatedFactoriesRejectRuntimeIdAndSchemaDriftBeforeTouchingNativeBridgeOrRequestContext() throws Exception {
        String producer = """
                package producer;
                import jx.*;
                public final class ValidationActions {
                    public static String inputSchema = "input-v1", outputSchema = "output-v1", stateSchema = "state-v1";
                    private static WireCodec<String> codec(java.util.function.Supplier<String> schema) {
                        return new WireCodec<>() {
                            public String schema() { return schema.get(); }
                            public String encode(String value) { return value; }
                            public String decode(String value) { return value; }
                        };
                    }
                    @ServerReference(id="producer.fetch", module="producer.actions", exportName="fetch", inputSchema="input-v1", outputSchema="output-v1")
                    public static final ServerFunction.Contract<String,String> FETCH = new ServerFunction.Contract<>(
                            "producer.fetch", codec(() -> inputSchema), codec(() -> outputSchema));
                    @ServerReference(id="producer.save", module="producer.actions", exportName="save", inputSchema="state-v1", outputSchema="state-v1")
                    public static final ServerFormAction.Contract<String> SAVE = new ServerFormAction.Contract<>("producer.save", codec(() -> stateSchema));
                    @ClientReference(id="producer.panel", module="producer.client", exportName="Panel", propsSchema="state-v1")
                    public static final ClientPropsContract<String> PANEL = new ClientPropsContract<>("producer.panel", codec(() -> stateSchema));
                    @ClientReference(id="producer.bad-panel", module="producer.client", exportName="BadPanel", propsSchema="state-v1")
                    public static final ClientPropsContract<String> BAD_PANEL = new ClientPropsContract<>("producer.different", codec(() -> stateSchema));
                    @ClientReference(id="producer.null-panel", module="producer.client", exportName="NullPanel", propsSchema="state-v1")
                    public static final ClientPropsContract<String> NULL_PANEL = null;
                    @ServerReference(id="producer.bad-id", module="producer.actions", exportName="badId", inputSchema="input-v1", outputSchema="output-v1")
                    public static final ServerFunction.Contract<String,String> BAD_ID = new ServerFunction.Contract<>(
                            "producer.different", codec(() -> inputSchema), codec(() -> outputSchema));
                    @ServerReference(id="producer.null", module="producer.actions", exportName="nullContract", inputSchema="input-v1", outputSchema="output-v1")
                    public static final ServerFunction.Contract<String,String> NULL = null;
                }
                """;
        Path owner = indexed(compile(Map.of("producer/ValidationActions.java", producer), runtimeClasspath()));
        var loaded = ReferenceArchives.read(owner, "producer:runtime-validation").orElseThrow();
        var sources = ReferenceJavaGenerator.generate(List.of(loaded), with(owner));
        var consumer = new java.util.LinkedHashMap<String,String>();
        for (var source : sources) consumer.put(source.path().toString(), source.content());
        consumer.put("producer/RuntimeProbe.java", """
                package producer;
                public final class RuntimeProbe {
                    private static int contexts;
                    private static void mismatch(Runnable call, String id) {
                        try { call.run(); throw new AssertionError("Accepted mismatched " + id); }
                        catch (IllegalStateException expected) {
                            if (!expected.getMessage().contains(id)) throw new AssertionError(expected);
                        }
                    }
                    public static void main(String[] args) {
                        ValidationActions.inputSchema = "input-v2";
                        mismatch(() -> ValidationActionsReferences.bindFETCH(null), "producer.fetch");
                        ValidationActions.inputSchema = "input-v1";
                        ValidationActions.outputSchema = "output-v2";
                        mismatch(() -> ValidationActionsReferences.exportFETCH(
                                () -> { contexts++; return "verified"; },
                                (context, input) -> jx.Promise.resolved(input)), "producer.fetch");
                        ValidationActions.outputSchema = "output-v1";
                        mismatch(() -> ValidationActionsReferences.bindBAD_ID(null), "producer.bad-id");
                        ValidationActions.stateSchema = "state-v2";
                        mismatch(() -> ValidationActionsReferences.bindSAVE(null), "producer.save");
                        mismatch(() -> ValidationActionsReferences.bindPANEL(null), "producer.panel");
                        mismatch(() -> ValidationActionsReferences.exportPANEL(null,
                                value -> { contexts++; return value; }), "producer.panel");
                        ValidationActions.stateSchema = "state-v1";
                        mismatch(() -> ValidationActionsReferences.bindBAD_PANEL(null), "producer.bad-panel");
                        try { ValidationActionsReferences.bindNULL_PANEL(null); throw new AssertionError("Accepted null client contract"); }
                        catch (NullPointerException expected) {
                            if (!"Client props contract is null".equals(expected.getMessage())) throw new AssertionError(expected);
                        }
                        ValidationActions.stateSchema = "state-v2";
                        mismatch(() -> ValidationActionsReferences.exportSAVE(
                                () -> { contexts++; return "verified"; },
                                (context, previous, fields) -> jx.Promise.resolved(previous)), "producer.save");
                        try { ValidationActionsReferences.bindNULL(null); throw new AssertionError("Accepted null contract"); }
                        catch (NullPointerException expected) {
                            if (!"Reference contract is null".equals(expected.getMessage())) throw new AssertionError(expected);
                        }
                        if (contexts != 0) throw new AssertionError("Validation invoked request context");
                    }
                }
                """);
        Path compiled = compile(consumer, with(owner));
        var classpath = new ArrayList<>(with(owner)); classpath.addFirst(compiled);
        Path output = directory.resolve("runtime-validation.log");
        Process process = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-cp", classpath(classpath), "producer.RuntimeProbe").redirectErrorStream(true).redirectOutput(output.toFile()).start();
        try {
            assertTrue(process.waitFor(30, TimeUnit.SECONDS), "Runtime validation subprocess timed out");
            assertEquals(0, process.exitValue(), () -> read(output));
        } finally { if (process.isAlive()) process.destroyForcibly(); }
    }

    private String single(String packageName, String owner, String inputType, String declarations) {
        return "package " + packageName + "; import jx.*; public final class " + owner + " { " + declarations
                + " @ServerReference(id=\"" + packageName + ".fetch\", module=\"" + packageName + ".actions\", exportName=\"fetch\","
                + " inputSchema=\"input-v1\", outputSchema=\"output-v1\")"
                + " public static final ServerFunction.Contract<" + inputType + ",String> FETCH = null; }";
    }

    private Path compile(Map<String,String> sources, List<Path> classpath) throws Exception {
        return compile(sources, classpath, List.of("--release", "25"));
    }

    private Path compile(Map<String,String> sources, List<Path> classpath, List<String> languageOptions) throws Exception {
        Path root = Files.createDirectories(directory.resolve("compile-" + ++sequence));
        Path classes = Files.createDirectories(root.resolve("classes"));
        var paths = new ArrayList<Path>();
        for (var source : sources.entrySet()) {
            Path path = root.resolve("src").resolve(source.getKey());
            Files.createDirectories(path.getParent()); Files.writeString(path, source.getValue()); paths.add(path);
        }
        var compiler = ToolProvider.getSystemJavaCompiler(); assertNotNull(compiler);
        var diagnostics = new DiagnosticCollector<JavaFileObject>();
        var options = new ArrayList<>(languageOptions);
        options.addAll(List.of("-proc:none", "-classpath", classpath(classpath), "-d", classes.toString()));
        try (var files = compiler.getStandardFileManager(diagnostics, null, StandardCharsets.UTF_8)) {
            boolean success = compiler.getTask(null, files, diagnostics, options,
                    null, files.getJavaFileObjectsFromPaths(paths)).call();
            assertTrue(success, diagnostics.getDiagnostics().toString());
        }
        return classes;
    }

    private Path indexed(Path classes) throws IOException {
        Path descriptor = classes.resolve(ReferenceIndex.RESOURCE);
        Files.createDirectories(descriptor.getParent()); Files.write(descriptor, ReferenceArchives.scanDirectory(classes).bytes());
        return classes;
    }

    private Path archive(Path classes) throws IOException {
        indexed(classes);
        Path jar = directory.resolve("producer-" + ++sequence + ".jar");
        try (var output = new ZipOutputStream(Files.newOutputStream(jar)); var files = Files.walk(classes)) {
            for (Path file : files.filter(Files::isRegularFile).sorted().toList()) {
                output.putNextEntry(new ZipEntry(classes.relativize(file).toString().replace('\\', '/')));
                output.write(Files.readAllBytes(file)); output.closeEntry();
            }
        }
        return jar;
    }

    private List<Path> with(Path producer) throws Exception {
        var paths = new ArrayList<Path>(); paths.add(producer); paths.addAll(runtimeClasspath()); return paths;
    }
    private List<Path> runtimeClasspath() throws Exception {
        return List.of(location(jx.ServerReference.class), location(jx.react.ReactServerFunctions.class), location(org.teavm.jso.JSObject.class));
    }
    private static Path location(Class<?> type) throws Exception {
        return Path.of(type.getProtectionDomain().getCodeSource().getLocation().toURI());
    }
    private static String classpath(List<Path> paths) {
        return paths.stream().map(Path::toString).collect(java.util.stream.Collectors.joining(File.pathSeparator));
    }
    private static String read(Path path) {
        try { return Files.readString(path); } catch (IOException failure) { return failure.toString(); }
    }
}
