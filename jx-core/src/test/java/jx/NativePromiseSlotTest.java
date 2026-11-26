package jx;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NativePromiseSlotTest {
    private record Props(Promise<String> result) {}
    private static final WireCodec<String> TEXT = new WireCodec<>() {
        public String schema() { return "nullable-text.v1"; }
        public String encode(String value) { return value == null ? "N" : "S" + value; }
        public String decode(String value) {
            if (value.equals("N")) return null;
            if (!value.startsWith("S")) throw new IllegalArgumentException("Malformed text");
            return value.substring(1);
        }
    };
    @Test void nullableResultsRemainExplicitAndBoundsPrecedeCodecDecode() {
        var slot = new NativeClientPropsContract.PromiseSlot<>("result", TEXT, Props::result);
        assertEquals(NativeClientPropsContract.Kind.PROMISE, slot.metadata().kind());
        assertEquals("nullable-text.v1", slot.metadata().output());
        assertEquals("", slot.metadata().id());
        assertNull(slot.decodeValue(slot.encodeValue(null)));
        assertEquals("", slot.decodeValue(slot.encodeValue("")));
        assertThrows(IllegalArgumentException.class, () -> slot.decodeValue("BAD"));
        var decodes = new AtomicInteger();
        var bounded = new NativeClientPropsContract.PromiseSlot<>("result", new WireCodec<String>() {
            public String schema() { return "v1"; }
            public String encode(String value) { return value; }
            public String decode(String value) { decodes.incrementAndGet(); return value; }
        }, Props::result);
        assertThrows(IllegalArgumentException.class, () -> bounded.decodeValue("😀".repeat(32768) + "x"));
        assertThrows(NullPointerException.class, () -> bounded.decodeValue(null));
        assertEquals(0, decodes.get());
        assertEquals(65536, bounded.decodeValue("x".repeat(65536)).length());
        assertThrows(IllegalArgumentException.class, () -> bounded.encodeValue("x".repeat(65537)));
    }
    @Test void schemaDriftIsRejectedEvenWhenThePromiseSettlesAfterPropsConstruction() {
        class Mutable implements WireCodec<String> {
            String schema = "before";
            public String schema() { return schema; }
            public String encode(String value) { throw new AssertionError("Must reject first"); }
            public String decode(String value) { throw new AssertionError("Must reject first"); }
        }
        var codec = new Mutable();
        var slot = new NativeClientPropsContract.PromiseSlot<>("result", codec, Props::result);
        var contract = new NativeClientPropsContract<>("promise.test", "v1", TEXT,
                (Props props) -> "data", List.of(slot), (data, fields) -> new Props(fields.get(slot)));
        codec.schema = "after";
        assertThrows(IllegalStateException.class, contract::validate);
        assertThrows(IllegalStateException.class, () -> slot.encodeValue("value"));
        assertThrows(IllegalStateException.class, () -> slot.decodeValue("value"));
    }
    @Test void exactSlotMembershipAndOriginalCodecFailuresRemainVisible() {
        var slot = new NativeClientPropsContract.PromiseSlot<>("result", TEXT, Props::result);
        var foreign = new NativeClientPropsContract.PromiseSlot<>("result", TEXT, Props::result);
        var contract = new NativeClientPropsContract<>("promise.test", "v1", TEXT,
                (Props props) -> "data", List.of(slot), (data, fields) -> new Props(fields.get(foreign)));
        var calls = new AtomicInteger();
        var reader = new NativeClientPropsContract.Reader<Props>() {
            public View get(NativeClientPropsContract.Child<Props> field) { throw new AssertionError(); }
            public <I,O> ServerFunction<I,O> get(NativeClientPropsContract.FunctionSlot<Props,I,O> field) { throw new AssertionError(); }
            public <S> ServerFormAction<S> get(NativeClientPropsContract.FormSlot<Props,S> field) { throw new AssertionError(); }
            public <T> Promise<T> get(NativeClientPropsContract.PromiseSlot<Props,T> field) { calls.incrementAndGet(); return null; }
        };
        assertThrows(IllegalArgumentException.class, () -> contract.decode("Sdata", reader));
        assertEquals(0, calls.get());
        var failure = new IllegalStateException("original result codec failure");
        var broken = new NativeClientPropsContract.PromiseSlot<>("result", new WireCodec<String>() {
            public String schema() { return "v1"; }
            public String encode(String value) { throw failure; }
            public String decode(String value) { throw failure; }
        }, Props::result);
        assertSame(failure, assertThrows(IllegalStateException.class, () -> broken.encodeValue("x")));
        assertSame(failure, assertThrows(IllegalStateException.class, () -> broken.decodeValue("x")));
        assertThrows(IllegalArgumentException.class, () -> new NativeClientPropsContract.Metadata(
                "result", NativeClientPropsContract.Kind.PROMISE, "forbidden.id", "", "v1"));
    }
}
