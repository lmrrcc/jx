package jx.react;

import java.util.Objects;
import java.util.function.BiFunction;
import java.util.function.Supplier;
import jx.FormData;
import jx.Promise;
import jx.ServerFormAction;
import jx.ServerFunction;
import org.teavm.jso.JSObject;

/** Explicit typed bindings for the pinned official React Server Functions transport.
 * The framework host owns the manifest, authenticated request context, resource
 * authorization, CSRF checks, limits, cancellation and error redaction. Registration
 * does not create an HTTP endpoint and a public function ID grants no authority.
 *
 * <p>Browser bindings must receive the actual native reference from React's Flight
 * decoder/createServerReference. Server exports require a react-server host and a
 * build-owned module registry. Do not import server registration code into browser
 * applications or capture request credentials in a registered global function.
 * This first explicit codec protocol is not the final generated G0 ABI. */
public final class ReactServerFunctions {
    static { jx.Async.installRuntime(AsyncBridge.INSTANCE); }
    private ReactServerFunctions() {}
    @FunctionalInterface public interface FormHandler<C,S> {
        /** previous and fields are client-controlled. Context is provided by the trusted host;
         * authorize the addressed resource against server state before performing a mutation. */
        Promise<S> invoke(C context, S previous, FormData fields);
    }

    /** Binds a native React reference without serializing Java objects or copying React metadata.
     * Handles belong to this Java runtime; each call invokes once without automatic retries. */
    public static <I,O> ServerFunction<I,O> bind(ServerFunction.Contract<I,O> contract, JSObject reference) {
        Objects.requireNonNull(contract);
        return ServerFunctionBridge.bind(contract, Objects.requireNonNull(reference));
    }
    /** Binds a native server action for useActionState. The renderer receives that exact native
     * function, so its protocol metadata is retained. No permalink/SSR postback is offered by
     * this initial client-submission slice. */
    public static <S> ServerFormAction<S> bindForm(ServerFormAction.Contract<S> contract, JSObject reference) {
        Objects.requireNonNull(contract);
        return ServerFunctionBridge.bindForm(contract, Objects.requireNonNull(reference));
    }
    /** Registers a server-only native reference. verifiedContext is evaluated for every call,
     * before decoding/invoking the Java handler, and must throw or return non-null only after
     * host authentication/route/action checks. It must never return a captured former request.
     * The handler remains responsible for resource-level authorization and invariants.
     * The host must map the contract ID to this export in its fixed manifest. */
    public static <C,I,O> JSObject export(ServerFunction.Contract<I,O> contract, Supplier<C> verifiedContext,
            BiFunction<C,I,Promise<O>> handler) {
        Objects.requireNonNull(contract); Objects.requireNonNull(verifiedContext); Objects.requireNonNull(handler);
        return ServerFunctionBridge.export(contract, verifiedContext, handler);
    }
    /** Server form variant. Previous UI state is decoded for presentation only; it is never an
     * authenticated model. The host must validate native multipart fields and file policy before
     * invocation. Files are outside this first proof's text-only submission acceptance. */
    public static <C,S> JSObject exportForm(ServerFormAction.Contract<S> contract, Supplier<C> verifiedContext,
            FormHandler<C,S> handler) {
        Objects.requireNonNull(contract); Objects.requireNonNull(verifiedContext); Objects.requireNonNull(handler);
        return ServerFunctionBridge.exportForm(contract, verifiedContext, handler);
    }
}
