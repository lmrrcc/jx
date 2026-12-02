package jx.fixture;

import jx.*;
import jx.react.React;
import org.teavm.jso.JSBody;

/** Startup has deliberate observable effects, which a candidate preflight must not trigger. */
final class CheckpointCandidateApplication {
    static { initialized(); }
    private CheckpointCandidateApplication() {}
    private static final ComponentType<Void> APP = new ComponentType<>("candidate.App", "candidate-app:1", ignored ->
        Views.component(CheckpointCandidateTypes.TYPE, new CheckpointCandidateTypes.Props(), "state", null));
    static void main() { started(); React.mountStrict("root", APP, null); }
    @JSBody(script = """
        globalThis.candidateApplicationInitializations = (globalThis.candidateApplicationInitializations || 0) + 1;
        document.body.dataset.candidateInitialized = String(globalThis.candidateApplicationInitializations);
        """) private static native void initialized();
    @JSBody(script = "globalThis.candidateMainCalls = (globalThis.candidateMainCalls || 0) + 1;")
    private static native void started();
}
