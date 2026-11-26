package jx.fixture.rsc.server;

import java.util.Objects;
import jx.Promise;
import jx.react.CacheSignal;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;

/** One fixture-owned read operation, created by the host before React renders.
 * The host must close it on every exit, including a failure before first render.
 * This deliberately late-capable producer proves that cancellation and late-result
 * exclusion are separate obligations; it is not an automatic Promise canceller. */
public final class StreamRequest {
    private final Promise<String> value;
    private Promise.Resolver<String> recipient;
    private Runnable release;
    private Runnable removeListener;
    private CacheSignal signal;
    private boolean active = true, completed, cancelled;
    private int ignored, released, attached, detached, signalAborts;

    public StreamRequest(Promise<String> source, Runnable release) {
        this.release = Objects.requireNonNull(release);
        value = Promise.create(resolver -> recipient = resolver);
        Objects.requireNonNull(source).whenSettled(result -> finish(result, null, false),
                failure -> finish(null, failure, false));
    }

    public Promise<String> value() { return value; }

    /** Called once by a request-cached server computation, never a client effect. */
    public void attach(CacheSignal current) {
        Objects.requireNonNull(current, "Active React server cache is required");
        if (signal != null && signal.nativeSignal() != current.nativeSignal())
            throw new IllegalStateException("A stream operation belongs to one React request");
        if (signal != null) return;
        signal = current;
        if (!active) return;
        attached++;
        Runnable remove = current.onAbort(() -> { signalAborts++; close(); });
        // onAbort may run synchronously for a scope that already ended.
        if (active) removeListener = remove;
        else { remove.run(); detached++; }
    }

    /** Idempotent host cleanup, also used by React's own cache-lifetime signal. */
    public void close() {
        if (active) finish(null, new IllegalStateException("Stream request cancelled"), true);
    }

    private void finish(String result, Throwable failure, boolean cancel) {
        if (!active) { if (!cancel) ignored++; return; }
        active = false;
        cancelled = cancel;
        completed = !cancel;
        Promise.Resolver<String> target = recipient;
        recipient = null;
        Runnable remove = removeListener;
        removeListener = null;
        if (remove != null) { remove.run(); detached++; }
        Runnable owned = release;
        release = null;
        released++;
        try { owned.run(); }
        catch (RuntimeException | Error cleanupFailure) {
            if (failure == null) failure = cleanupFailure;
            else if (failure != cleanupFailure) failure.addSuppressed(cleanupFailure);
        }
        if (failure == null) target.resolve(result);
        else target.reject(failure);
    }

    public JSObject snapshot() {
        return snapshot(active, completed, cancelled, ignored, released, attached, detached, signalAborts);
    }
    @JSBody(params = {"active", "completed", "cancelled", "ignored", "released", "attached", "detached", "signalAborts"},
            script = "return {active, completed, cancelled, ignored, released, attached, detached, signalAborts};")
    private static native JSObject snapshot(boolean active, boolean completed, boolean cancelled,
            int ignored, int released, int attached, int detached, int signalAborts);
}
