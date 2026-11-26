package jx.fixture.rsc.server;

import jx.ComponentType;
import jx.Views;
import jx.fixture.rsc.NoteContracts;
import jx.fixture.rsc.NoteContractsReferences;
import jx.fixture.rsc.NativeNotesPropsReferences;
import jx.fixture.rsc.CounterPropsReferences;
import jx.react.React;
import jx.react.ReactServerComponents;
import jx.react.ReactServerFunctions;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;

/** Framework-owned conversion of a verified host request, never browser-supplied identity. */
public final class ActionServerEntry {
    private ActionServerEntry() {}
    @JSFunctor interface Context extends JSObject { JSObject current(String action); }
    @JSFunctor interface Create extends JSObject { JSObject create(Context context); }
    @JSFunctor interface Render extends JSObject { JSObject render(JSObject client, JSObject preview, JSObject save, String note); }
    @JSFunctor interface RenderNative extends JSObject { JSObject render(JSObject client, JSObject counter, JSObject preview, JSObject save, String note); }
    @JSFunctor interface Count extends JSObject { int get(); }
    @JSFunctor interface Reset extends JSObject { void run(); }
    @JSFunctor interface Describe extends JSObject { JSObject describe(JSObject reference); }
    private record ClientProps(JSObject preview, JSObject save, String note) {}
    public static void main(String[] arguments) {
        register(context -> {
            NoteActions notes = new NoteActions();
            JSObject preview = NoteContractsReferences.exportPREVIEW(
                    () -> invocation(context.current(NoteContracts.PREVIEW.id())), notes::preview);
            JSObject save = NoteContractsReferences.exportSAVE(
                    () -> invocation(context.current(NoteContracts.SAVE.id())), notes::save);
            return actions(preview, save, notes::writes, notes::reset, reference -> {
                var metadata = ReactServerFunctions.metadata(reference);
                return description(metadata.kind().name(), metadata.id(), metadata.inputSchema(), metadata.outputSchema());
            });
        }, (client, preview, save, note) -> {
            ComponentType<ClientProps> component = React.binding("NotesForm", client,
                    props -> props(props.preview(), props.save(), props.note()));
            return ReactServerComponents.element(Views.component(component, new ClientProps(preview, save, note)));
        }, (client, counter, preview, save, note) -> ReactServerComponents.element(Views.component(NativeNotesServer.JX,
                new NativeNotesServer.Props(NativeNotesPropsReferences.bindCONTRACT(client), CounterPropsReferences.bindCONTRACT(counter),
                        NoteContractsReferences.bindPREVIEW(preview), NoteContractsReferences.bindSAVE(save), note))));
    }
    private static NoteActions.Invocation invocation(JSObject value) {
        return new NoteActions.Invocation(text(value, "subject"), text(value, "tenant"), text(value, "action"), text(value, "operation"),
                React.promise(ready(value)).map(ignored -> null));
    }
    @JSBody(params = {"create", "render", "renderNative"}, script = "globalThis.__jxServerActions = {create, render, renderNative};") private static native void register(Create create, Render render, RenderNative renderNative);
    @JSBody(params = {"preview", "save", "writes", "reset", "describe"}, script = "return {preview, save, writes, reset, describe};") private static native JSObject actions(JSObject preview, JSObject save, Count writes, Reset reset, Describe describe);
    @JSBody(params = {"kind", "id", "input", "output"}, script = "return Object.freeze({kind, id, input, output});") private static native JSObject description(String kind, String id, String input, String output);
    @JSBody(params = {"preview", "save", "note"}, script = "return {preview, save, note};") private static native JSObject props(JSObject preview, JSObject save, String note);
    @JSBody(params = {"context", "name"}, script = "if (!context || typeof context[name] !== 'string' || context[name].length > 128) throw new TypeError('Invalid verified invocation context'); return context[name];") private static native String text(JSObject context, String name);
    @JSBody(params = "context", script = "return context.ready;") private static native JSObject ready(JSObject context);
}
