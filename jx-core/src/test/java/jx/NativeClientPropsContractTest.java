package jx;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiFunction;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

class NativeClientPropsContractTest {
    private record Props(String label, View child, ServerFunction<String,String> function,
                         ServerFormAction<String> form) {}

    private static final WireCodec<String> TEXT = codec("text-v1", Function.identity(), Function.identity());
    private static final NativeClientPropsContract.Child<Props> CHILD =
            new NativeClientPropsContract.Child<>("child", Props::child);
    private static final NativeClientPropsContract.FunctionSlot<Props,String,String> FUNCTION =
            new NativeClientPropsContract.FunctionSlot<>("function",
                    new ServerFunction.Contract<>("notes.load", TEXT, TEXT), Props::function);
    private static final NativeClientPropsContract.FormSlot<Props,String> FORM =
            new NativeClientPropsContract.FormSlot<>("form",
                    new ServerFormAction.Contract<>("notes.save", TEXT), Props::form);

    private static <T> WireCodec<T> codec(String schema, Function<T,String> encode, Function<String,T> decode) {
        return new WireCodec<>() {
            @Override public String schema() { return schema; }
            @Override public String encode(T value) { return encode.apply(value); }
            @Override public T decode(String payload) { return decode.apply(payload); }
        };
    }

    private static NativeClientPropsContract<Props,String> contract(WireCodec<String> data,
            Function<Props,String> projection,
            BiFunction<String,NativeClientPropsContract.Reader<Props>,Props> construct) {
        return new NativeClientPropsContract<>("notes.props", "native-v1", data, projection,
                List.of(CHILD, FUNCTION, FORM), construct);
    }

    private static NativeClientPropsContract.Reader<Props> reader(Props source, List<String> calls) {
        return new NativeClientPropsContract.Reader<>() {
            @Override public View get(NativeClientPropsContract.Child<Props> field) {
                calls.add(field.name()); return field.value().apply(source);
            }
            @Override public <I,O> ServerFunction<I,O> get(NativeClientPropsContract.FunctionSlot<Props,I,O> field) {
                calls.add(field.name()); return field.value().apply(source);
            }
            @Override public <S> ServerFormAction<S> get(NativeClientPropsContract.FormSlot<Props,S> field) {
                calls.add(field.name()); return field.value().apply(source);
            }
        };
    }

    @Test void dataAndNativeSlotsHaveSeparateOwnershipAndDecodingDoesNotInvokeServerHandles() {
        var serverCalls = new AtomicInteger();
        var function = new ServerFunction<>(FUNCTION.contract(), input -> {
            serverCalls.incrementAndGet(); throw new AssertionError("No server call while decoding props");
        });
        var form = new ServerFormAction<>(FORM.contract(), (previous, fields) -> {
            serverCalls.incrementAndGet(); throw new AssertionError("No action while decoding props");
        });
        Props original = new Props("before", new View.Text("child"), function, form);
        var calls = new ArrayList<String>();
        var contract = contract(TEXT, Props::label,
                (label, input) -> new Props(label, input.get(CHILD), input.get(FUNCTION), input.get(FORM)));
        Props first = contract.decode("after", reader(original, calls));
        Props second = contract.decode("after", reader(original, calls));
        assertEquals("after", first.label());
        assertNotSame(first, second, "Decoded props belong to the consumer, without a contract cache");
        assertSame(original.child(), first.child());
        assertSame(function, first.function());
        assertSame(form, first.form());
        assertEquals(List.of("child", "function", "form", "child", "function", "form"), calls);
        assertEquals(0, serverCalls.get());

        var forbidden = new NativeClientPropsContract.Child<Props>("unused", value -> {
            throw new AssertionError("Data encoding must not inspect a native field");
        });
        var dataOnly = new NativeClientPropsContract<>("notes.props", "native-v1", TEXT,
                Props::label, List.of(forbidden), (label, input) -> original);
        assertEquals("before", dataOnly.encodeData(original));
    }

    @Test void copiedLayoutAndIdentityMembershipRejectEqualLookingForeignFieldsBeforeDelegation() {
        var slots = new ArrayList<NativeClientPropsContract.Slot<Props>>(List.of(CHILD, FUNCTION, FORM));
        var contract = new NativeClientPropsContract<>("notes.props", "native-v1", TEXT,
                Props::label, slots, (label, input) -> null);
        slots.clear();
        assertEquals(List.of(CHILD, FUNCTION, FORM), contract.slots());
        assertEquals(List.of(NativeClientPropsContract.Kind.CHILD, NativeClientPropsContract.Kind.FUNCTION,
                NativeClientPropsContract.Kind.FORM), contract.layout().stream().map(NativeClientPropsContract.Metadata::kind).toList());
        assertThrows(UnsupportedOperationException.class, () -> contract.slots().clear());
        assertThrows(UnsupportedOperationException.class, () -> contract.layout().clear());
        for (int i = 0; i < contract.slots().size(); i++) assertEquals(i, contract.index(contract.slots().get(i)));
        var foreignChild = new NativeClientPropsContract.Child<>(CHILD.name(), CHILD.value());
        var foreignFunction = new NativeClientPropsContract.FunctionSlot<>(FUNCTION.name(), FUNCTION.contract(), FUNCTION.value());
        var foreignForm = new NativeClientPropsContract.FormSlot<>(FORM.name(), FORM.contract(), FORM.value());
        assertEquals(CHILD, foreignChild);
        assertEquals(FUNCTION, foreignFunction);
        assertEquals(FORM, foreignForm);
        assertThrows(IllegalArgumentException.class, () -> contract.index(foreignChild));
        var calls = new ArrayList<String>();
        var source = reader(null, calls);
        assertThrows(IllegalArgumentException.class, () -> contract(TEXT, Props::label,
                (data, input) -> { input.get(foreignChild); return null; }).decode("x", source));
        assertThrows(IllegalArgumentException.class, () -> contract(TEXT, Props::label,
                (data, input) -> { input.get(foreignFunction); return null; }).decode("x", source));
        assertThrows(IllegalArgumentException.class, () -> contract(TEXT, Props::label,
                (data, input) -> { input.get(foreignForm); return null; }).decode("x", source));
        assertTrue(calls.isEmpty(), "No foreign field may reach the transport reader");
    }

    @Test void payloadBoundsPrecedeDecodeButFollowExactlyOneEncodeAndCountUtf16Units() {
        var encoded = new AtomicInteger();
        var decoded = new AtomicInteger();
        var data = codec("text-v1", (String value) -> { encoded.incrementAndGet(); return value; },
                value -> { decoded.incrementAndGet(); return value; });
        var contract = contract(data, Props::label, (label, input) -> new Props(label, null, null, null));
        var source = reader(null, new ArrayList<>());
        assertThrows(NullPointerException.class, () -> contract.decode(null, source));
        assertThrows(IllegalArgumentException.class, () -> contract.decode("x".repeat(65_537), source));
        assertEquals(0, decoded.get());
        String limit = "😀".repeat(32_768);
        assertEquals(65_536, limit.length());
        assertSame(limit, contract.decode(limit, source).label());
        assertSame(limit, contract.encodeData(new Props(limit, null, null, null)));
        assertThrows(IllegalArgumentException.class, () -> contract.encodeData(new Props(limit + "x", null, null, null)));
        assertThrows(NullPointerException.class, () -> contract.encodeData(new Props(null, null, null, null)));
        assertEquals(3, encoded.get());
        assertEquals(1, decoded.get());
    }

    @Test void nullValuesBelongToTheExplicitCodecAndConstructorContract() {
        var contract = contract(codec("nullable-v1", value -> value == null ? "null" : value,
                value -> value.equals("null") ? null : value),
                props -> props == null ? null : props.label(),
                (label, input) -> label == null ? null : new Props(label, input.get(CHILD), null, null));
        assertEquals("null", contract.encodeData(null));
        assertNull(contract.decode("null", reader(null, new ArrayList<>())));
        Props decoded = contract.decode("present", reader(new Props("unused", null, null, null), new ArrayList<>()));
        assertEquals("present", decoded.label());
        assertNull(decoded.child());
    }

    @Test void changedDataOrActionSchemasAreRejectedBeforeValueCallbacks() {
        final class MutableCodec implements WireCodec<String> {
            String version = "v1";
            @Override public String schema() { return version; }
            @Override public String encode(String value) { throw new AssertionError("Rejected before encoding"); }
            @Override public String decode(String value) { throw new AssertionError("Rejected before decoding"); }
        }
        var data = new MutableCodec();
        var contract = contract(data, value -> { throw new AssertionError("Rejected before projection"); },
                (value, input) -> { throw new AssertionError("Rejected before construction"); });
        data.version = "v2";
        assertThrows(IllegalStateException.class, () -> contract.encodeData(null));
        assertThrows(IllegalStateException.class, () -> contract.decode("x", reader(null, new ArrayList<>())));
        for (boolean formSlot : List.of(false, true)) {
            var actionCodec = new MutableCodec();
            NativeClientPropsContract.Slot<Props> slot = formSlot
                    ? new NativeClientPropsContract.FormSlot<>("action", new ServerFormAction.Contract<>("notes.save", actionCodec), Props::form)
                    : new NativeClientPropsContract.FunctionSlot<>("action", new ServerFunction.Contract<>("notes.load", actionCodec, TEXT), Props::function);
            var actionContract = new NativeClientPropsContract<>("notes.props", "native-v1", TEXT,
                    (Props value) -> { throw new AssertionError("Rejected before projection"); }, List.of(slot),
                    (value, input) -> { throw new AssertionError("Rejected before construction"); });
            actionCodec.version = "v2";
            assertThrows(IllegalStateException.class, () -> actionContract.encodeData(null));
            assertThrows(IllegalStateException.class, () -> actionContract.decode("x", reader(null, new ArrayList<>())));
        }
    }

    @Test void originalFailuresPropagateAtEveryUserSuppliedBoundary() {
        var failure = new IllegalStateException("Rejected props");
        var fatal = new AssertionError("Codec invariant");
        var source = reader(null, new ArrayList<>());
        assertSame(failure, assertThrows(IllegalStateException.class,
                () -> contract(TEXT, value -> { throw failure; }, (value, input) -> null).encodeData(null)));
        assertSame(failure, assertThrows(IllegalStateException.class,
                () -> contract(codec("v1", value -> { throw failure; }, Function.identity()), Props::label,
                        (value, input) -> null).encodeData(new Props("x", null, null, null))));
        assertSame(fatal, assertThrows(AssertionError.class,
                () -> contract(codec("v1", Function.identity(), value -> { throw fatal; }), Props::label,
                        (value, input) -> null).decode("x", source)));
        assertSame(failure, assertThrows(IllegalStateException.class,
                () -> contract(TEXT, Props::label, (value, input) -> { throw failure; }).decode("x", source)));
        var throwingChild = new NativeClientPropsContract.Child<Props>("bad", value -> { throw failure; });
        var childContract = new NativeClientPropsContract<>("notes.props", "native-v1", TEXT, Props::label,
                List.of(throwingChild), (value, input) -> new Props(value, input.get(throwingChild), null, null));
        assertSame(failure, assertThrows(IllegalStateException.class, () -> childContract.decode("x", source)));
    }

    @Test void metadataAndConstructionAreBoundedAndRejectAmbiguousLayouts() {
        for (String id : List.of("a", "notes.props-v2", "a".repeat(128)))
            assertEquals(id, new NativeClientPropsContract<>(id, "v1", TEXT, Props::label,
                    List.of(CHILD), (data, input) -> null).id());
        for (String id : List.of("", "A", "1a", "a_b", "a/b", "a".repeat(129)))
            assertThrows(IllegalArgumentException.class, () -> new NativeClientPropsContract<>(id, "v1", TEXT,
                    Props::label, List.of(CHILD), (data, input) -> null));
        for (String schema : List.of("", " \t", "s".repeat(129)))
            assertThrows(IllegalArgumentException.class, () -> new NativeClientPropsContract<>("notes.props", schema,
                    TEXT, Props::label, List.of(CHILD), (data, input) -> null));
        for (String name : List.of("", "1slot", "slot-name", "constructor", "prototype", "s".repeat(65)))
            assertThrows(IllegalArgumentException.class, () -> new NativeClientPropsContract.Child<Props>(name, Props::child));
        assertEquals(64, new NativeClientPropsContract.Child<Props>("s".repeat(64), Props::child).name().length());
        assertThrows(IllegalArgumentException.class, () -> new NativeClientPropsContract<>("notes.props", "v1", TEXT,
                Props::label, List.of(), (data, input) -> null));
        assertThrows(IllegalArgumentException.class, () -> new NativeClientPropsContract<>("notes.props", "v1", TEXT,
                Props::label, List.of(CHILD, new NativeClientPropsContract.Child<>(CHILD.name(), CHILD.value())), (data, input) -> null));
        var slots = new ArrayList<NativeClientPropsContract.Slot<Props>>();
        for (int i = 0; i < 32; i++) slots.add(new NativeClientPropsContract.Child<>("slot" + i, Props::child));
        assertEquals(32, new NativeClientPropsContract<>("notes.props", "v1", TEXT, Props::label,
                slots, (data, input) -> null).slots().size());
        slots.add(new NativeClientPropsContract.Child<>("extra", Props::child));
        assertThrows(IllegalArgumentException.class, () -> new NativeClientPropsContract<>("notes.props", "v1", TEXT,
                Props::label, slots, (data, input) -> null));
        assertThrows(IllegalArgumentException.class, () -> new NativeClientPropsContract.Metadata("child",
                NativeClientPropsContract.Kind.CHILD, "notes.load", "", ""));
        assertThrows(IllegalArgumentException.class, () -> new NativeClientPropsContract.Metadata("form",
                NativeClientPropsContract.Kind.FORM, "notes.save", "v1", "v2"));
        assertThrows(IllegalArgumentException.class, () -> new NativeClientPropsContract.Metadata("function",
                NativeClientPropsContract.Kind.FUNCTION, "invalid/id", "v1", "v1"));
        assertThrows(NullPointerException.class, () -> new NativeClientPropsContract.Child<Props>("child", null));
        assertThrows(NullPointerException.class, () -> new NativeClientPropsContract<>("notes.props", "v1", TEXT,
                Props::label, List.of(CHILD), null));
    }
}
