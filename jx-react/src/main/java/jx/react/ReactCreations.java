package jx.react;

import java.util.ArrayList;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import jx.View;
import jx.spi.SourceSite;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;

/** JavaScript-event-loop-owned construction state. Only completed native values
 * enter the weak identity cache; Java render collections are released in finally.
 * Hot subtree rebinding is a separate, not-yet-qualified boundary. */
final class ReactCreations {
    private static final JSObject VALUES = weakMap();
    private static final int MAX_CREATED_PER_RENDER = 65536;
    private static ArrayList<View> current;
    private ReactCreations() {}

    static void created(View view) {
        created(view, null);
    }

    static void created(View view, SourceSite site) {
        if (HotReload.enabled() || view instanceof View.Text || view instanceof View.Empty) return;
        JSObject saved = slot(VALUES, view);
        if (site != null) sourceFactory(saved, SourceFactories.get(site));
        if (current != null) {
            if (current.size() >= MAX_CREATED_PER_RENDER)
                throw new IllegalStateException("A Java render exceeds 65536 View constructions");
            current.add(view);
        } else {
            // This includes application/static construction before mount. Service
            // discovery precedes this callback, so it needs no exported installer.
            NativeTree.materialize(React.prepare(view));
        }
    }

    static void copied(View copy, View original, boolean refReplaced) {
        if (HotReload.enabled()) return;
        markCopy(slot(VALUES, copy), original, refReplaced);
        if (current == null) NativeTree.materialize(React.prepare(copy));
    }

    static JSObject render(Supplier<View> renderer) {
        return render(renderer, HotReload.viewPath(), HotReload.viewPath());
    }
    static JSObject render(Supplier<View> renderer, String position, String container) {
        if (HotReload.enabled()) return React.prepare(renderer.get(), position, container);
        var previous = current;
        var created = new ArrayList<View>();
        current = created;
        try {
            View result = renderer.get();
            current = previous;
            NativeTree tree = new NativeTree();
            // Include Views carried in opaque props; never inspect application records.
            for (View value : created) React.prepare(tree, value, position, container, null);
            return tree.finish(React.prepare(tree, result, position, container, null));
        } finally {
            current = previous;
            created.clear();
        }
    }

    static int prepare(NativeTree tree, View view, IntSupplier build) {
        if (HotReload.enabled() || view instanceof View.Text || view instanceof View.Empty) return build.getAsInt();
        JSObject saved = slot(VALUES, view);
        if (ready(saved)) return tree.value(value(saved));
        Integer pending = tree.prepared(view);
        if (pending != null) return pending;
        View original = (View) source(saved);
        int result;
        if (original != null) {
            int source = React.prepare(tree, original, "", "", null);
            if (view instanceof View.ClassPropsView<?,?,?> raw) {
                result = tree.copy(source, ReactClasses.cloneOverrides(raw, replacesRef(saved)));
            } else {
                result = tree.copyDescription(source, build.getAsInt(), replacesRef(saved));
            }
        } else {
            result = build.getAsInt();
            JSObject factory = sourceFactory(saved);
            if (factory != null) tree.sourceFactory(result, factory);
        }
        int retained = tree.retain(result, saved);
        tree.prepared(view, retained);
        return retained;
    }

    @JSBody(script = "return new WeakMap();") private static native JSObject weakMap();
    @JSBody(params = {"cache", "view"}, script = """
        var result = cache.get(view);
        if (!result) { result = {ready: false, value: null, source: null, refReplaced: false}; cache.set(view, result); }
        return result;
        """)
    private static native JSObject slot(JSObject cache, Object view);
    @JSBody(params = "slot", script = "return slot.ready;") private static native boolean ready(JSObject slot);
    @JSBody(params = "slot", script = "return slot.value;") private static native JSObject value(JSObject slot);
    @JSBody(params = {"slot", "factory"}, script = "slot.factory = factory;")
    private static native void sourceFactory(JSObject slot, JSObject factory);
    @JSBody(params = "slot", script = "return slot.factory || null;")
    private static native JSObject sourceFactory(JSObject slot);
    @JSBody(params = "slot", script = "return slot.source;") private static native Object source(JSObject slot);
    @JSBody(params = "slot", script = "return slot.refReplaced;") private static native boolean replacesRef(JSObject slot);
    @JSBody(params = {"slot", "source", "refReplaced"}, script = """
        slot.ready = false; slot.value = null; slot.source = source; slot.refReplaced = refReplaced;
        """) private static native void markCopy(JSObject slot, Object source, boolean refReplaced);
}
