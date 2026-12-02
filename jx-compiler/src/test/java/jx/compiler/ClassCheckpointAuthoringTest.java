package jx.compiler;

import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class ClassCheckpointAuthoringTest {
    @TempDir Path directory;
    private final JxCompiler compiler = new JxCompiler();
    private static final String PANEL = """
            package demo;
            import jx.*;
            @Component @NullableState
            public final class Panel extends ClassComponent<Panel.Props, Panel.Model, Void> {
                public record Props(String label) {}
                public record Model(Presence<Integer> count) {}
                public static final ClassComponentType.Checkpoint<Model> stateCheckpoint =
                    new ClassComponentType.Checkpoint<>("panel:1", new StateCodec<>() {
                        public String schema() { return "count:1"; }
                        public String encode(Model state) { return state == null ? "null" : "absent"; }
                        public Model decode(String text) {
                            return text.equals("null") ? null : new Model(Presence.absent());
                        }
                    });
                public Panel(Props props) { super(props, null); }
                public View render() { return <p>{props().label()}</p>; }
            }
            """;

    @Test void descriptorAndRegistryUseTheDeclaredCodecForNormalAndPureClasses() throws Exception {
        for (boolean pure : List.of(false, true)) {
            String text = pure ? PANEL.replace("extends ClassComponent", "extends PureComponent") : PANEL;
            SourceFile source = new SourceFile(directory.resolve("Panel.jx"), text);
            Compilation compilation = compiler.compile(List.of(source));
            assertTrue(compilation.successful(), compilation.diagnostics().toString());
            Path probe = directory.resolve("Probe.java");
            Files.writeString(probe, """
                    package demo;
                    public final class Probe {
                        public static boolean verify() {
                            var type = Panel.JX;
                            if (type.checkpoint() == null) return false;
                            var registry = new jx.ClassCheckpointRegistry(java.util.List.of(type));
                            registry.validate("panel:1", "count:1", "null");
                            registry.validate("panel:1", "count:1", "absent");
                            return type.checkpoint().codec() == Panel.stateCheckpoint.codec()
                                && type.checkpoint().signature().equals("panel:1")
                                && type.nullableState() && type.create(new Panel.Props("test")).state() == null;
                        }
                    }
                    """);
            String output = "normal-" + pure;
            assertEquals(List.of(), check(compilation, List.of(probe), output));
            try (var loader = new URLClassLoader(new java.net.URL[]{directory.resolve(output).toUri().toURL()}, null)) {
                assertEquals(true, loader.loadClass("demo.Probe").getMethod("verify").invoke(null));
            }
            Compilation editor = new Compilation(EditorProjection.project(List.of(source)), List.of(), List.of());
            assertEquals(List.of(), check(editor, List.of(), output + "-editor"));
        }
    }

    @Test void invalidCheckpointDeclarationsAreReportedAtTheAuthoredMember() {
        for (String declaration : List.of(
                "private static final ClassComponentType.Checkpoint<Model> stateCheckpoint = null;",
                "public static ClassComponentType.Checkpoint<Model> stateCheckpoint = null;",
                "public final ClassComponentType.Checkpoint<Model> stateCheckpoint = null;",
                "public static final ClassComponentType.Checkpoint<Props> stateCheckpoint = null;",
                "public static final ClassComponentType.Checkpoint stateCheckpoint = null;",
                "public static final foreign.jx.ClassComponentType.Checkpoint<Model> stateCheckpoint = null;",
                "public static final Object stateCheckpoint = null;",
                "public static ClassComponentType.Checkpoint<Model> stateCheckpoint() { return null; }")) {
            String text = PANEL.substring(0, PANEL.indexOf("    public static final")) + "    " + declaration + "\n"
                    + PANEL.substring(PANEL.indexOf("    public Panel("));
            var source = new SourceFile(directory.resolve("Panel.jx"), text);
            var result = compiler.compile(List.of(source));
            assertTrue(result.diagnostics().stream().anyMatch(error -> error.code().equals("JX111")
                    && error.source().equals(source.path()) && error.line() == source.line(text.indexOf(declaration))), result.diagnostics().toString());
        }
    }

    @Test void resolvesQualifiedNestedImportsAndRejectsShadowedCheckpointTypes() throws Exception {
        for (String text : List.of(
                PANEL.replace("ClassComponentType.Checkpoint", "jx.ClassComponentType.Checkpoint"),
                PANEL.replace("import jx.*;", "import jx.*; import jx.ClassComponentType.Checkpoint;")
                        .replace("ClassComponentType.Checkpoint", "Checkpoint")
                        .replace("import jx.Checkpoint;", "import jx.ClassComponentType.Checkpoint;"))) {
            var result = compiler.compile(List.of(new SourceFile(directory.resolve("Panel.jx"), text)));
            assertTrue(result.successful(), result.diagnostics().toString());
            assertTrue(result.components().getFirst().classSpec().stateCheckpoint());
            assertEquals(List.of(), check(result, List.of(), "qualified-" + text.hashCode()));
        }
        for (String text : List.of(
                PANEL.replace("import jx.*;", "import jx.*; import foreign.ClassComponentType;"),
                PANEL.replace("    public record Props", "    public static final class ClassComponentType {}\n    public record Props"))) {
            var result = compiler.compile(List.of(new SourceFile(directory.resolve("Panel.jx"), text)));
            assertTrue(result.diagnostics().stream().anyMatch(error -> error.code().equals("JX111")), result.diagnostics().toString());
        }
    }

    @Test void wrongCodecTypeIsAJavacErrorMappedToTheAuthoredDeclaration() throws Exception {
        String text = PANEL.replace("new StateCodec<>()", "new StateCodec<Props>()")
                .replace("encode(Model state)", "encode(Props state)")
                .replace("public Model decode(String text)", "public Props decode(String text)")
                .replace("new Model(Presence.absent())", "new Props(\"decoded\")");
        SourceFile source = new SourceFile(directory.resolve("Panel.jx"), text);
        for (boolean editor : List.of(false, true)) {
            var result = editor ? new Compilation(EditorProjection.project(List.of(source)), List.of(), List.of())
                    : compiler.compile(List.of(source));
            assertTrue(result.successful(), result.diagnostics().toString());
            var errors = check(result, List.of(), "wrong-codec-" + editor);
            assertTrue(errors.stream().anyMatch(error -> error.severity() == Diagnostic.Severity.ERROR
                    && error.source().equals(source.path()) && error.line() == source.line(text.indexOf("new ClassComponentType.Checkpoint<>"))), errors.toString());
        }
    }

    private List<Diagnostic> check(Compilation compilation, List<Path> extra, String output) throws Exception {
        List<Path> java = new ArrayList<>(extra);
        try (var files = Files.walk(Path.of("..", "jx-core", "src", "main", "java"))) {
            java.addAll(files.filter(path -> path.toString().endsWith(".java")).sorted().toList());
        }
        return compiler.check(compilation, java, List.of(), directory.resolve(output));
    }
}
