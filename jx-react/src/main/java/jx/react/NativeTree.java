package jx.react;

import java.util.Objects;
import java.util.IdentityHashMap;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSBodyImport;
import org.teavm.jso.JSObject;

/** Invocation-owned native construction instructions. Java prepares values; the native
 * component materializes them after its Java callback has unwound. No instruction is a
 * React element and none may cross the public interop boundary as one. */
final class NativeTree {
    static final JSObject MATERIALIZE = materializer(portalFactory());
    private final JSObject instructions = instructions();
    private final JSObject bindingPlans = newBindingPlans();
    JSObject bindingPlans() { return bindingPlans; }
    private final IdentityHashMap<Object,Integer> prepared = new IdentityHashMap<>();
    Integer prepared(Object identity) { return prepared.get(identity); }
    void prepared(Object identity, int index) { prepared.put(identity, index); }

    /** Owned by one Java portal description. Only a completed native portal is retained;
     * instruction sequences remain invocation-local and cannot enter this slot. */
    static final class PortalSlot {
        private final JSObject state = emptySlot();
        JSObject value() { return retained(state); }
    }

    int value(JSObject value) { return value(instructions, value); }
    void sourceFactory(int instruction, JSObject factory) { sourceFactory(instructions, instruction, factory); }
    int element(JSObject type, JSObject props, int... children) {
        return element(instructions, Objects.requireNonNull(type), props, children, -1);
    }
    int suspense(JSObject type, JSObject props, int fallback, int child) {
        return element(instructions, Objects.requireNonNull(type), props, new int[] {child}, fallback);
    }
    int array(int[] children, boolean fixed) { return array(instructions, children, fixed); }
    int copy(int original, JSObject overrides) { return copy(instructions, original, overrides); }
    int retain(int original, JSObject slot) { return retain(instructions, original, slot); }
    int copyDescription(int original, int description, boolean replaceRef) {
        return copyDescription(instructions, original, description, replaceRef);
    }
    int bindDescription(int original, int description, int category, JSObject root) {
        return bindDescription(instructions, original, description, category, root);
    }
    int classOwner(int original, JSObject type, String path, boolean trackSkipped) {
        return classOwner(instructions, original, type, path, trackSkipped);
    }
    int portal(int child, JSObject target, PortalSlot slot) {
        return portal(instructions, child, target, Objects.requireNonNull(slot).state);
    }
    JSObject finish(int root) { return plan(instructions, root); }
    static JSObject materialize(JSObject plan) { return invoke(MATERIALIZE, plan); }

    @JSBody(script = "return [];") private static native JSObject instructions();
    @JSBody(script = "return new WeakMap();") private static native JSObject newBindingPlans();
    @JSBody(params = {"steps", "index", "factory"}, script = """
        if (!Number.isInteger(index) || index < 0 || index >= steps.length || steps[index].kind !== 1
            || typeof factory !== 'function') throw new Error('Invalid attributed JX native instruction');
        steps[index].factory = factory;
        """)
    private static native void sourceFactory(JSObject steps, int index, JSObject factory);
    @JSBody(script = "return Object.create(null);") private static native JSObject emptySlot();
    @JSBody(params = "slot", script = "return slot.value === undefined ? null : slot.value;")
    private static native JSObject retained(JSObject slot);
    @JSBody(params = {"steps", "value"}, script = "return steps.push({kind: 0, value: value}) - 1;")
    private static native int value(JSObject steps, JSObject value);
    @JSBody(params = {"steps", "type", "props", "children", "fallback"}, script = "return steps.push({kind: 1, type: type, props: props, children: Array.from(children), fallback: fallback}) - 1;")
    private static native int element(JSObject steps, JSObject type, JSObject props, int[] children, int fallback);
    @JSBody(params = {"steps", "children", "fixed"}, script = "return steps.push({kind: 2, children: Array.from(children), fixed: fixed}) - 1;")
    private static native int array(JSObject steps, int[] children, boolean fixed);
    @JSBody(params = {"steps", "original", "overrides"}, script = "return steps.push({kind: 3, original: original, overrides: overrides}) - 1;")
    private static native int copy(JSObject steps, int original, JSObject overrides);
    @JSBody(params = {"steps", "original", "slot"}, script = "return steps.push({kind: 5, original: original, slot: slot}) - 1;")
    private static native int retain(JSObject steps, int original, JSObject slot);
    @JSBody(params = {"steps", "original", "description", "replaceRef"}, script = "return steps.push({kind: 6, original: original, description: description, replaceRef: replaceRef}) - 1;")
    private static native int copyDescription(JSObject steps, int original, int description, boolean replaceRef);
    @JSBody(params = {"steps", "original", "description", "category", "root"}, script = "return steps.push({kind: 7, original: original, description: description, category: category, root: root}) - 1;")
    private static native int bindDescription(JSObject steps, int original, int description, int category, JSObject root);
    @JSBody(params = {"steps", "original", "type", "path", "trackSkipped"}, script = "return steps.push({kind: 8, original: original, type: type, path: path, trackSkipped: trackSkipped}) - 1;")
    private static native int classOwner(JSObject steps, int original, JSObject type, String path, boolean trackSkipped);
    @JSBody(params = {"steps", "child", "target", "slot"}, script = "return steps.push({kind: 4, child: child, target: target, slot: slot}) - 1;")
    private static native int portal(JSObject steps, int child, JSObject target, JSObject slot);
    @JSBody(params = {"steps", "root"}, script = "return {steps: steps, root: root};")
    private static native JSObject plan(JSObject steps, int root);
    @JSBody(params = {"materialize", "plan"}, script = "return materialize(plan);")
    private static native JSObject invoke(JSObject materialize, JSObject plan);

    // This function is called directly from the native React component. There is no
    // TeaVM functor or recursive Java conversion below createElement on this stack.
    // Keep each module import on its own bridge method: the pinned TeaVM 0.16.0
    // build retains only the first alias from a multi-import JSBody annotation.
    // Capture the public native function itself, without another Java callback.
    @JSBody(script = "return ReactDOM.createPortal;",
            imports = @JSBodyImport(alias = "ReactDOM", fromModule = "react-dom"))
    private static native JSObject portalFactory();
    @JSBody(params = "createPortal", script = """
        return function materializeJavaView(plan) {
            var steps = plan.steps, values = new Array(steps.length);
            function prior(index, current) {
                if (!Number.isInteger(index) || index < 0 || index >= current)
                    throw new Error('Invalid JX native instruction dependency');
                return values[index];
            }
            for (var i = 0; i < steps.length; i++) {
                var step = steps[i], props = step.props, children;
                switch (step.kind) {
                    case 0: values[i] = step.value; break;
                    case 1:
                        children = step.children.map(function(index) { return prior(index, i); });
                        if (step.fallback >= 0) props = Object.assign({}, props, {fallback: prior(step.fallback, i)});
                        values[i] = step.factory ? step.factory(step.type, props, children)
                            : React.createElement.apply(null, [step.type, props].concat(children));
                        break;
                    case 2:
                        children = step.children.map(function(index) { return prior(index, i); });
                        values[i] = step.fixed && children.length > 1
                            ? React.createElement.apply(null, [React.Fragment, null].concat(children)).props.children
                            : children;
                        break;
                    case 3: values[i] = React.cloneElement(prior(step.original, i), step.overrides); break;
                    case 4:
                        if (step.slot.value !== undefined) {
                            values[i] = step.slot.value;
                        } else {
                            var portal = createPortal(prior(step.child, i), step.target);
                            // Publish only after native construction succeeds. The same slot can
                            // occur twice in this invocation, before Java can observe its value.
                            step.slot.value = portal;
                            values[i] = portal;
                        }
                        break;
                    case 5:
                        values[i] = prior(step.original, i);
                        if (step.slot.bindingRoot) {
                            var root = step.slot.bindingRoot, positions = step.slot.positions;
                            if (root.closed || globalThis.__JX_HOT__.roots.get(root.id) !== root)
                                throw new Error('Hot View root closed during native construction');
                            var retained = positions.get(step.slot.identity);
                            if (retained) values[i] = retained.value;
                            else {
                                if (positions.size >= 4096) throw new Error('Hot View binding exceeds 4096 positions for one retained View/root');
                                positions.set(step.slot.identity, step.slot);
                            }
                            step.slot.bindingRoot = null; step.slot.positions = null; step.slot.identity = null;
                        }
                        step.slot.value = values[i]; step.slot.ready = true;
                        // Native cloning has finished; do not retain the Java chain of
                        // earlier descriptions solely for construction provenance.
                        step.slot.source = null;
                        break;
                    case 6:
                        var description = prior(step.description, i);
                        if (!React.isValidElement(description)) throw new Error('Only native elements can be copied');
                        props = Object.assign({}, description.props);
                        if (!step.replaceRef) delete props.ref;
                        else if (!Object.prototype.hasOwnProperty.call(props, 'ref')) props.ref = null;
                        if (description.key !== null) props.key = description.key;
                        values[i] = React.cloneElement(prior(step.original, i), props);
                        break;
                    case 7:
                        var base = prior(step.original, i), bound = prior(step.description, i);
                        props = {};
                        if (step.category === 1) {
                            props.jxPath = bound.props.jxPath;
                            props.jxRoot = bound.props.jxRoot;
                        } else if (step.category === 2) {
                            props.__jxPath = bound.props.__jxPath;
                            props.__jxRootToken = step.root;
                        } else {
                            if (Object.prototype.hasOwnProperty.call(bound.props, 'children')) props.children = bound.props.children;
                            if (Object.prototype.hasOwnProperty.call(bound.props, 'fallback')) props.fallback = bound.props.fallback;
                        }
                        if (bound.key !== null) props.key = bound.key;
                        // Rebind only framework metadata/children. User props/defaults/refs
                        // retain the snapshot of the original native creation.
                        values[i] = React.cloneElement(base, props);
                        break;
                    case 8:
                        var original = prior(step.original, i);
                        values[i] = React.createElement(step.type, {element: original, path: step.path, trackSkipped: step.trackSkipped,
                            key: original.key === null ? undefined : original.key});
                        break;
                    default: throw new Error('Unknown JX native instruction');
                }
            }
            if (!Number.isInteger(plan.root) || plan.root < 0 || plan.root >= values.length)
                throw new Error('Invalid JX native root');
            return values[plan.root];
        };
        """, imports = @JSBodyImport(alias = "React", fromModule = "react"))
    private static native JSObject materializer(JSObject createPortal);
}
