package jx.fixture;

import jx.*;
import jx.react.React;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSBodyImport;
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;

/** Java-authored functional exports exercise ownership in actual native React roots. */
public final class HotExportApplication {
    private HotExportApplication() {}
    private static React.Root root;
    private static ComponentType<String> embeddedExport;
    private static final ComponentType<String> COUNTER = new ComponentType<>("hot.BoundaryCounter", "state:1", id -> {
        State<Integer> count = Hooks.useState(0);
        return Views.element("button", Attributes.create().attr("data-counter", id)
                .on("onClick", event -> count.update(value -> value + 1)), id + ":" + count.value());
    });
    private static final Promise<Void> EXPORT_GATE = Promise.create(ignored -> {});
    private static final ComponentType<String> DIRECT_EXPORTED = new ComponentType<>("hot.DirectExport", "state,effect:1", id -> {
        State<Integer> count = Hooks.useState(0);
        Hooks.useEffect(() -> {
            exportEffect(id, true);
            return () -> exportEffect(id, false);
        }, Dependencies.of(id));
        if (id.equals("suspended")) Hooks.use(EXPORT_GATE);
        if (id.equals("throws")) throw new IllegalStateException("Expected exported render failure");
        if (id.startsWith("empty")) return null;
        return Views.element("button", Attributes.create().attr("data-counter", id)
                .on("onClick", event -> count.update(value -> value + 1)), id + ":" + count.value());
    });
    private static final ComponentType<Void> APP = new ComponentType<>("hot.ExportApplication", "state:1", ignored -> {
        State<Boolean> embedded = Hooks.useState(false);
        return Views.element("main", Attributes.create(),
                Views.component(COUNTER, "owned"),
                Views.element("button", Attributes.create().attr("id", "toggle-export")
                        .on("onClick", event -> embedded.update(value -> !value)), "Toggle export"),
                embedded.value() ? Views.component(embeddedExport, "embedded") : null);
    });
    public static void main() {
        JSObject exported = React.exportComponent(DIRECT_EXPORTED, HotExportApplication::id);
        embeddedExport = React.binding("hot.EmbeddedExport", exported, HotExportApplication::props);
        root = React.mountStrict("root", APP, null);
        install(exported, nativeReact(), nativeCreateRoot(), () -> root.close());
    }
    @JSFunctor private interface Close extends JSObject { void close(); }
    @JSBody(params = "props", script = "if (typeof props.id !== 'string') throw new Error('Expected fixture id'); return props.id;")
    private static native String id(JSObject props);
    @JSBody(params = "id", script = "return {id: id};")
    private static native JSObject props(String id);
    @JSBody(params = {"id", "connected"}, script = "(globalThis.hotExportEffects ||= []).push({id: id, connected: connected});")
    private static native void exportEffect(String id, boolean connected);
    @JSBody(script = "return Runtime;", imports = @JSBodyImport(alias = "Runtime", fromModule = "react"))
    private static native JSObject nativeReact();
    @JSBody(script = "return Client.createRoot;", imports = @JSBodyImport(alias = "Client", fromModule = "react-dom/client"))
    private static native JSObject nativeCreateRoot();
    @JSBody(params = {"component", "runtime", "createRoot", "closeOwned"}, script = """
        var roots = new Map();
        globalThis.hotBoundaryExternal = function(action, id) {
            var previous = globalThis.IS_REACT_ACT_ENVIRONMENT;
            globalThis.IS_REACT_ACT_ENVIRONMENT = true;
            var outcome;
            try { outcome = runtime.act(function() {
                if (action === 'close-owned') { closeOwned(); return; }
                if (action === 'mount' || action === 'mount-limit') {
                    if (roots.has(id)) throw new Error('Duplicate fixture root');
                    var host = document.createElement('div'); host.dataset.externalRoot = id;
                    document.body.appendChild(host);
                    var root = createRoot(host, {onUncaughtError: function(error) {
                        (globalThis.hotExportUncaught ||= []).push(String(error));
                    }});
                    var contents = action === 'mount-limit'
                        ? Array.from({length: 4096}, function(_, index) {
                            return runtime.createElement(component, {key: index, id: 'empty-' + index});
                        }) : runtime.createElement(component, {id: id});
                    var child = runtime.createElement(runtime.Suspense,
                        {fallback: runtime.createElement('p', {'data-pending': id}, 'Pending')},
                        contents);
                    roots.set(id, {root: root, host: host, child: child});
                    root.render(runtime.createElement(runtime.StrictMode, null,
                        runtime.createElement(runtime.Activity, {mode: 'visible'}, child)));
                } else if (action === 'hide' || action === 'show') {
                    var owner = roots.get(id);
                    if (!owner) throw new Error('Missing fixture root');
                    owner.root.render(runtime.createElement(runtime.StrictMode, null,
                        runtime.createElement(runtime.Activity,
                            {mode: action === 'hide' ? 'hidden' : 'visible'}, owner.child)));
                } else if (action === 'unmount') {
                    var owner = roots.get(id);
                    if (!owner) throw new Error('Missing fixture root');
                    owner.root.unmount(); owner.host.remove(); roots.delete(id);
                } else throw new Error('Unknown fixture action');
            }); } catch (error) { globalThis.IS_REACT_ACT_ENVIRONMENT = previous; throw error; }
            return new Promise(function(resolve, reject) {
                outcome.then(function(value) { globalThis.IS_REACT_ACT_ENVIRONMENT = previous; resolve(value); },
                    function(error) { globalThis.IS_REACT_ACT_ENVIRONMENT = previous; reject(error); });
            });
        };
        """)
    private static native void install(JSObject component, JSObject runtime, JSObject createRoot, Close closeOwned);
}
