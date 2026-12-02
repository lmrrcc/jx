package jx.compiler.references;

import com.sun.source.util.JavacTask;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.ModuleElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.ArrayType;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.Elements;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.StandardLocation;
import javax.tools.ToolProvider;

/** Emits typed native-reference companion factories from verified producer metadata.
 * javac's public symbol APIs resolve canonical nested Java names and accessibility;
 * no application class is loaded and annotation processors are disabled. Inputs use
 * an ordinary Java classpath. This does not generate general Flight value codecs or
 * configure an application's JPMS module graph. Named JDK module exports are checked.
 *
 * <p>Generated bind/export methods validate the actual contract ID and codec schemas
 * before delegation, and retain the existing request-context/handler ownership rules.
 * Shared ClientPropsContract fields generate client bindings/exports. Legacy
 * component-only metadata does not infer a codec from a component's Java fields.
 */
public final class ReferenceJavaGenerator {
    private ReferenceJavaGenerator() {}
    /** Caller owns writing these immutable, project-relative UTF-8 sources. */
    public record Source(Path path, String content) {
        public Source {
            Objects.requireNonNull(path); Objects.requireNonNull(content);
            if (path.isAbsolute() || !path.normalize().equals(path) || path.startsWith("..") || !path.toString().endsWith(".java"))
                throw new IllegalArgumentException("Invalid generated reference source path");
            if (content.getBytes(StandardCharsets.UTF_8).length > 1024 * 1024) throw new IllegalArgumentException("Generated reference source exceeds one MiB");
        }
    }
    /** Resolves only declarations from verified indexes. Missing/hidden/raw types or
     * classpath shadowing fail with an owner/member/reference diagnostic. */
    public static List<Source> generate(List<ReferenceArchives.Loaded> producers, List<Path> classpath) throws IOException {
        producers = List.copyOf(producers); classpath = List.copyOf(classpath);
        if (producers.size() > 256 || classpath.size() > 512) throw new IllegalArgumentException("Reference source input bound exceeded");
        var index = new ReferenceIndex(producers.stream().flatMap(value -> value.index().entries().stream()).toList());
        var entries = index.entries().stream().filter(value -> value.kind() != ReferenceDescriptor.Kind.CLIENT).toList();
        if (entries.isEmpty()) return List.of();
        var compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler == null) throw new IllegalStateException("Reference source generation requires JDK 25 javac");
        var diagnostics = new DiagnosticCollector<JavaFileObject>();
        try (var files = compiler.getStandardFileManager(diagnostics, Locale.ROOT, StandardCharsets.UTF_8)) {
            files.setLocationFromPaths(StandardLocation.CLASS_PATH, classpath);
            var probe = new SimpleJavaFileObject(URI.create("string:///__jx_reference_probe/Probe.java"), JavaFileObject.Kind.SOURCE) {
                @Override public CharSequence getCharContent(boolean ignoreEncodingErrors) { return "package __jx_reference_probe; final class Probe {}"; }
            };
            if (!(compiler.getTask(null, files, diagnostics, List.of("--release", "25", "-proc:none", "-implicit:none"), null, List.of(probe)) instanceof JavacTask task))
                throw new IllegalStateException("Reference generation requires the standard javac task");
            task.parse(); task.analyze();
            Elements elements = task.getElements();
            Map<String,List<Member>> owners = new java.util.TreeMap<>();
            Map<String,String> sourceOwners = new LinkedHashMap<>();
            for (var entry : entries) {
                var ownerFile = files.getJavaFileForInput(StandardLocation.CLASS_PATH, entry.owner(), JavaFileObject.Kind.CLASS);
                if (ownerFile == null) throw invalid(entry, "Producer owner is missing from the compilation classpath");
                try (var input = ownerFile.openInputStream()) {
                    byte[] bytes = input.readNBytes(ReferenceScanner.MAX_CLASS_BYTES + 1);
                    if (bytes.length > ReferenceScanner.MAX_CLASS_BYTES || !ReferenceScanner.hash(bytes).equals(entry.classHash()))
                        throw invalid(entry, "Producer owner differs from its verified index (stale or shadowed classpath)");
                }
                TypeElement owner = resolveOwner(elements, entry);
                if (owner == null || !elements.getBinaryName(owner).contentEquals(entry.owner())) throw invalid(entry, "Cannot resolve the canonical Java owner");
                publicType(owner, elements, entry);
                String packageName = elements.getPackageOf(owner).getQualifiedName().toString();
                String canonical = owner.getQualifiedName().toString();
                String local = canonical.substring(packageName.isEmpty() ? 0 : packageName.length() + 1).replace('.', '$') + "References";
                String companion = packageName.isEmpty() ? local : packageName + "." + local;
                if (elements.getTypeElement(companion) != null) throw invalid(entry, "Generated companion conflicts with an existing type: " + companion);
                VariableElement field = null;
                for (Element member : owner.getEnclosedElements()) if (member.getKind() == ElementKind.FIELD && member.getSimpleName().contentEquals(entry.member())) {
                    field = (VariableElement) member; break;
                }
                if (field == null || !field.getModifiers().containsAll(Set.of(Modifier.PUBLIC, Modifier.STATIC, Modifier.FINAL)))
                    throw invalid(entry, "Reference field is not public static final");
                if (field.asType().getKind() != TypeKind.DECLARED || !(field.asType() instanceof DeclaredType contract) || !(contract.asElement() instanceof TypeElement contractType))
                    throw invalid(entry, "Reference field has no concrete contract type");
                String expected = switch (entry.kind()) {
                    case FORM -> "jx.ServerFormAction.Contract";
                    case CLIENT_PROPS -> "jx.ClientPropsContract";
                    case CLIENT_NATIVE -> "jx.NativeClientPropsContract";
                    default -> "jx.ServerFunction.Contract";
                };
                int arity = entry.kind() == ReferenceDescriptor.Kind.FUNCTION || entry.kind() == ReferenceDescriptor.Kind.CLIENT_NATIVE ? 2 : 1;
                if (!contractType.getQualifiedName().contentEquals(expected) || contract.getTypeArguments().size() != arity)
                    throw invalid(entry, "Reference field generic contract differs from its verified descriptor");
                var types = new ArrayList<String>();
                int[] budget = {0};
                for (TypeMirror type : contract.getTypeArguments()) types.add(javaType(type, elements, entry, budget));
                owners.computeIfAbsent(companion, ignored -> new ArrayList<>()).add(new Member(entry, canonical, types));
                String previous = sourceOwners.putIfAbsent(companion, entry.owner());
                if (previous != null && !previous.equals(entry.owner())) throw invalid(entry, "Generated companion name collision");
            }
            if (diagnostics.getDiagnostics().stream().anyMatch(value -> value.getKind() == Diagnostic.Kind.ERROR))
                throw new IllegalArgumentException("Cannot resolve reference producer types: " + diagnostics.getDiagnostics().stream()
                        .filter(value -> value.getKind() == Diagnostic.Kind.ERROR).limit(8).map(value -> value.getMessage(Locale.ROOT)).toList());
            var result = new ArrayList<Source>();
            for (var owner : owners.entrySet()) result.add(new Source(Path.of(owner.getKey().replace('.', '/') + ".java"), source(owner.getKey(), owner.getValue())));
            return List.copyOf(result);
        }
    }
    private record Member(ReferenceDescriptor descriptor, String owner, List<String> types) {}
    private static TypeElement resolveOwner(Elements elements, ReferenceDescriptor entry) {
        String binary = entry.owner();
        TypeElement direct = elements.getTypeElement(binary);
        if (direct != null && elements.getBinaryName(direct).contentEquals(binary)) return direct;
        int packageEnd = binary.lastIndexOf('.') + 1;
        int[] budget = {0};
        // A dollar may be an identifier character or a nesting separator. Resolve
        // actual public symbols and compare binary identities; never replace it
        // blindly with a dot in source names.
        for (int split = binary.indexOf('$', packageEnd + 1); split >= 0; split = binary.indexOf('$', split + 1)) {
            TypeElement outer = elements.getTypeElement(binary.substring(0, split));
            if (outer != null) {
                TypeElement found = findOwner(outer, binary, elements, entry, budget);
                if (found != null) return found;
            }
        }
        return null;
    }
    private static TypeElement findOwner(TypeElement candidate, String wanted, Elements elements,
            ReferenceDescriptor entry, int[] budget) {
        if (++budget[0] > 4096) throw invalid(entry, "Nested reference owner exceeds symbol bound");
        String binary = elements.getBinaryName(candidate).toString();
        if (wanted.equals(binary)) return candidate;
        if (!wanted.startsWith(binary + "$")) return null;
        for (Element member : candidate.getEnclosedElements()) {
            if (++budget[0] > 4096) throw invalid(entry, "Nested reference owner exceeds symbol bound");
            if (member instanceof TypeElement nested) {
                TypeElement found = findOwner(nested, wanted, elements, entry, budget);
                if (found != null) return found;
            }
        }
        return null;
    }
    private static String javaType(TypeMirror value, Elements elements, ReferenceDescriptor entry, int[] budget) {
        if (++budget[0] > 256) throw invalid(entry, "Reference value type exceeds structural bound");
        if (value instanceof ArrayType array) return javaType(array.getComponentType(), elements, entry, budget) + "[]";
        if (value.getKind().isPrimitive()) return value.getKind().name().toLowerCase(Locale.ROOT);
        if (value.getKind() != TypeKind.DECLARED || !(value instanceof DeclaredType declared) || !(declared.asElement() instanceof TypeElement type))
            throw invalid(entry, "Reference value type must be concrete (no wildcard, type variable or unresolved symbol)");
        publicType(type, elements, entry);
        if (declared.getTypeArguments().size() != type.getTypeParameters().size()) throw invalid(entry, "Raw generic value types are not supported");
        String name;
        if (declared.getEnclosingType().getKind() == TypeKind.DECLARED && !type.getModifiers().contains(Modifier.STATIC))
            name = javaType(declared.getEnclosingType(), elements, entry, budget) + "." + type.getSimpleName();
        else name = type.getQualifiedName().toString();
        if (!declared.getTypeArguments().isEmpty()) name += "<" + declared.getTypeArguments().stream()
                .map(argument -> javaType(argument, elements, entry, budget)).collect(java.util.stream.Collectors.joining(", ")) + ">";
        if (name.length() > 8192) throw invalid(entry, "Reference value type spelling exceeds bound");
        return name;
    }
    private static void publicType(TypeElement type, Elements elements, ReferenceDescriptor entry) {
        for (Element current = type; current instanceof TypeElement; current = current.getEnclosingElement())
            if (!current.getModifiers().contains(Modifier.PUBLIC)) throw invalid(entry, "Reference type is not publicly accessible: " + type.getQualifiedName());
        var module = elements.getModuleOf(type);
        if (module != null && !module.isUnnamed()) {
            var packageName = elements.getPackageOf(type).getQualifiedName();
            boolean exported = module.getDirectives().stream().filter(value -> value instanceof ModuleElement.ExportsDirective)
                    .map(value -> (ModuleElement.ExportsDirective) value)
                    .anyMatch(value -> value.getPackage().getQualifiedName().contentEquals(packageName)
                            && (value.getTargetModules() == null || value.getTargetModules().isEmpty()));
            if (!exported) throw invalid(entry, "Reference type package is not exported to unnamed consumers: " + type.getQualifiedName());
        }
    }
    private static IllegalArgumentException invalid(ReferenceDescriptor entry, String message) {
        return new IllegalArgumentException(entry.owner() + "#" + entry.member() + " [" + entry.id() + "]: " + message);
    }
    private static String source(String companion, List<Member> members) {
        int dot = companion.lastIndexOf('.'); String name = companion.substring(dot + 1);
        StringBuilder out = new StringBuilder("// Generated from verified JX producer metadata. Do not edit.\n");
        if (dot >= 0) out.append("package ").append(companion, 0, dot).append(";\n\n");
        out.append("/** Typed factories for native React references; registration grants no authority. */\npublic final class ")
                .append(name).append(" {\n    private ").append(name).append("() {}\n");
        members = members.stream().sorted(Comparator.comparing(value -> value.descriptor().member())).toList();
        for (int i = 0; i < members.size(); i++) {
            var member = members.get(i); var entry = member.descriptor();
            if (entry.kind().typedClient()) {
                clientSource(out, member, i); continue;
            }
            String input = member.types().getFirst(), output = member.types().getLast();
            String contract = entry.kind() == ReferenceDescriptor.Kind.FORM ? "jx.ServerFormAction.Contract<" + input + ">"
                    : "jx.ServerFunction.Contract<" + input + ", " + output + ">";
            String local = "__jxContract";
            while (member.owner().equals(local) || member.owner().startsWith(local + ".")) local += "_";
            out.append("    private static ").append(contract).append(" checked").append(i).append("() {\n        ")
                    .append(contract).append(' ').append(local).append(" = java.util.Objects.requireNonNull(").append(member.owner()).append('.').append(entry.member())
                    .append(", \"Reference contract is null\");\n        if (!").append(quote(entry.id())).append(".equals(").append(local).append(".id()) || !")
                    .append(quote(entry.inputSchema())).append(".equals(").append(local).append(entry.kind() == ReferenceDescriptor.Kind.FORM ? ".state().schema())" : ".input().schema())")
                    .append(" || !").append(quote(entry.outputSchema())).append(".equals(").append(local).append(entry.kind() == ReferenceDescriptor.Kind.FORM ? ".state().schema()))" : ".output().schema()))")
                    .append(" throw new java.lang.IllegalStateException(\"Runtime contract differs from generated reference: ").append(entry.id()).append("\");\n        return ").append(local).append(";\n    }\n");
            String handle = entry.kind() == ReferenceDescriptor.Kind.FORM ? "jx.ServerFormAction<" + input + ">" : "jx.ServerFunction<" + input + ", " + output + ">";
            out.append("    /** Bind the original native Flight reference; the handle belongs to this Java generation. */\n    public static ")
                    .append(handle).append(" bind").append(entry.member()).append("(org.teavm.jso.JSObject nativeReference) {\n        return jx.react.ReactServerFunctions.")
                    .append(entry.kind() == ReferenceDescriptor.Kind.FORM ? "bindForm" : "bind").append("(checked").append(i).append("(), nativeReference);\n    }\n");
            String context = "__JxContext";
            while (input.contains(context) || output.contains(context)) context += "_";
            out.append("    /** Export with per-invocation verified context. The handler must authorize resources; previous form state remains untrusted. */\n    public static <")
                    .append(context).append("> org.teavm.jso.JSObject export").append(entry.member()).append("(java.util.function.Supplier<").append(context).append("> verifiedContext, ");
            if (entry.kind() == ReferenceDescriptor.Kind.FORM) out.append("jx.react.ReactServerFunctions.FormHandler<").append(context).append(", ").append(input).append("> handler");
            else out.append("java.util.function.BiFunction<").append(context).append(", ").append(input).append(", jx.Promise<").append(output).append(">> handler");
            out.append(") {\n        return jx.react.ReactServerFunctions.").append(entry.kind() == ReferenceDescriptor.Kind.FORM ? "exportForm" : "export")
                    .append("(checked").append(i).append("(), verifiedContext, handler);\n    }\n");
        }
        return out.append("}\n").toString();
    }
    private static void clientSource(StringBuilder out, Member member, int index) {
        var entry = member.descriptor(); String type = member.types().getFirst();
        boolean nativeProps = entry.kind() == ReferenceDescriptor.Kind.CLIENT_NATIVE;
        String contract = nativeProps ? "jx.NativeClientPropsContract<" + type + ", " + member.types().getLast() + ">"
                : "jx.ClientPropsContract<" + type + ">";
        String local = "__jxContract";
        while (member.owner().equals(local) || member.owner().startsWith(local + ".")) local += "_";
        out.append("    private static ").append(contract).append(" checked").append(index).append("() {\n        ")
                .append(contract).append(' ').append(local).append(" = java.util.Objects.requireNonNull(").append(member.owner()).append('.').append(entry.member())
                .append(", \"Client props contract is null\");\n        if (!").append(quote(entry.id())).append(".equals(").append(local).append(".id()) || !")
                .append(quote(entry.inputSchema())).append(".equals(").append(local).append(nativeProps ? ".schema()))" : ".props().schema()))")
                .append(" throw new java.lang.IllegalStateException(\"Runtime client contract differs from generated reference: ").append(entry.id()).append("\");\n        return ").append(local).append(";\n    }\n");
        out.append("    /** Bind the native Flight client reference using the shared portable props codec. */\n    public static jx.ComponentType<")
                .append(type).append("> bind").append(entry.member()).append("(org.teavm.jso.JSObject nativeReference) {\n        return jx.react.ReactClientReferences.bind(checked")
                .append(index).append("(), nativeReference);\n    }\n");
        String authored = "__JxAuthoredProps";
        while (type.contains(authored)) authored += "_";
        out.append("    /** Export a Java component through the shared codec, with a pure typed props adapter. */\n    public static <")
                .append(authored).append("> jx.react.ReactClientReferences.Export export").append(entry.member())
                .append("(jx.ComponentType<").append(authored).append("> component, java.util.function.Function<").append(type).append(", ").append(authored).append("> adapt) {\n        return jx.react.ReactClientReferences.export(checked")
                .append(index).append("(), component, adapt);\n    }\n");
    }
    private static String quote(String value) {
        StringBuilder result = new StringBuilder("\"");
        for (char c : value.toCharArray()) switch (c) {
            case '"' -> result.append("\\\""); case '\\' -> result.append("\\\\");
            case '\n' -> result.append("\\n"); case '\r' -> result.append("\\r"); case '\t' -> result.append("\\t");
            case '\b' -> result.append("\\b"); case '\f' -> result.append("\\f");
            default -> { if (c < 32 || c == 127) result.append(String.format(Locale.ROOT, "\\%03o", (int)c)); else result.append(c); }
        }
        return result.append('"').toString();
    }
}
