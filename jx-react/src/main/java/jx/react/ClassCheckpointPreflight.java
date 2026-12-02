package jx.react;

import java.util.Objects;
import jx.ClassCheckpointRegistry;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;

/** Checked browser boundary for an application's exported candidate class registry.
 * Call from a {@code JxClassCheckpoints.validate} export before application main. The TeaVM
 * entry class and registry initialization must be pure; this boundary does not sandbox user
 * code or run an application entrypoint. No renderer, hot runtime or DOM is initialized here. */
public final class ClassCheckpointPreflight {
    private ClassCheckpointPreflight() {}

    /** Validates the class portion of a portable checkpoint. This checks bounded JSON-shaped
     * input, unique owner paths, and every candidate descriptor's decoder/schema. Failure is
     * synchronous and leaves publication/disposal to the caller; decoded values are discarded. */
    public static void validate(ClassCheckpointRegistry registry, JSObject checkpoint) {
        Objects.requireNonNull(registry, "registry");
        JSObject entries = entries(checkpoint);
        int count = length(entries);
        for (int index = 0; index < count; index++) {
            JSObject entry = item(entries, index);
            registry.validate(signature(entry), schema(entry), payload(entry));
        }
    }

    @JSBody(params = "checkpoint", script = """
        if (!checkpoint || checkpoint.version !== 1 || !Array.isArray(checkpoint.components)
            || !Array.isArray(checkpoint.stores) || checkpoint.components.length > 4096
            || checkpoint.stores.length > 128) throw new Error('Invalid candidate checkpoint');
        var classes = checkpoint.classes === undefined ? [] : checkpoint.classes;
        if (!Array.isArray(classes) || classes.length + checkpoint.components.length > 4096)
            throw new Error('Invalid candidate class checkpoint count');
        if (new TextEncoder().encode(JSON.stringify(checkpoint)).length > 8388608)
            throw new Error('Candidate checkpoint exceeds eight MiB');
        var paths = new Set();
        classes.forEach(function(value) {
            if (!value || typeof value.path !== 'string' || !value.path || value.path.length > 8192
                || typeof value.signature !== 'string' || !value.signature || value.signature.length > 256
                || typeof value.schema !== 'string' || !value.schema || value.schema.length > 256
                || typeof value.payload !== 'string' || value.payload.length > 1048576 || paths.has(value.path))
                throw new Error('Invalid candidate class checkpoint');
            paths.add(value.path);
        });
        return classes;
        """) private static native JSObject entries(JSObject checkpoint);
    @JSBody(params = "entries", script = "return entries.length;") private static native int length(JSObject entries);
    @JSBody(params = {"entries", "index"}, script = "return entries[index];") private static native JSObject item(JSObject entries, int index);
    @JSBody(params = "entry", script = "return entry.signature;") private static native String signature(JSObject entry);
    @JSBody(params = "entry", script = "return entry.schema;") private static native String schema(JSObject entry);
    @JSBody(params = "entry", script = "return entry.payload;") private static native String payload(JSObject entry);
}
