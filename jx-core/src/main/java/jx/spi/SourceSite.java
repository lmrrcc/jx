package jx.spi;

import java.util.Objects;

/** Identity of a compiler-generated element construction site. This immutable value
 * contains no executable code, source contents, native object or mounted-state owner.
 * Its owner is a binary Java class name and its field is the generated static field
 * marked with {@link GeneratedSourceSite}. Renderers may use optional build metadata
 * to attribute native creation; an ordinary JVM requires no renderer or metadata.
 */
public record SourceSite(String owner, String field) {
    public SourceSite {
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(field, "field");
        if (owner.isEmpty() || owner.length() > 512 || field.isEmpty() || field.length() > 128)
            throw new IllegalArgumentException("Source-site owner/field exceeds its nonempty bound");
        for (String part : owner.split("\\.", -1)) identifier(part);
        identifier(field);
    }

    /** Stable identity within one compiled application; never a security credential. */
    public String identity() { return owner + "#" + field; }

    private static void identifier(String value) {
        if (value.isEmpty() || !Character.isJavaIdentifierStart(value.codePointAt(0)))
            throw new IllegalArgumentException("Invalid source-site Java identifier: " + value);
        for (int i = Character.charCount(value.codePointAt(0)); i < value.length();) {
            int point = value.codePointAt(i);
            if (!Character.isJavaIdentifierPart(point))
                throw new IllegalArgumentException("Invalid source-site Java identifier: " + value);
            i += Character.charCount(point);
        }
    }
}
