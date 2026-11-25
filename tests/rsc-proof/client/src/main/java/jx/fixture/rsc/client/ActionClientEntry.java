package jx.fixture.rsc.client;

import jx.fixture.rsc.NoteContracts;
import jx.react.React;
import jx.react.ReactServerFunctions;
import jx.react.ReactFormState;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;

/** Framework-owned decoder: the native function values came from the official Flight decoder. */
public final class ActionClientEntry {
    private ActionClientEntry() {}
    @JSFunctor interface Report extends JSObject { void report(String error); }
    @JSFunctor interface Hydrate extends JSObject { void hydrate(JSObject tree, JSObject state, Report report, boolean strict); }
    public static void main(String[] arguments) {
        register(React.exportComponent(NotesForm.JX, value -> new NotesForm.Props(
                ReactServerFunctions.bind(NoteContracts.PREVIEW, function(value, "preview")),
                ReactServerFunctions.bindForm(NoteContracts.SAVE, function(value, "save")), note(value))),
                React.exportComponent(PostbackApp.JX, PostbackBindings::props),
                (tree, state, report, strict) -> {
                    var options = React.RootOptions.defaults().withRecoverableError(error -> report.report(error.error().getMessage()))
                            .withUncaughtError(error -> report.report(error.error().getMessage()));
                    if (strict) React.hydrateStrict("app", PostbackBindings.TREE, tree, options, ReactFormState.fromNative(state));
                    else React.hydrate("app", PostbackBindings.TREE, tree, options, ReactFormState.fromNative(state));
                });
    }
    @JSBody(params = {"component", "postback", "hydrate"}, script = "globalThis.__jxActionClient = {NotesForm: component, PostbackApp: postback, hydrate: hydrate};") private static native void register(JSObject component, JSObject postback, Hydrate hydrate);
    @JSBody(params = {"value", "name"}, script = "if (typeof value[name] !== 'function') throw new TypeError('Invalid server function reference'); return value[name];") private static native JSObject function(JSObject value, String name);
    @JSBody(params = "value", script = "if (value.note !== 'alice-note' && value.note !== 'bob-note') throw new TypeError('Invalid note reference'); return value.note;") private static native String note(JSObject value);
}
