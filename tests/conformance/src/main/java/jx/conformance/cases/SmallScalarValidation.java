package jx.conformance.cases;

import org.teavm.jso.JSBody;
import org.teavm.jso.JSBodyImport;
import org.teavm.jso.JSObject;

/** Native-interop test boundary: intentionally invalid JS input must never narrow silently. */
final class SmallScalarValidation {
    private SmallScalarValidation() {}
    static void install() { install(react(), rootFactory(), flush()); }
    @JSBody(script = "return Runtime;", imports = @JSBodyImport(alias = "Runtime", fromModule = "react"))
    private static native JSObject react();
    @JSBody(script = "return Client.createRoot;", imports = @JSBodyImport(alias = "Client", fromModule = "react-dom/client"))
    private static native JSObject rootFactory();
    @JSBody(script = "return DOM.flushSync;", imports = @JSBodyImport(alias = "DOM", fromModule = "react-dom"))
    private static native JSObject flush();
    @JSBody(params = {"React", "createRoot", "flushSync"}, script = """
        globalThis.__probeSmallScalar = function(field, value) {
            var peer = globalThis.__nullableClassOwners.get('small');
            var errors = [], node = document.createElement('div');
            var root = createRoot(node, {onUncaughtError: function(error) { errors.push(String(error)); }});
            try {
                var props = Object.assign({}, peer.props);
                props[field] = value;
                flushSync(function() { root.render(React.createElement(peer.constructor, props)); });
                return {errors: errors, rendered: node.querySelector('output') !== null};
            } finally { flushSync(function() { root.unmount(); }); }
        };
        """)
    private static native void install(JSObject react, JSObject createRoot, JSObject flushSync);
    @JSBody(script = "delete globalThis.__probeSmallScalar;")
    static native void remove();
}
