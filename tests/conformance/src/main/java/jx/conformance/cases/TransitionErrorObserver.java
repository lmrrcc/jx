package jx.conformance.cases;

import jx.conformance.Bench;
import jx.react.ReactError;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSExceptions;
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;

/** Fixture-owned observer of the browser's actual unhandled-rejection delivery. */
public final class TransitionErrorObserver {
    private TransitionErrorObserver() {}
    public static boolean aborted(Throwable error) { return error instanceof ReactError foreign && abort(foreign.nativeValue()); }
    @JSBody(params = "error", script = "return error instanceof DOMException && error.name === 'AbortError';")
    private static native boolean abort(JSObject error);
    @JSFunctor interface Observe extends JSObject { boolean error(JSObject error); }
    public static Runnable install(Throwable marker) {
        JSObject listener = listen(error -> {
            if (JSExceptions.getJavaException(error) != marker) return false;
            Bench.log("original-error:" + marker.getMessage()); return true;
        });
        return () -> remove(listener);
    }
    @JSBody(params = "observe", script = "var listener = event => { if (observe(event.reason)) event.preventDefault(); }; addEventListener('unhandledrejection', listener); return listener;")
    private static native JSObject listen(Observe observe);
    @JSBody(params = "listener", script = "removeEventListener('unhandledrejection', listener);")
    private static native void remove(JSObject listener);
}
