package jx.compiler.references;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;

/** Deterministic bounded producer index. Fields are unpadded base64url UTF-8 to
 * preserve permitted codec identifiers without delimiter ambiguity. Unknown
 * versions, duplicate IDs/exports and noncanonical encodings fail closed. */
public record ReferenceIndex(List<ReferenceDescriptor> entries) {
    public static final String RESOURCE = "META-INF/jx/references-v1.tsv";
    public static final int MAX_ENTRIES = 1024;
    public static final int MAX_BYTES = 1024 * 1024;
    private static final String HEADER = "jx-references-v1\n";
    public ReferenceIndex {
        if (entries.size() > MAX_ENTRIES) throw new IllegalArgumentException("Reference index exceeds 1024 entries");
        entries = entries.stream().sorted(Comparator.comparing(ReferenceDescriptor::id)).toList();
        var ids = new HashSet<String>(); var exports = new HashSet<String>();
        for (var entry : entries) {
            if (!ids.add(entry.id())) throw new IllegalArgumentException("Duplicate reference ID: " + entry.id());
            if (!exports.add(entry.module() + ":" + entry.exportName())) throw new IllegalArgumentException("Duplicate module export");
        }
    }
    public byte[] bytes() {
        StringBuilder text = new StringBuilder(HEADER);
        for (var entry : entries) {
            text.append(entry.kind().name());
            for (String field : List.of(entry.module(), entry.exportName(), entry.id(), entry.inputSchema(), entry.outputSchema(),
                    entry.owner(), entry.member(), entry.signature(), entry.classHash()))
                text.append('\t').append(Base64.getUrlEncoder().withoutPadding().encodeToString(field.getBytes(StandardCharsets.UTF_8)));
            text.append('\n');
        }
        byte[] bytes = text.toString().getBytes(StandardCharsets.UTF_8);
        if (bytes.length > MAX_BYTES) throw new IllegalArgumentException("Reference index exceeds one MiB");
        return bytes;
    }
    public static ReferenceIndex parse(byte[] bytes) {
        if (bytes.length > MAX_BYTES) throw new IllegalArgumentException("Reference index exceeds one MiB");
        String text = utf8(bytes);
        if (!text.startsWith(HEADER) || !text.endsWith("\n")) throw new IllegalArgumentException("Unsupported reference index version or framing");
        List<ReferenceDescriptor> entries = new ArrayList<>();
        for (String line : text.substring(HEADER.length()).split("\n")) {
            if (line.isEmpty() && text.equals(HEADER)) continue;
            String[] fields = line.split("\t", -1);
            if (fields.length != 10) throw new IllegalArgumentException("Malformed reference index row");
            for (int i = 1; i < fields.length; i++) fields[i] = decode(fields[i]);
            entries.add(new ReferenceDescriptor(ReferenceDescriptor.Kind.valueOf(fields[0]), fields[1], fields[2], fields[3],
                    fields[4], fields[5], fields[6], fields[7], fields[8], fields[9]));
            if (entries.size() > MAX_ENTRIES) throw new IllegalArgumentException("Too many reference entries");
        }
        var result = new ReferenceIndex(entries);
        if (!java.util.Arrays.equals(bytes, result.bytes())) throw new IllegalArgumentException("Noncanonical reference index");
        return result;
    }
    private static String decode(String value) {
        if (!value.matches("[A-Za-z0-9_-]*")) throw new IllegalArgumentException("Invalid reference field encoding");
        return utf8(Base64.getUrlDecoder().decode(value));
    }
    private static String utf8(byte[] bytes) {
        try { return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString(); }
        catch (CharacterCodingException error) { throw new IllegalArgumentException("Invalid reference UTF-8", error); }
    }
}
