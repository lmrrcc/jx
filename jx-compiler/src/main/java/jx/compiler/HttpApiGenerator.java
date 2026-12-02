package jx.compiler;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import javax.lang.model.element.*;

/** Generates the exercised HTTP v1 profile from binary Java symbols, without
 * initializing application code. Paths and required record fields have one
 * authority; browser and Spring outputs carry the same deterministic fingerprint.
 * Generated requests are bounded, cancellable and never automatically retried. */
public final class HttpApiGenerator {
    /** Browser output uses JX tasks/JSON; Spring output uses Servlet MVC and Jackson 3. */
    public enum Target { BROWSER, SPRING }
    private record Field(String name, String type) {}
    private record Shape(String name, List<Field> fields) {
        String schema() { return name + fields.stream().map(f -> "\n" + f.name() + ":" + f.type()).reduce("", String::concat); }
    }
    private record Operation(String name, String path, Shape request, Shape response) {}
    private record Api(String name, List<Operation> operations, String schema) {}

    /** Select at most 16 independent public interfaces, with at most 32 operations
     * each and 64 total record types. Invalid/unsupported declarations fail before
     * any output is written. The returned sources are immutable and deterministic. */
    public List<RecordCodecGenerator.Source> generate(List<String> names, List<Path> classPath, Target target) throws IOException {
        names = List.copyOf(names); Objects.requireNonNull(target);
        if (names.size() > 16 || new HashSet<>(names).size() != names.size())
            throw new IllegalArgumentException("Select at most 16 distinct HTTP API interfaces");
        if (names.isEmpty()) return List.of();
        try (var symbols = new ContractSymbols(classPath)) {
            var paths = new HashSet<String>();
            var codecs = new TreeMap<String, RecordCodecGenerator.Source>();
            var apis = new ArrayList<Api>();
            for (String name : names.stream().sorted().toList()) {
                TypeElement type = symbols.type(name);
                if (type.getKind() != ElementKind.INTERFACE || !type.getModifiers().contains(Modifier.PUBLIC)
                        || type.getNestingKind() != NestingKind.TOP_LEVEL || !type.getTypeParameters().isEmpty()
                        || !type.getInterfaces().isEmpty() || !name.contains("."))
                    throw invalid(type, "requires a public top-level interface in a named package, without generics or inheritance");
                annotation(type, "jx.http.HttpApi");
                var operations = new ArrayList<Operation>();
                var methods = new HashSet<String>();
                for (Element member : type.getEnclosedElements()) {
                    if (!(member instanceof ExecutableElement method) || member.getKind() != ElementKind.METHOD
                            || !method.getModifiers().equals(Set.of(Modifier.PUBLIC, Modifier.ABSTRACT))
                            || !method.getTypeParameters().isEmpty() || !method.getThrownTypes().isEmpty()
                            || method.isVarArgs() || method.getParameters().size() != 1
                            || !methods.add(method.getSimpleName().toString()))
                        throw invalid(member, "requires distinct abstract operations with one record parameter and no throws, defaults or overloads");
                    var post = annotation(method, "jx.http.Post");
                    String path = post.getElementValues().entrySet().stream()
                            .filter(e -> e.getKey().getSimpleName().contentEquals("value"))
                            .map(e -> e.getValue().getValue()).filter(String.class::isInstance).map(String.class::cast)
                            .findFirst().orElseThrow(() -> invalid(method, "missing POST path"));
                    if (path.length() > 256 || !path.matches("/[A-Za-z0-9_-]+(?:/[A-Za-z0-9_-]+)*") || !paths.add(path))
                        throw invalid(method, "requires a unique literal absolute POST path without query, escapes or traversal");
                    var parameter = method.getParameters().getFirst();
                    if (!parameter.getAnnotationMirrors().isEmpty() || !parameter.asType().getAnnotationMirrors().isEmpty()
                            || !method.getReturnType().getAnnotationMirrors().isEmpty())
                        throw invalid(method, "parameter and type-use annotations have no declared wire mapping");
                    Shape request = shape(symbols.type(parameter.asType().toString()), codecs);
                    Shape response = shape(symbols.type(method.getReturnType().toString()), codecs);
                    operations.add(new Operation(method.getSimpleName().toString(), path, request, response));
                }
                if (operations.isEmpty() || operations.size() > 32 || codecs.size() > 64)
                    throw invalid(type, "requires 1–32 operations and at most 64 record types across selected APIs");
                operations.sort(Comparator.comparing(Operation::name));
                var schema = new StringBuilder("jx-http-v1\n" + name);
                for (var operation : operations) schema.append("\nPOST ").append(operation.path()).append('\n')
                        .append(operation.name()).append('\n').append(operation.request().schema()).append('\n').append(operation.response().schema());
                apis.add(new Api(name, List.copyOf(operations), hash(schema.toString())));
            }
            symbols.check();
            var output = new TreeMap<Path, RecordCodecGenerator.Source>();
            if (target == Target.BROWSER) for (var source : codecs.values()) add(output, source);
            for (var api : apis) {
                String qualified = api.name() + (target == Target.BROWSER ? "Client" : "Spring");
                String content = target == Target.BROWSER ? browser(api) : spring(api);
                add(output, new RecordCodecGenerator.Source(Path.of(qualified.replace('.', '/') + ".java"), qualified, content));
            }
            return List.copyOf(output.values());
        }
    }

    private static void add(Map<Path, RecordCodecGenerator.Source> output, RecordCodecGenerator.Source source) {
        if (output.putIfAbsent(source.relativePath(), source) != null)
            throw new IllegalArgumentException("HTTP generated type collision: " + source.qualifiedName());
    }
    private static Shape shape(TypeElement type, Map<String, RecordCodecGenerator.Source> codecs) {
        // Exactly the same record validation as standalone record-codecs, including annotation rejection.
        var codec = new RecordCodecGenerator().generate(type);
        codecs.putIfAbsent(type.getQualifiedName().toString(), codec);
        return new Shape(type.getQualifiedName().toString(), type.getRecordComponents().stream()
                .map(field -> new Field(field.getSimpleName().toString(), field.asType().toString())).toList());
    }
    private static AnnotationMirror annotation(Element element, String required) {
        AnnotationMirror found = null;
        for (var annotation : element.getAnnotationMirrors()) {
            String name = annotation.getAnnotationType().toString();
            if (name.equals(required)) found = annotation;
            else if (!Set.of("java.lang.Deprecated", "java.lang.SuppressWarnings").contains(name))
                throw invalid(element, "annotation " + name + " has no declared HTTP mapping");
        }
        if (found == null) throw invalid(element, "missing @" + required);
        return found;
    }
    private static StringBuilder header(Api api, String suffix) {
        return new StringBuilder("// Generated by JX http-apis v1; edit the contract interface instead.\npackage ")
                .append(api.name(), 0, api.name().lastIndexOf('.')).append(";\n\n")
                .append(suffix.equals("Spring") ? "@org.springframework.web.bind.annotation.RestController\n" : "")
                .append("public final class ").append(simple(api.name())).append(suffix).append(" {\n")
                .append("    public static final String SCHEMA = \"").append(api.schema()).append("\";\n");
    }
    private static String browser(Api api) {
        var out = header(api, "Client").append("    private ").append(simple(api.name())).append("Client() {}\n");
        for (var op : api.operations()) out.append("    /** Cold same-origin POST; caller owns cancellation. No automatic retry. */\n")
                .append("    public static jx.Task<").append(op.response().name()).append(", jx.browser.Http.Failure<")
                .append(op.response().name()).append(">> ").append(op.name()).append('(').append(op.request().name()).append(" request) {\n")
                .append("        return jx.browser.Http.task(jx.browser.Http.Request.post(\"").append(op.path()).append("\", ")
                .append(op.request().name()).append("Json.encode(request)).withHeader(\"X-JX-Schema\", SCHEMA), json -> {\n")
                .append("            if (!SCHEMA.equals(json.get(\"schema\").stringValue())) throw new IllegalArgumentException(\"HTTP schema mismatch; reload the application\");\n")
                .append("            return ").append(op.response().name()).append("Json.decode(json.get(\"value\"));\n        });\n    }\n");
        return out.append("}\n").toString();
    }
    private static String spring(Api api) {
        var out = header(api, "Spring")
                .append("    private final ").append(api.name()).append(" delegate;\n")
                .append("    private static final tools.jackson.databind.json.JsonMapper JSON = tools.jackson.databind.json.JsonMapper.builder()\n")
                .append("        .enable(tools.jackson.databind.DeserializationFeature.FAIL_ON_TRAILING_TOKENS)\n")
                .append("        .enable(tools.jackson.databind.DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY).build();\n")
                .append("    public ").append(simple(api.name())).append("Spring(").append(api.name())
                .append(" delegate) { this.delegate = java.util.Objects.requireNonNull(delegate); }\n");
        for (var op : api.operations()) {
            out.append("    @org.springframework.web.bind.annotation.PostMapping(value = \"").append(op.path())
                    .append("\", consumes = \"application/json\", produces = \"application/json\")\n")
                    .append("    public tools.jackson.databind.JsonNode ").append(op.name())
                    .append("(jakarta.servlet.http.HttpServletRequest http) throws java.io.IOException {\n")
                    .append("        if (!SCHEMA.equals(http.getHeader(\"X-JX-Schema\"))) throw failure(org.springframework.http.HttpStatus.CONFLICT, \"HTTP schema mismatch; reload the application\");\n")
                    .append("        byte[] bytes = http.getInputStream().readNBytes(1_048_577);\n")
                    .append("        if (bytes.length > 1_048_576) throw failure(org.springframework.http.HttpStatus.CONTENT_TOO_LARGE, \"HTTP body exceeds one MiB\");\n")
                    .append("        ").append(op.request().name()).append(" request;\n        try {\n")
                    .append("            var json = JSON.readTree(bytes);\n")
                    .append("            if (json == null || !json.isObject() || json.size() != ").append(op.request().fields().size())
                    .append(") throw new IllegalArgumentException(\"Invalid object fields\");\n");
            for (var field : op.request().fields()) {
                String read = "json.get(\"" + field.name() + "\")";
                out.append("            if (").append(read).append(" == null || ").append(switch (field.type()) {
                    case "java.lang.String" -> "!" + read + ".isString()";
                    case "boolean" -> "!" + read + ".isBoolean()";
                    default -> "!" + read + ".isNumber() || !" + read + ".canConvertToExactIntegral() || !" + read + ".canConvertToInt()";
                }).append(") throw new IllegalArgumentException(\"Invalid field ").append(field.name()).append("\");\n");
            }
            out.append("            request = new ").append(op.request().name()).append('(');
            for (int i = 0; i < op.request().fields().size(); i++) {
                var field = op.request().fields().get(i);
                if (i > 0) out.append(", ");
                out.append("json.get(\"").append(field.name()).append("\").").append(switch (field.type()) {
                    case "java.lang.String" -> "stringValue"; case "boolean" -> "booleanValue"; default -> "intValue";
                }).append("()");
            }
            out.append(");\n        } catch (IllegalArgumentException | tools.jackson.core.JacksonException invalid) {\n")
                    .append("            throw failure(org.springframework.http.HttpStatus.BAD_REQUEST, \"Invalid HTTP contract body\");\n        }\n")
                    .append("        var response = java.util.Objects.requireNonNull(delegate.").append(op.name()).append("(request), \"HTTP operation returned null\");\n")
                    .append("        long characters = 0;\n");
            for (var field : op.response().fields()) if (field.type().equals("java.lang.String"))
                out.append("        characters += java.util.Objects.requireNonNull(response.").append(field.name())
                        .append("(), \"Required response field\").length();\n");
            out.append("        if (characters > 1_048_576) throw failure(org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR, \"HTTP response exceeds one MiB\");\n")
                    .append("        var value = JSON.createObjectNode();\n");
            for (var field : op.response().fields()) out.append("        value.put(\"").append(field.name()).append("\", ")
                    .append(field.type().equals("java.lang.String") ? "java.util.Objects.requireNonNull(response." + field.name() + "(), \"Required response field\")" : "response." + field.name() + "()")
                    .append(");\n");
            out.append("        var envelope = JSON.createObjectNode().put(\"schema\", SCHEMA);\n        envelope.set(\"value\", value);\n")
                    .append("        if (JSON.writeValueAsBytes(envelope).length > 1_048_576) throw failure(org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR, \"HTTP response exceeds one MiB\");\n")
                    .append("        return envelope;\n    }\n");
        }
        return out.append("    private static org.springframework.web.server.ResponseStatusException failure(org.springframework.http.HttpStatus status, String message) {\n")
                .append("        return new org.springframework.web.server.ResponseStatusException(status, message);\n    }\n}\n").toString();
    }
    private static String simple(String qualified) { return qualified.substring(qualified.lastIndexOf('.') + 1); }
    private static String hash(String schema) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(schema.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
    private static IllegalArgumentException invalid(Element element, String message) {
        return new IllegalArgumentException("HTTP contract " + element.getEnclosingElement() + "." + element.getSimpleName() + ": " + message);
    }
}
