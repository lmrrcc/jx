package jx.fixture.rsc.client;

import jx.ComponentType;
import jx.ServerFormAction;
import jx.fixture.rsc.NoteContracts;
import jx.fixture.rsc.NoteContractsReferences;
import jx.fixture.rsc.NoteContracts.NoteState;
import jx.react.React;
import jx.react.ReactServerFunctions;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;

/** Explicit fixture transport schema. Native references are decoded by Flight, never by Java reflection. */
final class PostbackBindings {
    private PostbackBindings() {}
    private static final ServerFormAction.Contract<NoteState> OTHER = new ServerFormAction.Contract<>("notes.other.v1", NoteContracts.STATE);
    static final ComponentType<JSObject> TREE = React.binding("FlightRoot", treeFunction(), PostbackBindings::treeProps);
    static NotesForm.Props notes(JSObject value) {
        String note = text(value, "note");
        if (!note.equals("alice-note") && !note.equals("bob-note")) throw new IllegalArgumentException("Invalid note reference");
        return new NotesForm.Props(NoteContractsReferences.bindPREVIEW(function(value, "preview")),
                NoteContractsReferences.bindSAVE(function(value, "save")), note);
    }
    static PostbackApp.Props props(JSObject value) {
        return new PostbackApp.Props(NoteContractsReferences.bindSAVE(function(value, "save")),
                ReactServerFunctions.bindForm(OTHER, function(value, "other")),
                NoteContractsReferences.bindSAVE(function(value, "bound")),
                text(value, "note"), text(value, "csrf"), text(value, "operation"), nullableText(value, "permalink"), nullableText(value, "otherPermalink"), text(value, "primaryKey"), text(value, "build"), replay(value));
    }
    @JSBody(script = "return function FlightRoot(props) { return props.tree; };") private static native JSObject treeFunction();
    @JSBody(params = "tree", script = "return {tree: tree};") private static native JSObject treeProps(JSObject tree);
    @JSBody(params = {"value", "name"}, script = "if (!value || typeof value[name] !== 'function') throw new TypeError('Invalid form reference'); return value[name];") private static native JSObject function(JSObject value, String name);
    @JSBody(params = {"value", "name"}, script = "if (!value || typeof value[name] !== 'string' || value[name].length > 2048) throw new TypeError('Invalid postback props'); return value[name];") private static native String text(JSObject value, String name);
    @JSBody(params = {"value", "name"}, script = "if (value && value[name] === null) return null; if (!value || typeof value[name] !== 'string' || value[name].length > 2048) throw new TypeError('Invalid postback permalink'); return value[name];") private static native String nullableText(JSObject value, String name);
    @JSBody(params = "value", script = "if (!value || typeof value.replay !== 'boolean') throw new TypeError('Invalid postback replay flag'); return value.replay;") private static native boolean replay(JSObject value);
}
