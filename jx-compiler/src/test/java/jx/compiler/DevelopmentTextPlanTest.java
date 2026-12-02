package jx.compiler;

import java.nio.file.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class DevelopmentTextPlanTest {
    @TempDir Path output;
    private static SourceFile source(String body) {
        return new SourceFile(Path.of("App.jx"), "import jx.*; @Component public final class App { public static View render() { return " + body + "; } }");
    }
    private static DevelopmentTextPlan plan(String body) { return DevelopmentTextPlan.analyze(List.of(source(body))).orElseThrow(); }

    @Test void onlyDomTextCanChangeWithoutChangingTheCheckedStructure() {
        var original = plan("<div><h1>Hello &amp; world</h1><p>{\"Java\"}</p></div>");
        var updated = plan("<div><h1>Longer &lt;value&gt;</h1><p>{\"Java\"}</p></div>");
        assertEquals(original.structure(), updated.structure());
        assertEquals(original.entries().getFirst().id(), updated.entries().getFirst().id());
        assertEquals("Longer <value>", updated.entries().getFirst().value());
        for (String changed : List.of("<section><h1>Hello &amp; world</h1><p>{\"Java\"}</p></section>",
                "<div><h1 title=\"changed\">Hello &amp; world</h1><p>{\"Java\"}</p></div>",
                "<div><h1>Hello &amp; world</h1><p>{\"changed Java\"}</p></div>",
                "<div><h1></h1><p>{\"Java\"}</p></div>"))
            assertNotEquals(original.structure(), plan(changed).structure());
        assertTrue(DevelopmentTextPlan.analyze(List.of(source("<h1>broken</h2>"))).isEmpty());
    }

    @Test void excludesRawTextFormCustomElementAndComponentChildContracts() {
        for (String tag : List.of("script", "style", "textarea", "title", "option", "select", "custom-element", "Other")) {
            var a = plan("<" + tag + ">first</" + tag + ">");
            var b = plan("<" + tag + ">second</" + tag + ">");
            assertTrue(a.entries().isEmpty(), tag);
            assertNotEquals(a.structure(), b.structure(), tag);
        }
        assertTrue(DevelopmentTextPlan.analyze(List.of(source("<p>" + "x".repeat(65_537) + "</p>"))).isEmpty());
        assertTrue(plan("<Other><div>opaque component input</div></Other>").entries().isEmpty());
        assertTrue(plan("inspect(<h1>Java may inspect or transform this value</h1>)").entries().isEmpty());
        assertTrue(plan("<div>{inspect(<h1>Java input</h1>)}</div>").entries().isEmpty());
    }

    @Test void developmentConsumerCompilesAndKeepsOriginalDiagnosticCoordinates() throws Exception {
        var compiler = new JxCompiler();
        var source = source("<h1>Hello</h1>");
        var core = Path.of(jx.View.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        var compiled = compiler.compileDevelopment(List.of(source), List.of(core));
        assertTrue(compiled.generatedSources().getFirst().javaSource().contains("jx.internal.DevelopmentText"));
        assertTrue(compiler.check(compiled, List.of(), List.of(core), output).isEmpty());
        assertFalse(compiler.compile(List.of(source)).generatedSources().getFirst().javaSource().contains("jx.internal.DevelopmentText"));
        var broken = source("<div><h1>A longer literal</h1>{missingValue}</div>");
        var errors = compiler.check(compiler.compileDevelopment(List.of(broken), List.of(core)), List.of(), List.of(core), output);
        assertTrue(errors.stream().anyMatch(d -> d.span().start() == broken.content().indexOf("missingValue")), errors.toString());
    }
}
