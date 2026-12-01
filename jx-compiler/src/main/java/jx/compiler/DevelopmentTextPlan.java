package jx.compiler;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import static jx.compiler.Syntax.*;

/** Exact non-text fingerprint and bounded text data for a development compilation.
 * Only nonempty DOM text in directly returned functional-component markup is eligible. Expressions,
 * attributes, component children, raw-text/form tags and all Java remain in the
 * fingerprint. Equal structures can share compiled code; values are still text,
 * never HTML. This analysis neither checks nor executes Java: callers must first
 * establish a successful compilation of that exact structure and its Java inputs. */
public record DevelopmentTextPlan(String structure, List<Entry> entries) {
    public static final int MAX_ENTRIES = 4096;
    public static final int MAX_CHARACTERS = 65_536;
    private static final Set<String> SPECIAL = Set.of("script", "style", "textarea", "title", "option", "select");
    /** Opaque source-slot identity and decoded, JSX-whitespace-normalized text. */
    public record Entry(String id, String value) {
        public Entry {
            Objects.requireNonNull(id); Objects.requireNonNull(value);
            if (!id.matches("[a-f0-9]{64}:[0-9]{1,6}") || value.length() > MAX_CHARACTERS)
                throw new IllegalArgumentException("Invalid development text entry");
        }
    }
    public DevelopmentTextPlan {
        if (!Objects.requireNonNull(structure).matches("[a-f0-9]{64}")) throw new IllegalArgumentException("Invalid structure");
        entries = List.copyOf(entries);
        if (entries.size() > MAX_ENTRIES || entries.stream().mapToLong(e -> e.value().length()).sum() > MAX_CHARACTERS
                || entries.stream().map(Entry::id).distinct().count() != entries.size())
            throw new IllegalArgumentException("Development text plan exceeds bounds or repeats an id");
    }

    /** Empty on malformed markup or excessive text data; those inputs require the ordinary compiler.
     * Paths must be identical to those supplied to {@link JxCompiler#compileDevelopment}. */
    public static Optional<DevelopmentTextPlan> analyze(List<SourceFile> sources) {
        var digest = digest();
        List<Entry> entries = new ArrayList<>();
        long characters = 0;
        for (var source : sources.stream().sorted(Comparator.comparing(s -> s.path().toString())).toList()) {
            var parsed = new MarkupParser(source).parse();
            if (!parsed.diagnostics().isEmpty()) return Optional.empty();
            var model = JavaModel.read(parsed, new ArrayList<>());
            var texts = texts(model);
            var slots = slots(parsed, texts);
            field(digest, source.path().toString());
            int cursor = 0;
            for (var text : texts) {
                Entry slot = slots.get(text.span().start());
                if (slot == null) return Optional.empty();
                field(digest, source.content().substring(cursor, text.span().start()));
                field(digest, slot.id());
                cursor = text.span().end();
                entries.add(slot); characters += slot.value().length();
                if (entries.size() > MAX_ENTRIES || characters > MAX_CHARACTERS) return Optional.empty();
            }
            field(digest, source.content().substring(cursor));
        }
        return Optional.of(new DevelopmentTextPlan(HexFormat.of().formatHex(digest.digest()), entries));
    }

    static Map<Integer, Entry> slots(JavaModel model) { return slots(model.parsed(), texts(model)); }
    private static Map<Integer, Entry> slots(ParsedSource parsed, List<Text> texts) {
        if (texts.size() > MAX_ENTRIES || texts.stream().mapToLong(t -> Lowerer.whitespace(t.value()).length()).sum() > MAX_CHARACTERS)
            return Map.of();
        String prefix = HexFormat.of().formatHex(digest().digest(parsed.source().path().toString().getBytes(StandardCharsets.UTF_8)));
        Map<Integer, Entry> result = new HashMap<>();
        for (int i = 0; i < texts.size(); i++) {
            Text text = texts.get(i);
            result.put(text.span().start(), new Entry(prefix + ":" + i, Lowerer.whitespace(text.value())));
        }
        return Map.copyOf(result);
    }
    private static List<Text> texts(JavaModel model) {
        List<Text> result = new ArrayList<>();
        for (Node node : model.parsed().nodes()) if (node instanceof Element element && model.directRenderReturns().contains(element.span()))
            collect(List.of(element), false, result);
        result.sort(Comparator.comparingInt(t -> t.span().start()));
        return result;
    }
    private static void collect(List<Node> nodes, boolean eligible, List<Text> result) {
        for (Node node : nodes) switch (node) {
            case Text text -> { if (eligible && !Lowerer.whitespace(text.value()).isEmpty()) result.add(text); }
            case Element element -> {
                String name = element.name();
                if (name.isEmpty()) collect(element.children(), false, result);
                else if (Character.isLowerCase(name.charAt(0)) && !name.contains(".") && !name.contains("-") && !SPECIAL.contains(name))
                    collect(element.children(), true, result);
            }
            case Interpolation ignored -> { }
            case JavaText ignored -> { }
        }
    }
    private static MessageDigest digest() {
        try { return MessageDigest.getInstance("SHA-256"); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
    private static void field(MessageDigest digest, String value) {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        digest.update(ByteBuffer.allocate(4).putInt(bytes.length).array()); digest.update(bytes);
    }
}
