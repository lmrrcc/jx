package jx;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

class ClientPropsContractTest {
    private record Props(String label) {}

    private static <T> WireCodec<T> codec(String schema, Function<T, String> encode,
                                         Function<String, T> decode) {
        return new WireCodec<>() {
            @Override public String schema() { return schema; }
            @Override public String encode(T value) { return encode.apply(value); }
            @Override public T decode(String payload) { return decode.apply(payload); }
        };
    }

    @Test void constructionValidatesPublicIdsAndSchemasWithoutInvokingTheValueCodec() {
        WireCodec<String> unused = codec("props-v1", value -> {
            throw new AssertionError("Construction must not encode props");
        }, value -> { throw new AssertionError("Construction must not decode props"); });
        for (String id : List.of("a", "counter.props-v2", "a".repeat(128))) {
            var contract = new ClientPropsContract<>(id, unused);
            assertEquals(id, contract.id());
            assertSame(unused, contract.props());
        }
        for (String id : List.of("", "Counter", "1counter", "counter_props", "counter/props",
                "counter props", "café", "a".repeat(129))) {
            assertThrows(IllegalArgumentException.class, () -> new ClientPropsContract<>(id, unused));
        }
        for (String schema : List.of("", " \t\n", "s".repeat(129))) {
            assertThrows(IllegalArgumentException.class,
                    () -> new ClientPropsContract<>("counter", codec(schema, Function.identity(), Function.identity())));
        }
        WireCodec<String> longest = codec("s".repeat(128), Function.identity(), Function.identity());
        assertSame(longest, new ClientPropsContract<>("counter", longest).props());
        assertThrows(NullPointerException.class, () -> new ClientPropsContract<>(null, unused));
        assertThrows(NullPointerException.class, () -> new ClientPropsContract<String>("counter", null));
        assertThrows(NullPointerException.class, () -> new ClientPropsContract<>("counter",
                codec(null, Function.identity(), Function.identity())));
    }

    @Test void encodeValidatesTheProducedPayloadAfterExactlyOneCodecInvocation() {
        List<String> seen = new ArrayList<>();
        var contract = new ClientPropsContract<>("counter", codec("props-v1", (String value) -> {
            seen.add(value);
            return value;
        }, Function.identity()));
        String maximum = "x".repeat(WireCodec.MAX_CHARACTERS);
        assertSame(maximum, contract.encode(maximum));
        assertEquals("", contract.encode(""), "The codec may explicitly represent props with an empty string");
        String excess = maximum + "x";
        assertThrows(IllegalArgumentException.class, () -> contract.encode(excess));
        assertThrows(NullPointerException.class, () -> contract.encode(null));
        assertEquals(4, seen.size());
        assertSame(maximum, seen.get(0));
        assertEquals("", seen.get(1));
        assertSame(excess, seen.get(2));
        assertNull(seen.get(3), "The value codec owns null semantics, but its encoded result cannot be null");
    }

    @Test void decodeRejectsUnboundedOrMissingTransportBeforeCallingTheCodec() {
        List<String> seen = new ArrayList<>();
        var contract = new ClientPropsContract<>("counter", codec("props-v1", Function.identity(), (String value) -> {
            seen.add(value);
            return value;
        }));
        assertThrows(NullPointerException.class, () -> contract.decode(null));
        assertThrows(IllegalArgumentException.class,
                () -> contract.decode("x".repeat(WireCodec.MAX_CHARACTERS + 1)));
        assertTrue(seen.isEmpty(), "Rejected transport data must not reach the props decoder");
        String maximum = "x".repeat(WireCodec.MAX_CHARACTERS);
        assertSame(maximum, contract.decode(maximum));
        assertEquals("", contract.decode(""));
        assertEquals(List.of(maximum, ""), seen);
    }

    @Test void boundsCountUtf16UnitsRatherThanCodePointsOrUtf8Bytes() {
        var contract = new ClientPropsContract<>("counter", codec("props-v1", Function.identity(), Function.identity()));
        String maximum = "😀".repeat(WireCodec.MAX_CHARACTERS / 2);
        assertEquals(WireCodec.MAX_CHARACTERS, maximum.length());
        assertSame(maximum, contract.encode(maximum));
        assertSame(maximum, contract.decode(maximum));
        assertThrows(IllegalArgumentException.class, () -> contract.encode(maximum + "x"));
        assertThrows(IllegalArgumentException.class, () -> contract.decode(maximum + "x"));
    }

    @Test void codecDefinesNullRepresentationAndFreshDecodedValues() {
        var contract = new ClientPropsContract<>("counter", codec("props-v1",
                (Props value) -> value == null ? "null" : "label:" + value.label(),
                value -> {
                    if (value.equals("null")) return null;
                    if (!value.startsWith("label:")) throw new IllegalArgumentException("Malformed props");
                    return new Props(value.substring(6));
                }));
        assertEquals("null", contract.encode(null));
        assertNull(contract.decode("null"));
        Props original = new Props("first");
        String payload = contract.encode(original);
        Props first = contract.decode(payload);
        Props second = contract.decode(payload);
        assertEquals(original, first);
        assertEquals(first, second);
        assertNotSame(original, first);
        assertNotSame(first, second, "The contract must not cache decoded values across consumers");
        assertThrows(IllegalArgumentException.class, () -> contract.decode("untrusted malformed value"));
    }

    @Test void codecFailuresPropagateWithOriginalIdentityAndNoSuccessfulFallback() {
        IllegalArgumentException encodeFailure = new IllegalArgumentException("Rejected source props");
        IllegalStateException decodeFailure = new IllegalStateException("Rejected wire props");
        var failures = new ClientPropsContract<>("counter", codec("props-v1", (String value) -> {
            throw encodeFailure;
        }, value -> { throw decodeFailure; }));
        assertSame(encodeFailure, assertThrows(IllegalArgumentException.class, () -> failures.encode("input")));
        assertSame(decodeFailure, assertThrows(IllegalStateException.class, () -> failures.decode("input")));
        AssertionError fatal = new AssertionError("Codec invariant");
        var errors = new ClientPropsContract<>("counter", codec("props-v1", (String value) -> {
            throw fatal;
        }, value -> { throw fatal; }));
        assertSame(fatal, assertThrows(AssertionError.class, () -> errors.encode("input")));
        assertSame(fatal, assertThrows(AssertionError.class, () -> errors.decode("input")));
    }
}
