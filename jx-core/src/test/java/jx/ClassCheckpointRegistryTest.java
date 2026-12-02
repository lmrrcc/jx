package jx;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Candidate validation only: browser loader ordering and teardown have separate evidence. */
class ClassCheckpointRegistryTest {
    private record Props() {}
    private record Model(String note) {}
    private record Sparse(Presence<String> note) {}
    private static final ClassSchema<Props> PROPS = new ClassSchema<>(List.of(), values -> new Props());
    private static final ClassSchema.Field<Model,String> NOTE = ClassSchema.field("note", ClassSchema.STRING, Model::note);
    private static final ClassSchema<Model> MODEL = new ClassSchema<>(List.of(NOTE), values -> new Model(values.get(NOTE)));
    private static final ClassSchema.Field<Sparse,String> OPTIONAL = ClassSchema.optionalField("note", ClassSchema.STRING.nullable(), Sparse::note);
    private static final ClassSchema<Sparse> SPARSE = new ClassSchema<>(List.of(OPTIONAL), values -> new Sparse(values.find(OPTIONAL)));
    private static final class Peer<S> extends ClassComponent<Props,S,Void> {
        Peer(Props props, S state) { super(props, state); }
        @Override public View render() { throw new AssertionError("Preflight must not render"); }
    }
    private static <S> ClassComponentType<Props,S,Peer<S>> type(ClassSchema<S> state) {
        return ClassComponentType.normal("RegistryPeer", PROPS, state, props -> {
            throw new AssertionError("Preflight must not construct a component");
        }, Set.of());
    }
    private static <S> StateCodec<S> codec(String schema, Function<String,S> decode) {
        return new StateCodec<>() {
            @Override public String schema() { return schema; }
            @Override public String encode(S state) { throw new AssertionError("Preflight must not encode"); }
            @Override public S decode(String payload) { return decode.apply(payload); }
        };
    }

    @Test void copiedRegistrySelectsTheExactSignatureAndSchemaWithoutCreatingPeers() {
        var decoded = new ArrayList<String>();
        var first = type(MODEL).withStateCheckpoint("counter", codec("v1", payload -> {
            decoded.add("first:" + payload); return new Model(payload);
        }));
        var second = type(MODEL).withStateCheckpoint("counter", codec("v2", payload -> {
            decoded.add("second:" + payload); return new Model(payload);
        }));
        var input = new ArrayList<ClassComponentType<?,?,?>>(List.of(first, second));
        var registry = new ClassCheckpointRegistry(input);
        assertEquals(List.of(), decoded);
        input.clear();
        registry.validate("counter", "v2", "next");
        registry.validate("counter", "v1", "previous");
        assertEquals(List.of("second:next", "first:previous"), decoded);
        assertThrows(IllegalArgumentException.class, () -> registry.validate("other", "v1", "ignored"));
        assertThrows(IllegalArgumentException.class, () -> registry.validate("counter", "v3", "ignored"));
        assertEquals(2, decoded.size());
    }

    @Test void declarationBoundsAndDuplicateIdentitiesFailBeforeAnyDecode() {
        AtomicInteger decoded = new AtomicInteger();
        var base = type(MODEL);
        var declared = base.withStateCheckpoint("counter", codec("v1", payload -> {
            decoded.incrementAndGet(); return new Model(payload);
        }));
        assertThrows(NullPointerException.class, () -> new ClassCheckpointRegistry(null));
        assertThrows(NullPointerException.class, () -> new ClassCheckpointRegistry(Collections.singletonList(null)));
        assertThrows(IllegalArgumentException.class, () -> new ClassCheckpointRegistry(List.of(base)));
        assertThrows(IllegalArgumentException.class, () -> new ClassCheckpointRegistry(List.of(declared, declared)));
        var sameIdentity = base.withStateCheckpoint("counter", codec("v1", Model::new));
        assertThrows(IllegalArgumentException.class, () -> new ClassCheckpointRegistry(List.of(declared, sameIdentity)));
        assertThrows(IllegalArgumentException.class, () -> new ClassCheckpointRegistry(Collections.nCopies(4097, declared)));
        var maximum = new ArrayList<ClassComponentType<?,?,?>>();
        for (int index = 0; index < 4096; index++)
            maximum.add(base.withStateCheckpoint("counter-" + index, codec("v1", Model::new)));
        new ClassCheckpointRegistry(maximum).validate("counter-4095", "v1", "last");
        assertThrows(IllegalArgumentException.class, () -> new ClassCheckpointRegistry(List.of()).validate("counter", "v1", ""));
        assertEquals(0, decoded.get());
    }

    @Test void metadataAndUtf16PayloadBoundsPrecedeDecoderInvocation() {
        AtomicInteger decoded = new AtomicInteger();
        String signature = "s".repeat(256), schema = "v".repeat(256);
        var declared = type(MODEL).withStateCheckpoint(signature, codec(schema, payload -> {
            decoded.incrementAndGet(); return new Model("valid");
        }));
        var registry = new ClassCheckpointRegistry(List.of(declared));
        for (String invalid : List.of("", " \t", "x".repeat(257))) {
            assertThrows(IllegalArgumentException.class, () -> registry.validate(invalid, schema, ""));
            assertThrows(IllegalArgumentException.class, () -> registry.validate(signature, invalid, ""));
        }
        assertThrows(NullPointerException.class, () -> registry.validate(null, schema, ""));
        assertThrows(NullPointerException.class, () -> registry.validate(signature, null, ""));
        assertThrows(NullPointerException.class, () -> registry.validate(signature, schema, null));
        String maximum = "\uD83D\uDE80".repeat(524288);
        assertEquals(1048576, maximum.length());
        assertThrows(IllegalArgumentException.class, () -> registry.validate(signature, schema, maximum + "x"));
        assertEquals(0, decoded.get());
        registry.validate(signature, schema, maximum);
        registry.validate(signature, schema, "");
        assertEquals(2, decoded.get());
    }

    @Test void decodedStateMustSatisfyTheActualDescriptorSchema() {
        var declared = type(MODEL).withStateCheckpoint("counter", codec("v1", payload ->
                payload.equals("aggregate-null") ? null : new Model(payload.equals("field-null") ? null : payload)));
        var registry = new ClassCheckpointRegistry(List.of(declared));
        assertThrows(NullPointerException.class, () -> registry.validate("counter", "v1", "aggregate-null"));
        assertThrows(IllegalArgumentException.class, () -> registry.validate("counter", "v1", "field-null"));
        registry.validate("counter", "v1", "later valid state");
        var nullable = new ClassCheckpointRegistry(List.of(declared.withNullableState()));
        nullable.validate("counter", "v1", "aggregate-null");
        assertThrows(IllegalArgumentException.class, () -> nullable.validate("counter", "v1", "field-null"));
    }

    @Test void nullableSparseStatesKeepAllPresenceAlternativesWithoutFactoryOrEncoder() {
        var decoded = new ArrayList<Sparse>();
        StateCodec<Sparse> codec = codec("presence-v1", payload -> {
            Sparse result = switch (payload) {
                case "null" -> null;
                case "absent" -> new Sparse(Presence.absent());
                case "undefined" -> new Sparse(Presence.undefined());
                case "present-null" -> new Sparse(Presence.present(null));
                case "invalid" -> new Sparse(null);
                default -> new Sparse(Presence.present(payload));
            };
            decoded.add(result); return result;
        });
        var declared = type(SPARSE).withNullableState().withStateCheckpoint("sparse", codec);
        var registry = new ClassCheckpointRegistry(List.of(declared));
        for (String payload : List.of("null", "absent", "undefined", "present-null", "value"))
            registry.validate("sparse", "presence-v1", payload);
        assertNull(decoded.get(0));
        assertEquals(new Sparse(Presence.absent()), decoded.get(1));
        assertEquals(new Sparse(Presence.undefined()), decoded.get(2));
        assertEquals(new Sparse(Presence.present(null)), decoded.get(3));
        assertEquals(new Sparse(Presence.present("value")), decoded.get(4));
        assertThrows(NullPointerException.class, () -> registry.validate("sparse", "presence-v1", "invalid"));
        registry.validate("sparse", "presence-v1", "value");
        assertNotSame(decoded.get(4), decoded.getLast());
    }

    @Test void decoderFailuresPropagateUnchangedAndDoNotPoisonLaterValidation() {
        RuntimeException failure = new IllegalStateException("original decode failure");
        Error fatal = new AssertionError("original decoder error");
        var declared = type(MODEL).withStateCheckpoint("counter", codec("v1", payload -> {
            if (payload.equals("failure")) throw failure;
            if (payload.equals("error")) throw fatal;
            return new Model(payload);
        }));
        var registry = new ClassCheckpointRegistry(List.of(declared));
        assertSame(failure, assertThrows(IllegalStateException.class, () -> registry.validate("counter", "v1", "failure")));
        assertSame(fatal, assertThrows(AssertionError.class, () -> registry.validate("counter", "v1", "error")));
        registry.validate("counter", "v1", "recovered");
    }
}
