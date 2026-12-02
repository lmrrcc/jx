package jx.react;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import org.teavm.backend.javascript.codegen.SourceWriter;
import org.teavm.backend.javascript.spi.Generator;
import org.teavm.backend.javascript.spi.GeneratorContext;
import org.teavm.model.ElementModifier;
import org.teavm.model.FieldReference;
import org.teavm.model.MethodDescriptor;
import org.teavm.model.MethodReference;
import org.teavm.model.TextLocation;
import org.teavm.model.ValueType;
import org.teavm.model.VariableReader;
import org.teavm.model.instructions.AbstractInstructionReader;

/** Build-time public TeaVM extension. Reads original classfile metadata and actual
 * initializer locations; never loads or initializes an application class. */
public final class SourceFactoriesGenerator implements Generator {
    private static final String MARKER = "jx.spi.GeneratedSourceSite";
    private static final ValueType SITE_TYPE = ValueType.object("jx.spi.SourceSite");
    private static final int MAX_CLASSES = 65_536;
    private static final int MAX_SITES = 65_536;

    @Override public void generate(GeneratorContext context, SourceWriter writer, MethodReference method) {
        var names = context.getClassSource().getClassNames();
        if (names.size() > MAX_CLASSES) throw new IllegalStateException("JX source-site scan exceeds 65536 classes");
        var sites = new ArrayList<Site>();
        for (String name : names.stream().sorted().toList()) {
            var owner = context.getInitialClassSource().get(name);
            if (owner == null) continue;
            var declarations = new ArrayList<Declaration>();
            for (var field : owner.getFields()) {
                var marker = field.getAnnotations().get(MARKER);
                if (marker == null) continue;
                if (marker.getValue("version") != null && marker.getValue("version").getInt() != 1)
                    throw new IllegalStateException("Unsupported JX source-site metadata: " + field.getReference());
                if (!field.hasModifier(ElementModifier.STATIC)
                        || !field.hasModifier(ElementModifier.FINAL) || !field.getType().equals(SITE_TYPE))
                    throw new IllegalStateException("JX source site must be a static final SourceSite: " + field.getReference());
                if (declarations.size() >= 4096 || sites.size() + declarations.size() >= MAX_SITES)
                    throw new IllegalStateException("JX source-site scan exceeds 4096 sites/class or 65536 sites total");
                var identity = new jx.spi.SourceSite(name, field.getName()).identity();
                declarations.add(new Declaration(identity, field.getReference()));
            }
            if (declarations.isEmpty()) continue;
            var initializer = owner.getMethod(new MethodDescriptor("<clinit>", ValueType.VOID));
            if (initializer == null || initializer.getProgram() == null)
                throw new IllegalStateException("JX source sites have no initializer: " + name);
            var expected = declarations.stream().map(Declaration::field).collect(java.util.stream.Collectors.toSet());
            var locations = new HashMap<FieldReference,TextLocation>();
            // One bytecode walk per class, not one complete walk for each field.
            for (var block : initializer.getProgram().getBasicBlocks()) {
                block.readAllInstructions(new AbstractInstructionReader() {
                    private TextLocation current;
                    @Override public void location(TextLocation value) { current = value; }
                    @Override public void putField(VariableReader instance, FieldReference target,
                            VariableReader value, ValueType type) {
                        if (!expected.contains(target)) return;
                        if (instance != null || current == null || current.isEmpty())
                            throw new IllegalStateException("JX source site lacks a static bytecode location: " + target);
                        if (locations.putIfAbsent(target, current) != null)
                            throw new IllegalStateException("JX source site has multiple initializations: " + target);
                    }
                });
            }
            for (Declaration declaration : declarations) {
                TextLocation location = locations.get(declaration.field());
                if (location == null) throw new IllegalStateException("JX source site has no field initialization: " + declaration.identity());
                sites.add(new Site(declaration.identity(), location));
            }
        }
        sites.sort(Comparator.comparing(Site::identity));
        String react = context.importModule("react");
        writer.append("var factories = Object.create(null);").newLine();
        for (int index = 0; index < sites.size(); index++) {
            Site site = sites.get(index);
            writer.emitLocation(site.location().getFileName(), site.location().getLine());
            writer.emitStatementStart();
            writer.append("factories[").append(quoted(site.identity())).append("] = function jxSourceSite")
                    .append(index).append("(type, props, children) {").newLine().indent();
            writer.emitLocation(site.location().getFileName(), site.location().getLine());
            writer.emitStatementStart();
            writer.append("return ").append(react).append(".createElement.apply(null, [type, props].concat(children));").newLine();
            writer.outdent().append("};").newLine();
            writer.emitLocation(null, -1);
        }
        writer.append("return Object.freeze(factories);").newLine();
    }

    private record Site(String identity, TextLocation location) {}
    private record Declaration(String identity, FieldReference field) {}

    private static String quoted(String value) {
        StringBuilder result = new StringBuilder("\"");
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            if (character < 32 || character > 126) result.append(String.format(java.util.Locale.ROOT, "\\u%04x", (int) character));
            else if (character == '\\' || character == '"') result.append('\\').append(character);
            else result.append(character);
        }
        return result.append('"').toString();
    }
}
