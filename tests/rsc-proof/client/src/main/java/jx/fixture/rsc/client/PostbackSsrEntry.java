package jx.fixture.rsc.client;

import jx.Views;
import jx.react.React;
import jx.react.ReactFormState;
import jx.react.ReactServer;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;

/** Separate normal-React SSR generation. It never runs in the browser or react-server process. */
public final class PostbackSsrEntry {
    private PostbackSsrEntry() {}
    @JSFunctor interface Render extends JSObject { JSObject render(JSObject tree, JSObject state, JSObject writable, boolean strict); }
    @JSFunctor interface Abort extends JSObject { void abort(); }
    public static void main(String[] arguments) {
        register(React.exportComponent(NotesForm.JX, PostbackBindings::notes), React.exportComponent(PostbackApp.JX, PostbackBindings::props), (tree, state, writable, strict) -> {
            var view = Views.component(PostbackBindings.TREE, tree);
            var render = ReactServer.renderToPipeableStream(strict ? React.strictMode(view) : view,
                    ReactServer.StreamOptions.defaults(), ReactFormState.fromNative(state));
            return handle(render::abort, React.thenable(render.shellReady().map(ignored -> { render.pipe(writable); return null; })));
        }, (tree, state, ignored, strict) -> {
            var view = Views.component(PostbackBindings.TREE, tree);
            return React.thenable(ReactServer.renderToReadableStream(strict ? React.strictMode(view) : view,
                    ReactServer.StreamOptions.defaults(), ReactFormState.fromNative(state))
                    .map(render -> webHandle(render::abort, render.stream())));
        });
    }
    @JSBody(params = {"notes", "component", "pipe", "web"}, script = "globalThis.__jxPostbackSsr = {NotesForm: notes, PostbackApp: component, pipe: pipe, web: web};")
    private static native void register(JSObject notes, JSObject component, Render pipe, Render web);
    @JSBody(params = {"abort", "ready"}, script = "return {abort: abort, ready: ready};") private static native JSObject handle(Abort abort, JSObject ready);
    @JSBody(params = {"abort", "stream"}, script = "return {abort: abort, stream: stream};") private static native JSObject webHandle(Abort abort, JSObject stream);
}
