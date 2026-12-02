package jx.fixture;

import jx.react.ClassCheckpointPreflight;
import org.teavm.jso.JSClass;
import org.teavm.jso.JSExport;
import org.teavm.jso.JSObject;

/** Explicit candidate export; descriptor initialization is independent of application startup. */
@JSClass(name = "JxClassCheckpoints")
public final class CheckpointCandidateRegistry {
    private CheckpointCandidateRegistry() {}
    @JSExport
    public static void validate(JSObject checkpoint) {
        ClassCheckpointPreflight.validate(CheckpointCandidateTypes.REGISTRY, checkpoint);
    }
}
