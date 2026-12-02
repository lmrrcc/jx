package jx.compiler;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class ClassSmallScalarsTest {
    @TempDir Path directory;
    private final JxCompiler compiler = new JxCompiler();
    private static final String SOURCE = """
            package demo;
            import jx.*;
            @Component
            public final class Small extends PureComponent<Small.Props, Small.Model, Void> {
                public record Props(byte tiny, short small, char letter, Byte boxedTiny, Short boxedSmall, Character boxedLetter) {}
                public record Model(byte tiny, short small, char letter, Byte boxedTiny, Short boxedSmall, Character boxedLetter,
                                    Presence<Byte> sparseTiny, Presence<Short> sparseSmall, Presence<Character> sparseLetter) {}
                public Small(Props props) {
                    super(props, new Model(props.tiny(), props.small(), props.letter(), props.boxedTiny(), props.boxedSmall(),
                        props.boxedLetter(), Presence.absent(), Presence.undefined(), Presence.present(null)));
                }
                public void update() {
                    setState(statePatch().withTiny((byte) -128).withSmall((short) 32767).withLetter('x')
                        .withBoxedTiny(null).withBoxedSmall(null).withBoxedLetter(null)
                        .withSparseTiny((byte) 127).undefinedSparseSmall().withSparseLetter(null).build());
                }
                public View render() { return <p>{state().letter()}</p>; }
            }
            """;

    @Test void primitiveBoxedAndSparseValuesCompileInBothJavaProjections() throws Exception {
        SourceFile source = new SourceFile(directory.resolve("Small.jx"), SOURCE);
        Compilation normal = compiler.compile(List.of(source));
        assertTrue(normal.successful(), normal.diagnostics().toString());
        for (boolean editor : List.of(false, true)) {
            Compilation result = editor ? new Compilation(EditorProjection.project(List.of(source)), List.of(), List.of()) : normal;
            assertEquals(List.of(), check(result, "compiled-" + editor));
        }
    }

    @Test void aWideUpdateArgumentRemainsAnErrorAtTheAuthoredCall() throws Exception {
        String text = SOURCE.replace("withTiny((byte) -128)", "withTiny(128)");
        SourceFile source = new SourceFile(directory.resolve("Small.jx"), text);
        Compilation normal = compiler.compile(List.of(source));
        assertTrue(normal.successful(), normal.diagnostics().toString());
        for (boolean editor : List.of(false, true)) {
            Compilation result = editor ? new Compilation(EditorProjection.project(List.of(source)), List.of(), List.of()) : normal;
            List<Diagnostic> errors = check(result, "invalid-" + editor);
            assertTrue(errors.stream().anyMatch(error -> error.severity() == Diagnostic.Severity.ERROR
                    && error.source().equals(source.path()) && error.line() == source.line(text.indexOf("withTiny(128)"))), errors.toString());
        }
    }

    private List<Diagnostic> check(Compilation result, String output) throws Exception {
        try (var files = Files.walk(Path.of("..", "jx-core", "src", "main", "java"))) {
            return compiler.check(result, files.filter(path -> path.toString().endsWith(".java")).sorted().toList(),
                    List.of(), directory.resolve(output));
        }
    }
}
