package jx.fixture.rsc.client;

import jx.fixture.rsc.NoteContracts;
import jx.react.React;
import jx.react.ReactServerFunctions;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;

/** Framework-owned decoder: the native function values came from the official Flight decoder. */
public final class ActionClientEntry {
    private ActionClientEntry() {}
    public static void main(String[] arguments) {
        register(React.exportComponent(NotesForm.JX, value -> new NotesForm.Props(
                ReactServerFunctions.bind(NoteContracts.PREVIEW, function(value, "preview")),
                ReactServerFunctions.bindForm(NoteContracts.SAVE, function(value, "save")), note(value))));
    }
    @JSBody(params = "component", script = "globalThis.__jxActionClient = {NotesForm: component};") private static native void register(JSObject component);
    @JSBody(params = {"value", "name"}, script = "if (typeof value[name] !== 'function') throw new TypeError('Invalid server function reference'); return value[name];") private static native JSObject function(JSObject value, String name);
    @JSBody(params = "value", script = "if (value.note !== 'alice-note' && value.note !== 'bob-note') throw new TypeError('Invalid note reference'); return value.note;") private static native String note(JSObject value);
}
