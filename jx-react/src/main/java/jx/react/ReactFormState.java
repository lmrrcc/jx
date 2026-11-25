package jx.react;

import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;

/** Borrowed native postback result from the pinned public React decodeFormState API,
 * or its unchanged Flight-decoded value. This is framework transport metadata,
 * not editable application state or a checkpoint across Java generations.
 * The exact same encoded submission must feed the HTML renderer and hydrateRoot.
 *
 * <p>This first codec protocol accepts string state only, bounded to 65,536 UTF-16
 * units, identifiers/keys to 4096 and bound argument count to 16. Validation never
 * creates a marker or grants authority; the server must authenticate/authorize
 * and decode the actual original POST before emitting the value. Native object
 * ownership stays with that request/hydration; do not mutate or globally retain it. */
public final class ReactFormState {
    final JSObject value;
    private ReactFormState(JSObject value) { this.value = value; }
    /** Framework binding only. Null means no submitted state; malformed or incompatible
     * values throw. Never reconstruct the tuple from application-controlled fields. */
    public static ReactFormState fromNative(JSObject value) {
        if (value == null) return null;
        validate(value);
        return new ReactFormState(value);
    }
    @JSBody(params = "value", script = "if (!Array.isArray(value) || value.length !== 4 || typeof value[0] !== 'string' || value[0].length > 65536 || typeof value[1] !== 'string' || value[1].length > 4096 || typeof value[2] !== 'string' || value[2].length > 4096 || !Number.isInteger(value[3]) || value[3] < 0 || value[3] > 16) throw new TypeError('Invalid codec postback form state');")
    private static native void validate(JSObject value);
}
