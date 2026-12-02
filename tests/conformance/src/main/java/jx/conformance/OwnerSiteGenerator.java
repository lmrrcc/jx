package jx.conformance;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.teavm.backend.javascript.codegen.SourceWriter;
import org.teavm.backend.javascript.spi.Generator;
import org.teavm.backend.javascript.spi.GeneratorContext;
import org.teavm.model.MethodDescriptor;
import org.teavm.model.MethodReference;
import org.teavm.model.TextLocation;
import org.teavm.model.ValueType;
import org.teavm.model.VariableReader;
import org.teavm.model.instructions.AbstractInstructionReader;
import org.teavm.model.instructions.InvocationType;

/** Test-only use of the public TeaVM JavaScript generator SPI. The original
 * bytecode supplies the actual factory creation location; no class is initialized
 * and no source position or JavaScript URL is invented. */
public final class OwnerSiteGenerator implements Generator {
    @Override public void generate(GeneratorContext context, SourceWriter writer, MethodReference method) {
        if (!Set.of("firstSite", "secondSite", "retainedSite").contains(method.getName()))
            throw new IllegalArgumentException("Unexpected owner factory probe method: " + method);
        var owner = context.getInitialClassSource().get(method.getClassName());
        if (owner == null) throw new IllegalStateException("Factory probe owner is absent: " + method.getClassName());
        var initializer = owner.getMethod(new MethodDescriptor("<clinit>", ValueType.VOID));
        if (initializer == null || initializer.getProgram() == null)
            throw new IllegalStateException("Factory probe owner has no bytecode initializer: " + method.getClassName());
        var locations = new ArrayList<TextLocation>();
        for (var block : initializer.getProgram().getBasicBlocks()) {
            block.readAllInstructions(new AbstractInstructionReader() {
                private TextLocation current;
                @Override public void location(TextLocation value) { current = value; }
                @Override public void invoke(VariableReader receiver, VariableReader instance,
                        MethodReference invoked, List<? extends VariableReader> arguments, InvocationType type) {
                    if (invoked.equals(method)) {
                        if (current == null || current.isEmpty())
                            throw new IllegalStateException("Factory probe call has no original bytecode location");
                        locations.add(current);
                    }
                }
            });
        }
        if (locations.size() != 1) throw new IllegalStateException("Expected one factory probe call, got " + locations.size());
        var location = locations.getFirst();
        var react = context.importModule("react");
        // Use the current emitted method layer. A new debug-location layer has no
        // class/method identity and is not selected by TeaVM's source-map iterator.
        writer.emitLocation(location.getFileName(), location.getLine());
        writer.emitStatementStart();
        writer.append("return function ").append(method.getName()).append("(child, id) {").newLine().indent();
        writer.emitLocation(location.getFileName(), location.getLine());
        writer.emitStatementStart();
        writer.append("return ").append(react).append(".createElement(child, {id: id});").newLine();
        writer.outdent().append("};").newLine();
        writer.emitLocation(null, -1);
    }
}
