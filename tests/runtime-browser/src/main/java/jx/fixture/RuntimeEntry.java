package jx.fixture;

import org.teavm.jso.JSExportClasses;

/** Neutral entry: exported preflight wrappers may initialize this class, never the application. */
@JSExportClasses(CheckpointCandidateRegistry.class)
public final class RuntimeEntry {
    private RuntimeEntry() {}
    public static void main(String[] arguments) { RuntimeApplication.main(arguments); }
}
