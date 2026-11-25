package jx.react;

import java.util.Objects;
import java.util.function.BiFunction;
import java.util.function.Supplier;
import jx.FormData;
import jx.Promise;
import jx.ServerFormAction;
import jx.ServerFunction;
import jx.WireCodec;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSBodyImport;
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;

/** Schema-controlled conversion; applications never exchange opaque Java values. */
final class ServerFunctionBridge {
    private static final JSObject FORMS = weakMap();
    private ServerFunctionBridge() {}
    @JSFunctor interface FunctionCall extends JSObject { JSObject call(String input); }
    @JSFunctor interface FormCall extends JSObject { JSObject call(String previous, JSObject data); }
    @JSFunctor interface Settled extends JSObject { void settle(JSObject value); }

    static <I,O> ServerFunction<I,O> bind(ServerFunction.Contract<I,O> contract, JSObject reference) {
        requireFunction(reference);
        return new ServerFunction<>(contract, input -> result(invoke(reference, encode(contract.input(), input)))
                .map(value -> decode(contract.output(), text(value))));
    }
    static <S> ServerFormAction<S> bindForm(ServerFormAction.Contract<S> contract, JSObject reference) {
        requireFunction(reference);
        ServerFormAction<S> result = new ServerFormAction<>(contract, (previous, fields) ->
                result(invokeForm(reference, encode(contract.state(), previous), nativeForm(fields)))
                        .map(value -> decode(contract.state(), text(value))));
        remember(FORMS, result, reference);
        return result;
    }
    static JSObject reference(ServerFormAction<?> action) {
        JSObject function = lookup(FORMS, action);
        if (function == null) throw new IllegalArgumentException("Server form action is not bound to this React runtime");
        return function;
    }
    private static JSObject nativeForm(FormData fields) {
        if (fields instanceof Forms.BrowserFormData nativeData) return nativeData.data();
        throw new IllegalArgumentException("Server form action requires native browser submission data");
    }
    static <C,I,O> JSObject export(ServerFunction.Contract<I,O> contract, Supplier<C> context,
            BiFunction<C,I,Promise<O>> handler) {
        return register(contract.id(), input -> {
            C request = Objects.requireNonNull(context.get(), "Missing verified invocation context");
            I value = decode(contract.input(), input);
            Promise<O> result = Objects.requireNonNull(handler.apply(request, value), "Server handler returned null");
            return React.thenable(result.map(output -> Interop.text(encode(contract.output(), output))));
        });
    }
    static <C,S> JSObject exportForm(ServerFormAction.Contract<S> contract, Supplier<C> context,
            ReactServerFunctions.FormHandler<C,S> handler) {
        return registerForm(contract.id(), (previous, data) -> {
            C request = Objects.requireNonNull(context.get(), "Missing verified invocation context");
            S value = decode(contract.state(), previous);
            Promise<S> result = Objects.requireNonNull(handler.invoke(request, value, new Forms.BrowserFormData(data)), "Server handler returned null");
            return React.thenable(result.map(output -> Interop.text(encode(contract.state(), output))));
        });
    }
    static <T> String encode(WireCodec<T> codec, T value) { return bounded(codec.encode(value)); }
    static <T> T decode(WireCodec<T> codec, String payload) { return codec.decode(bounded(payload)); }
    private static String bounded(String payload) {
        if (Objects.requireNonNull(payload, "Wire payload").length() > WireCodec.MAX_CHARACTERS)
            throw new IllegalArgumentException("Server function wire payload exceeds " + WireCodec.MAX_CHARACTERS + " characters");
        return payload;
    }
    private static Promise<JSObject> result(JSObject nativePromise) {
        return Promise.create(resolver -> observe(nativePromise, resolver::resolve, error -> resolver.reject(ReactError.fromNative(error))));
    }
    @JSBody(script = "return new WeakMap();") private static native JSObject weakMap();
    @JSBody(params = {"map", "action", "reference"}, script = "map.set(action, reference);") private static native void remember(JSObject map, Object action, JSObject reference);
    @JSBody(params = {"map", "action"}, script = "return map.get(action) || null;") private static native JSObject lookup(JSObject map, Object action);
    @JSBody(params = "reference", script = "if (typeof reference !== 'function') throw new TypeError('Expected a native React Server Function reference');") private static native void requireFunction(JSObject reference);
    @JSBody(params = "value", script = "if (typeof value !== 'string') throw new TypeError('Expected an encoded server-function string'); return value;") static native String text(JSObject value);
    @JSBody(params = {"reference", "input"}, script = "return reference(input);") private static native JSObject invoke(JSObject reference, String input);
    @JSBody(params = {"reference", "previous", "data"}, script = "return reference(previous, data);") private static native JSObject invokeForm(JSObject reference, String previous, JSObject data);
    @JSBody(params = {"promise", "success", "failure"}, script = "Promise.resolve(promise).then(success, failure);") private static native void observe(JSObject promise, Settled success, Settled failure);
    @JSBody(params = {"id", "invoke"}, script = "return Flight.registerServerReference(function(input) { var arity = arguments.length; return Promise.resolve().then(function() { if (arity !== 1 || typeof input !== 'string') throw new TypeError('Invalid server-function arguments'); return invoke(input); }); }, id, null);",
            imports = @JSBodyImport(alias = "Flight", fromModule = "react-server-dom-webpack/server.node"))
    private static native JSObject register(String id, FunctionCall invoke);
    @JSBody(params = {"id", "invoke"}, script = "return Flight.registerServerReference(function(previous, data) { var arity = arguments.length; return Promise.resolve().then(function() { if (arity !== 2 || typeof previous !== 'string' || !(data instanceof FormData)) throw new TypeError('Invalid server-form arguments'); return invoke(previous, data); }); }, id, null);",
            imports = @JSBodyImport(alias = "Flight", fromModule = "react-server-dom-webpack/server.node"))
    private static native JSObject registerForm(String id, FormCall invoke);
}
