package jx.lsp;

import java.util.ArrayList;
import java.util.List;
import jx.compiler.Compilation;
import jx.compiler.JxCompiler;
import jx.compiler.SourceContext;
import jx.compiler.SourceFile;
import jx.compiler.SourceSpan;
import jx.compiler.Syntax;

/** Compiler-resolved authored tag identifiers, separate from Java synthetic expressions. */
final class EditorTags {
    record Result(boolean complete, List<EditorProjectionResult.ComponentTag> tags) {
        Result { tags = List.copyOf(tags); }
    }
    static Result collect(SourceFile source, Compilation compilation) {
        var compiler = new JxCompiler();
        var parsed = compiler.parse(source);
        if (!parsed.diagnostics().isEmpty()) return new Result(false, List.of());
        var tags = new ArrayList<EditorProjectionResult.ComponentTag>();
        boolean complete = visit(source, compiler.context(source), compilation, parsed.nodes(), tags);
        return new Result(complete, tags);
    }
    private static boolean visit(SourceFile source, SourceContext context, Compilation compilation,
                                 List<Syntax.Node> nodes, List<EditorProjectionResult.ComponentTag> tags) {
        boolean complete = true;
        for (var node : nodes) {
            if (node instanceof Syntax.Element element) {
                String name = element.name();
                if (!name.isEmpty() && Character.isUpperCase(name.charAt(name.lastIndexOf('.') + 1))) {
                    var resolved = new JxCompiler().resolveComponent(compilation, context, name);
                    if (resolved.isEmpty()) complete = false;
                    else {
                        String qualifiedName = resolved.orElseThrow().qualifiedName();
                        int suffix = name.lastIndexOf('.') + 1;
                        tags.add(new EditorProjectionResult.ComponentTag(qualifiedName,
                                new SourceSpan(element.nameSpan().start() + suffix, element.nameSpan().end())));
                        String text = source.content();
                        int end = element.span().end();
                        // A validated self-closing element has no closing tag. For paired tags,
                        // the parser already establishes this terminal closing delimiter.
                        if (end >= 2 && text.charAt(end - 2) != '/') {
                            int closing = text.lastIndexOf("</", end - 1);
                            int start = closing + 2;
                            if (closing < element.nameSpan().end() || !text.startsWith(name, start)
                                    || !text.substring(start + name.length(), end - 1).isBlank()
                                    || text.charAt(end - 1) != '>') complete = false;
                            else tags.add(new EditorProjectionResult.ComponentTag(qualifiedName,
                                    new SourceSpan(start + suffix, start + name.length())));
                        }
                    }
                }
                complete &= visit(source, context, compilation, element.children(), tags);
                for (var attribute : element.attributes()) if (attribute.expression() != null)
                    complete &= visit(source, context, compilation, attribute.expression().expression(), tags);
            } else if (node instanceof Syntax.Interpolation interpolation)
                complete &= visit(source, context, compilation, interpolation.expression(), tags);
        }
        return complete;
    }
}
