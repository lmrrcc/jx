package jx.compiler;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class SourceSiteLoweringTest {
    @TempDir Path directory;

    @Test void sameLineTagsHaveSeparateMappedSitesAndPreserveMutableLocalEvaluation() throws Exception {
        String text = """
                package demo;
                public final class Example {
                    public static jx.View render() {
                        int next = 0;
                        jx.View first = <span>{next++}</span>; jx.View second = <span>{next++}</span>;
                        return <>{first}{second}{next}</>;
                    }
                }
                """;
        var compiler = new JxCompiler();
        var input = new SourceFile(directory.resolve("Example.jx"), text);
        var compilation = compiler.compile(List.of(input,
                new SourceFile(directory.resolve("ZOther.jx"),
                        "package demo; class Example__JxSourceSites {} class ZOther {}")));
        assertTrue(compilation.successful(), compilation.diagnostics().toString());
        var generated = compilation.generatedSources().getFirst();
        assertEquals(List.of("demo.Example", "demo.Example__JxSourceSites1"), generated.topLevelTypes());
        int first = text.indexOf("<span>"), second = text.indexOf("<span>", first + 1), fragment = text.indexOf("<>");
        for (int index = 0; index < 3; index++) {
            int declaration = generated.javaSource().indexOf("static final jx.spi.SourceSite site" + index);
            assertTrue(declaration >= 0);
            assertEquals(List.of(first, second, fragment).get(index).intValue(), generated.sourceMap().sourceOffset(declaration));
            assertTrue(generated.sourceMap().editableSourceSpan(new SourceSpan(declaration, declaration + 1)).isEmpty());
        }
        Path probe = directory.resolve("Probe.java");
        Files.writeString(probe, """
                package demo;
                public final class Probe {
                    public static void main(String[] arguments) {
                        var result = (jx.View.Fragment) Example.render();
                        var first = (jx.View.Element) result.children().get(0);
                        var second = (jx.View.Element) result.children().get(1);
                        if (!first.children().equals(java.util.List.of(new jx.View.Text("0")))
                            || !second.children().equals(java.util.List.of(new jx.View.Text("1")))
                            || !result.children().get(2).equals(new jx.View.Text("2")))
                            throw new AssertionError("Construction changed Java evaluation order");
                    }
                }
                """);
        var sources = new ArrayList<Path>(); sources.add(probe);
        try (var files = Files.walk(Path.of("..", "jx-core", "src", "main", "java"))) {
            sources.addAll(files.filter(path -> path.toString().endsWith(".java")).sorted().toList());
        }
        Path classes = directory.resolve("classes");
        assertEquals(List.of(), compiler.check(compilation, sources, List.of(), classes));
        var process = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-cp", classes.toString(), "demo.Probe").redirectErrorStream(true).start();
        assertTrue(process.waitFor(10, java.util.concurrent.TimeUnit.SECONDS));
        assertEquals(0, process.exitValue(), new String(process.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
    }

    @Test void editorProjectionRemainsAuthoredAndHolderAvoidsValidJavaNames() {
        var compiler = new JxCompiler();
        var input = new SourceFile(directory.resolve("Example.jx"), "class Example { Object render() { return <p/>; } }");
        var editor = EditorProjection.project(List.of(input)).getFirst();
        assertFalse(editor.javaSource().contains("SourceViews"));
        assertFalse(editor.javaSource().contains("GeneratedSourceSite"));
        assertEquals(List.of("Example"), editor.topLevelTypes());
        var collision = compiler.compile(List.of(new SourceFile(input.path(),
                input.content() + " class Example__JxSourceSites {}")));
        assertTrue(collision.successful(), collision.diagnostics().toString());
        assertTrue(collision.generatedSources().getFirst().javaSource().contains("class Example__JxSourceSites1"));
        for (String declaration : List.of(
                "class Example { Object render(Object Example__JxSourceSites) { return <p/>; } }",
                "class Example { Object render() { int Example__JxSourceSites = 0; return <p/>; } }",
                "class Example<Example__JxSourceSites> { Object render() { return <p/>; } }")) {
            var shadowed = compiler.compile(List.of(new SourceFile(input.path(), declaration)));
            assertTrue(shadowed.successful(), shadowed.diagnostics().toString());
            assertTrue(shadowed.generatedSources().getFirst().javaSource().contains("Example__JxSourceSites1.site0"));
        }
    }

    @Test void diagnosticHolderNamesDoNotAffectHookCheckpointSignatures() {
        String source = """
                @jx.Component public class Example {
                    public static jx.View render() {
                        var value = jx.Hooks.useState(<span/>);
                        return <p/>;
                    }
                }
                """;
        var compiler = new JxCompiler();
        var plain = compiler.compile(List.of(new SourceFile(directory.resolve("Example.jx"), source)));
        var renamed = compiler.compile(List.of(new SourceFile(directory.resolve("Example.jx"),
                source.replace("var value", "int Example__JxSourceSites = 0; var value"))));
        assertTrue(plain.successful(), plain.diagnostics().toString());
        assertTrue(renamed.successful(), renamed.diagnostics().toString());
        var pattern = java.util.regex.Pattern.compile("jx-hooks-v1:[a-f0-9]{64}");
        var first = pattern.matcher(plain.generatedSources().getFirst().javaSource());
        var second = pattern.matcher(renamed.generatedSources().getFirst().javaSource());
        assertTrue(first.find()); assertTrue(second.find()); assertEquals(first.group(), second.group());
    }
}
