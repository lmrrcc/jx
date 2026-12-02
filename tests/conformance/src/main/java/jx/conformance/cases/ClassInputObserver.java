package jx.conformance.cases;

import jx.ComponentType;
import jx.View;
import jx.Views;
import jx.react.React;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSBodyImport;
import org.teavm.jso.JSObject;

/** Test-only observation of React's public class instance, without adding user props. */
final class ClassInputObserver {
    private ClassInputObserver() {}
    private record Input(View child, String id) {}
    private static final ComponentType<Input> TYPE = React.binding("ClassInputObserver", observer(),
            input -> props(React.element(input.child()), input.id()));
    static View observe(View child, String id) { return Views.component(TYPE, new Input(child, id)); }
    @JSBody(params = {"element", "id"}, script = "return {element: element, id: id};")
    private static native JSObject props(JSObject element, String id);
    @JSBody(script = """
        return function ClassInputObserver(input) {
            var ref = React.useCallback(function(peer) {
                var owners = globalThis.__classInputOwners || (globalThis.__classInputOwners = new Map());
                if (peer === null) owners.delete(input.id); else owners.set(input.id, peer);
            }, [input.id]);
            return React.cloneElement(input.element, {ref: ref});
        };
        """, imports = @JSBodyImport(alias = "React", fromModule = "react"))
    private static native JSObject observer();
}
