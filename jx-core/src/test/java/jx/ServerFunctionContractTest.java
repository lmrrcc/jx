package jx;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class ServerFunctionContractTest {
    private record Request(String value) {}
    private record Model(String value) {}

    /** The handle delegates transport; it must not encode, decode or reinterpret its arguments. */
    private static <T> WireCodec<T> codec(String schema) {
        return new WireCodec<>() {
            @Override public String schema() { return schema; }
            @Override public String encode(T value) { throw new AssertionError("Unexpected encoding in handle"); }
            @Override public T decode(String payload) { throw new AssertionError("Unexpected decoding in handle"); }
        };
    }

    private static final WireCodec<Request> REQUEST = codec("request-v1");
    private static final WireCodec<Model> MODEL = codec("model-v1");
    private static final FormData FIELDS = new FormData() {
        @Override public String get(String name) { return "name".equals(name) ? "value" : null; }
        @Override public List<String> getAll(String name) {
            String value = get(name);
            return value == null ? List.of() : List.of(value);
        }
        @Override public boolean has(String name) { return get(name) != null; }
    };

    @Test void descriptorsValidatePublicIdentifiersAndCodecSchemas() {
        for (String id : List.of("a", "account.save-v2", "a".repeat(128))) {
            assertEquals(id, new ServerFunction.Contract<>(id, REQUEST, MODEL).id());
            assertEquals(id, new ServerFormAction.Contract<>(id, MODEL).id());
        }
        for (String id : List.of("", "Save", "1save", "save_name", "save/name", "a".repeat(129))) {
            assertThrows(IllegalArgumentException.class, () -> new ServerFunction.Contract<>(id, REQUEST, MODEL));
            assertThrows(IllegalArgumentException.class, () -> new ServerFormAction.Contract<>(id, MODEL));
        }
        for (String schema : List.of("", " \t", "x".repeat(129))) {
            WireCodec<Model> invalid = codec(schema);
            assertThrows(IllegalArgumentException.class, () -> new ServerFunction.Contract<>("save", invalid, MODEL));
            assertThrows(IllegalArgumentException.class, () -> new ServerFunction.Contract<>("save", REQUEST, invalid));
            assertThrows(IllegalArgumentException.class, () -> new ServerFormAction.Contract<>("save", invalid));
        }
        WireCodec<Model> boundary = codec("x".repeat(128));
        assertSame(boundary, new ServerFormAction.Contract<>("save", boundary).state());
    }

    @Test void constructionRejectsMissingContractsCodecsSchemasAndTransports() {
        var function = new ServerFunction.Contract<>("save", REQUEST, MODEL);
        var form = new ServerFormAction.Contract<>("save", MODEL);
        assertThrows(NullPointerException.class, () -> new ServerFunction.Contract<>(null, REQUEST, MODEL));
        assertThrows(NullPointerException.class, () -> new ServerFormAction.Contract<>(null, MODEL));
        assertThrows(NullPointerException.class, () -> new ServerFunction.Contract<>("save", null, MODEL));
        assertThrows(NullPointerException.class, () -> new ServerFunction.Contract<>("save", REQUEST, null));
        assertThrows(NullPointerException.class, () -> new ServerFormAction.Contract<>("save", null));
        assertThrows(NullPointerException.class, () -> new ServerFunction.Contract<>("save", codec(null), MODEL));
        assertThrows(NullPointerException.class, () -> new ServerFormAction.Contract<>("save", codec(null)));
        assertThrows(NullPointerException.class, () -> new ServerFunction<Request, Model>(null, input -> Promise.resolved(null)));
        assertThrows(NullPointerException.class, () -> new ServerFunction<>(function, null));
        assertThrows(NullPointerException.class, () -> new ServerFormAction<Model>(null, (previous, fields) -> Promise.resolved(null)));
        assertThrows(NullPointerException.class, () -> new ServerFormAction<>(form, null));
    }

    @Test void functionDelegatesOnceAndRetainsInputOutputAndPromiseIdentity() {
        var contract = new ServerFunction.Contract<>("save", REQUEST, MODEL);
        Request request = new Request("untrusted input");
        Model result = new Model("server result");
        List<Promise.Resolver<Model>> resolvers = new ArrayList<>();
        Promise<Model> pending = Promise.create(resolvers::add);
        List<Request> inputs = new ArrayList<>();
        var function = new ServerFunction<>(contract, input -> { inputs.add(input); return pending; });
        assertSame(contract, function.contract());
        assertSame(REQUEST, function.contract().input());
        assertSame(MODEL, function.contract().output());
        assertSame(pending, function.call(request));
        assertTrue(pending.pending());
        assertEquals(1, inputs.size());
        assertSame(request, inputs.getFirst());
        resolvers.getFirst().resolve(result);
        assertSame(result, Async.await(pending));
        assertEquals(1, inputs.size(), "Settlement must not invoke the transport again");
        assertNull(Async.await(new ServerFunction<>(contract, input -> {
            assertNull(input, "Null semantics belong to the codec and transport");
            return Promise.resolved(null);
        }).call(null)));
    }

    @Test void formDelegatesClientStateAndFieldsWithoutCreatingAnotherQueue() {
        var contract = new ServerFormAction.Contract<>("save", MODEL);
        Model previous = new Model("client claim, not authoritative state");
        List<Model> seen = new ArrayList<>();
        Promise<Model> first = Promise.create(resolver -> {});
        Promise<Model> second = Promise.resolved(null);
        var action = new ServerFormAction<>(contract, (state, fields) -> {
            seen.add(state);
            assertSame(FIELDS, fields);
            return seen.size() == 1 ? first : second;
        });
        assertSame(contract, action.contract());
        assertSame(MODEL, action.contract().state());
        assertSame(first, action.call(previous, FIELDS));
        assertTrue(first.pending());
        assertSame(second, action.call(null, FIELDS), "The handle adds no queue behind React's action queue");
        assertEquals(2, seen.size());
        assertSame(previous, seen.getFirst());
        assertNull(seen.getLast(), "A codec may represent null previous state");
        assertNull(Async.await(second));
    }

    @Test void synchronousTransportFailuresBecomeRejectionsWithOriginalThrowableIdentity() {
        var function = new ServerFunction.Contract<>("save", REQUEST, MODEL);
        var form = new ServerFormAction.Contract<>("save", MODEL);
        IllegalStateException failure = new IllegalStateException("transport failed");
        AssertionError error = new AssertionError("transport error");
        Promise<Model> functionFailure = assertDoesNotThrow(() -> new ServerFunction<>(function, input -> { throw failure; }).call(null));
        Promise<Model> formFailure = assertDoesNotThrow(() -> new ServerFormAction<>(form, (state, fields) -> { throw failure; }).call(null, FIELDS));
        Promise<Model> functionError = assertDoesNotThrow(() -> new ServerFunction<>(function, input -> { throw error; }).call(null));
        Promise<Model> formError = assertDoesNotThrow(() -> new ServerFormAction<>(form, (state, fields) -> { throw error; }).call(null, FIELDS));
        assertSame(failure, assertThrows(IllegalStateException.class, () -> Async.await(functionFailure)));
        assertSame(failure, assertThrows(IllegalStateException.class, () -> Async.await(formFailure)));
        assertSame(error, assertThrows(AssertionError.class, () -> Async.await(functionError)));
        assertSame(error, assertThrows(AssertionError.class, () -> Async.await(formError)));
    }

    @Test void nullPromiseAndMissingFieldsRejectWithoutFakeSuccessOrDispatch() {
        var function = new ServerFunction.Contract<>("save", REQUEST, MODEL);
        var form = new ServerFormAction.Contract<>("save", MODEL);
        Promise<Model> functionFailure = assertDoesNotThrow(() -> new ServerFunction<>(function, input -> null).call(null));
        Promise<Model> formFailure = assertDoesNotThrow(() -> new ServerFormAction<>(form, (state, fields) -> null).call(null, FIELDS));
        assertThrows(NullPointerException.class, () -> Async.await(functionFailure));
        assertThrows(NullPointerException.class, () -> Async.await(formFailure));
        AtomicInteger calls = new AtomicInteger();
        var action = new ServerFormAction<>(form, (state, fields) -> {
            calls.incrementAndGet();
            return Promise.resolved(state);
        });
        Promise<Model> fieldsFailure = assertDoesNotThrow(() -> action.call(new Model("previous"), null));
        assertThrows(NullPointerException.class, () -> Async.await(fieldsFailure));
        assertEquals(0, calls.get(), "Invalid fields must not invoke the transport");
    }
}
