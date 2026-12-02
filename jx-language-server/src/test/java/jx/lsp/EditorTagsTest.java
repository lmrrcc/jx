package jx.lsp;

import java.nio.file.Path;
import java.util.List;
import jx.compiler.JxCompiler;
import jx.compiler.SourceFile;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EditorTagsTest {
    private final SourceFile panel = new SourceFile(Path.of("p/Panel.jx"), """
            package p; import jx.*; @Component public class Panel {
                public record Props(View children) {}
                public static View render(Props props) { return <div>{props.children()}</div>; }
            }
            """);

    @Test void resolvesOpeningClosingAndQualifiedTagsWithoutTouchingTextOrComments() {
        String text = """
                package q; import jx.*; import p.Panel;
                // <Panel> is not a reference; neither is the string below.
                @Component public class Screen {
                    static String text = "<Panel>";
                    public static View render() {
                        return <Panel>Panel text {true ? <p.Panel/> : <span/>}</Panel>;
                    }
                }
                """;
        var source = new SourceFile(Path.of("q/Screen.jx"), text);
        var result = EditorTags.collect(source, new JxCompiler().compile(List.of(source, panel)));
        assertTrue(result.complete());
        assertEquals(3, result.tags().size());
        assertTrue(result.tags().stream().allMatch(tag -> tag.qualifiedName().equals("p.Panel")
                && text.substring(tag.span().start(), tag.span().end()).equals("Panel")));
        assertEquals(List.of(text.indexOf("return <Panel") + "return <".length(),
                        text.lastIndexOf("</Panel>") + 2, text.indexOf("<p.Panel") + 3),
                result.tags().stream().map(tag -> tag.span().start()).toList());
    }

    @Test void incompleteUnknownAndAmbiguousTagsRejectStructuralRenameMetadata() {
        for (String markup : List.of("<Panel>", "<Unknown/>", "<Panel>text</Wrong>")) {
            var source = new SourceFile(Path.of("Screen.jx"), "import jx.*; import p.Panel; @Component class Screen { "
                    + "public static View render() { return " + markup + "; } }");
            assertFalse(EditorTags.collect(source, new JxCompiler().compile(List.of(source, panel))).complete(), markup);
        }
        var other = new SourceFile(Path.of("r/Panel.jx"), panel.content().replace("package p;", "package r;"));
        var source = new SourceFile(Path.of("Screen.jx"), "import jx.*; import p.*; import r.*; @Component class Screen { "
                + "public static View render() { return <Panel/>; } }");
        assertFalse(EditorTags.collect(source, new JxCompiler().compile(List.of(source, panel, other))).complete());
    }
}
