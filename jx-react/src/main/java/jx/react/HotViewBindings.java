package jx.react;

import jx.ClassComponentType;
import jx.View;
import jx.Views;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;

/** Immutable native construction cache, owned by an actual development root.
 * A cache hit is never evidence that rendering or a checkpoint committed. */
final class HotViewBindings {
    private HotViewBindings() {}

    static int prepare(NativeTree tree, View view, String position, String container, String replacementKey) {
        if (view instanceof View.Text || view instanceof View.Empty)
            return React.prepareDescription(tree, view, position, container, replacementKey);
        JSObject root = HotReload.bindingRoot();
        String key = replacementKey == null ? Views.key(view) : replacementKey;
        String identityPosition = key == null ? position : HotReload.keyedPosition(container, key);
        JSObject slot = slot(root, view, HotReload.bindingOwner(), identityPosition, container, key, tree.bindingPlans());
        if (ready(slot)) return tree.value(value(slot));
        Integer pending = tree.prepared(slot);
        if (pending != null) return pending;
        int base = ReactCreations.base(tree, view);
        View underlying = view;
        while (underlying instanceof View.Keyed keyed) underlying = keyed.element();
        ClassComponentType<?,?,?> descriptor = switch (underlying) {
            case View.ClassComponentView<?,?,?> component -> component.component();
            case View.ClassPropsView<?,?,?> component -> component.component();
            default -> null;
        };
        int result;
        if (descriptor != null && descriptor.checkpoint() != null) {
            boolean trackSkipped = !descriptor.pure() || descriptor.lifecycle(ClassComponentType.Lifecycle.SHOULD_UPDATE);
            result = ClassCheckpoints.bind(tree, React.withKey(tree, base, key),
                    HotReload.childPath(descriptor.name(), key, position, container), trackSkipped);
        } else if (React.opaqueElement(underlying)) {
            result = React.withKey(tree, base, replacementKey);
        } else {
            int description = React.prepareDescription(tree, view, position, container, replacementKey);
            if (!Views.isValidElement(view)) result = description;
            else result = tree.bindDescription(base, description,
                    underlying instanceof View.ComponentView<?> ? 1 : descriptor != null ? 2 : 0, root);
        }
        int retained = tree.retain(result, slot);
        tree.prepared(slot, retained);
        return retained;
    }

    @JSBody(params = {"root", "view", "owner", "position", "container", "key", "pending"}, script = """
        var hot = globalThis.__JX_HOT__;
        if (!root || root.closed || hot.roots.get(root.id) !== root || !(root.bindings instanceof WeakMap))
            throw new Error('Hot View binding requires an active JX root');
        var identity = JSON.stringify([owner, position, container, key]);
        if (identity.length > 32768) throw new Error('Hot View binding path exceeds 32768 characters');
        var positions = root.bindings.get(view);
        if (!positions) { positions = new Map(); root.bindings.set(view, positions); }
        var slot = positions.get(identity);
        if (slot) return slot;
        var proposed = pending.get(positions);
        if (!proposed) { proposed = new Map(); pending.set(positions, proposed); }
        slot = proposed.get(identity);
        if (!slot) {
            if (positions.size + proposed.size >= 4096) throw new Error('Hot View binding exceeds 4096 positions for one retained View/root');
            slot = {ready: false, value: null, bindingRoot: root, positions: positions, identity: identity};
            proposed.set(identity, slot);
        }
        return slot;
        """)
    private static native JSObject slot(JSObject root, Object view, String owner, String position, String container, String key, JSObject pending);
    @JSBody(params = "slot", script = "return slot.ready;") private static native boolean ready(JSObject slot);
    @JSBody(params = "slot", script = "return slot.value;") private static native JSObject value(JSObject slot);
}
