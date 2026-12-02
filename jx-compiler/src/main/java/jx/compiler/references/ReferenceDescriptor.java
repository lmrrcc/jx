package jx.compiler.references;

import java.util.Objects;
import java.util.Set;
import javax.lang.model.SourceVersion;

/** Checked, version-one build metadata; no class or handler is loaded by this value.
 * The field signature and producer class digest must also be checked against the
 * packaged class before an imported descriptor is admitted. */
public record ReferenceDescriptor(Kind kind, String module, String exportName, String id,
        String inputSchema, String outputSchema, String owner, String member, String signature, String classHash) {
    public enum Kind {
        FUNCTION, FORM, CLIENT, CLIENT_PROPS, CLIENT_NATIVE;
        public boolean client() { return this == CLIENT || typedClient(); }
        public boolean typedClient() { return this == CLIENT_PROPS || this == CLIENT_NATIVE; }
    }
    private static final Set<String> RESERVED = Set.of("default", "class", "function", "var", "let", "const",
            "export", "import", "return", "throw", "new", "delete", "typeof", "void", "instanceof", "in", "of",
            "await", "yield", "super", "this", "if", "else", "for", "while", "do", "switch", "case", "break",
            "continue", "try", "catch", "finally", "with", "debugger", "extends", "enum", "implements",
            "interface", "package", "private", "protected", "public", "static", "null", "true", "false",
            "__proto__", "prototype", "constructor");
    public ReferenceDescriptor {
        Objects.requireNonNull(kind, "kind"); logical(module, "module"); logical(id, "id");
        if (!Objects.requireNonNull(exportName, "exportName").matches("[A-Za-z_$][A-Za-z0-9_$]{0,127}") || RESERVED.contains(exportName))
            throw new IllegalArgumentException("Invalid reference export: " + exportName);
        schema(inputSchema); Objects.requireNonNull(outputSchema, "outputSchema");
        if (kind.client()) {
            if (!outputSchema.isEmpty() || kind == Kind.CLIENT && !"JX".equals(member)) throw new IllegalArgumentException("Invalid client descriptor shape");
        } else {
            schema(outputSchema);
            if (kind == Kind.FORM && !inputSchema.equals(outputSchema)) throw new IllegalArgumentException("Form state schemas differ");
        }
        if (!SourceVersion.isName(Objects.requireNonNull(owner, "owner"), SourceVersion.RELEASE_25) || owner.length() > 512)
            throw new IllegalArgumentException("Invalid Java owner");
        if (!SourceVersion.isIdentifier(Objects.requireNonNull(member, "member")) || SourceVersion.isKeyword(member) || member.length() > 128)
            throw new IllegalArgumentException("Invalid Java member");
        if (Objects.requireNonNull(signature, "signature").isEmpty() || signature.length() > 4096)
            throw new IllegalArgumentException("Invalid field signature");
        for (String value : new String[] {inputSchema, outputSchema, owner, member, signature})
            if (!java.nio.charset.StandardCharsets.UTF_8.newEncoder().canEncode(value)) throw new IllegalArgumentException("Reference metadata must be valid Unicode");
        if (!Objects.requireNonNull(classHash, "classHash").matches("[0-9a-f]{64}")) throw new IllegalArgumentException("Invalid class digest");
    }
    public String classPath() { return owner.replace('.', '/') + ".class"; }
    public static String logical(String value, String name) {
        if (!Objects.requireNonNull(value, name).matches("[a-z][a-z0-9.-]{0,127}"))
            throw new IllegalArgumentException("Invalid reference " + name);
        return value;
    }
    private static void schema(String value) {
        if (Objects.requireNonNull(value, "schema").isBlank() || value.length() > 128)
            throw new IllegalArgumentException("Invalid reference schema");
    }
}
