package jx.fixture.authored;

import org.teavm.jso.JSBody;

/** Test-only observations of real browser startup and constructors. */
public final class Probe {
    private Probe() {}
    @JSBody(script = "return globalThis.authoredDifferentInitial ? 41 : 0;")
    public static native int initial();
    @JSBody(script = "globalThis.authoredConstructors = (globalThis.authoredConstructors || 0) + 1;")
    public static native void constructed();
    @JSBody(script = "globalThis.authoredInitializers = (globalThis.authoredInitializers || 0) + 1;")
    public static native void initialized();
    @JSBody(script = "globalThis.authoredMains = (globalThis.authoredMains || 0) + 1;")
    public static native void started();
}
