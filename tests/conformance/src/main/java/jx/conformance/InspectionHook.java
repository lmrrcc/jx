package jx.conformance;

import java.util.Objects;
import jx.Context;
import jx.Dependencies;
import jx.Hooks;
import jx.ReducerState;
import jx.Ref;
import jx.State;
import org.teavm.jso.JSBody;

/** Labelled committed snapshots, inspected only by the official native backend. */
public final class InspectionHook {
    public static final Context<String> SCOPE = Hooks.createContext("default");
    public static final Context<String> TAG = Hooks.createContext("default");
    public record Derived(String text, int width) {}
    public record Editor(String owner, String id, int value, int count, Derived derived,
                         String scope, String tag, String status, String receipt, String geometry,
                         Runnable increment, Runnable dispatch, Runnable callback) {}

    /** A callable with an inspectable version; formatting never invokes the action. */
    private static final class TaggedCallback implements Runnable {
        private final String owner;
        private final int revision;
        TaggedCallback(String owner, int revision) { this.owner = owner; this.revision = revision; }
        @Override public void run() { Bench.log("invoke " + owner + " " + revision); }
    }

    private InspectionHook() {}

    public static Editor useInspectable(String owner, int initial, InteractionStore source,
                                        String sourceName, int policy, boolean fault) {
        Objects.requireNonNull(owner); Objects.requireNonNull(source);
        String scope = Hooks.useContext(SCOPE), tag = Hooks.useContext(TAG);
        State<Integer> value = Hooks.useStateLazy(() -> {
            Bench.log("initialize state " + owner); return initial;
        });
        ReducerState<Integer, Integer> count = Hooks.useReducerLazy((previous, amount) -> {
            Bench.log("reduce " + owner + " " + amount); return previous + amount;
        }, () -> { Bench.log("initialize reducer " + owner); return initial * 2; });
        InteractionStore.Snapshot snapshot = Hooks.useSyncExternalStore(source);
        Derived derived = Hooks.useMemo(() -> {
            String text = value.value() + ":" + count.value() + ":" + snapshot.value() + ":" + policy;
            Bench.log("calculate " + owner + " " + text);
            return new Derived(text, 20 + value.value() + count.value() + snapshot.value() + policy);
        }, Dependencies.of(value.value(), count.value(), snapshot, policy));
        TaggedCallback callback = Hooks.useCallback(new TaggedCallback(owner, policy), Dependencies.of(policy));
        Ref<TaggedCallback> publishedCallback = Hooks.useRef(null);
        Hooks.useLayoutEffect(() -> {
            publishedCallback.set(callback);
            Bench.log("callback commit " + owner + " " + callback.revision);
            return () -> { if (publishedCallback.current() == callback) publishedCallback.set(null); };
        }, Dependencies.of(owner, callback));
        State<String> status = Hooks.useState("pending");
        State<String> receipt = Hooks.useState("none");
        State<String> geometry = Hooks.useState("unmeasured");
        String id = Hooks.useId();
        java.util.function.Consumer<String> receive = Hooks.useEffectEvent(message -> {
            Bench.log("deliver " + owner + " " + policy + " " + message);
            receipt.set(policy + ":" + message);
        });
        Hooks.useEffect(() -> {
            Runnable close = source.observe(message -> receive.accept(message));
            Bench.log("observe " + owner + " " + sourceName);
            status.set(sourceName + " live");
            return () -> { close.run(); Bench.log("release " + owner + " " + sourceName); };
        }, Dependencies.of(owner, source, sourceName));
        Hooks.useInsertionEffect(() -> {
            InsertionStyles.Sheet sheet = InsertionStyles.install(id, "debug-" + owner,
                    new InsertionStyles.Rule(derived.width(), "rgb(10, 20, 30)"));
            Bench.log("insert " + owner + " " + derived.width());
            return () -> { sheet.close(); Bench.log("remove " + owner + " " + derived.width()); };
        }, Dependencies.of(id, owner, derived));
        Hooks.useLayoutEffect(() -> {
            String width = measure(id);
            Bench.log("measure " + owner + " " + width);
            geometry.set(width);
            return () -> Bench.log("unmeasure " + owner + " " + width);
        }, Dependencies.of(id, owner, derived));

        Hooks.useDebugValue(value.value(), current -> {
            String formatted = label(owner, "state", current.toString());
            if (fault) throw new IllegalStateException("Inspection formatter fixture failure");
            return formatted;
        });
        Hooks.useDebugValue(count.value(), current -> label(owner, "reducer", current.toString()));
        Hooks.useDebugValue(derived, current -> label(owner, "memo", current.text()));
        // Inspect the callback published by the last real layout commit. Native
        // DevTools can return a fresh callback candidate during its hook replay.
        Hooks.useDebugValue(publishedCallback.current(), current ->
                label(owner, "callback", Integer.toString(current.revision)));
        Hooks.useDebugValue(scope, current -> label(owner, "scope", String.valueOf(current)));
        Hooks.useDebugValue(tag, current -> label(owner, "tag", String.valueOf(current)));
        Hooks.useDebugValue(snapshot, current -> label(owner, "store", current.value() + ":" + current.revision()));
        Hooks.useDebugValue(status.value(), current -> label(owner, "effect", current));
        Hooks.useDebugValue(receipt.value(), current -> label(owner, "event", current));
        Hooks.useDebugValue(derived, current -> label(owner, "rule", Integer.toString(current.width())));
        Hooks.useDebugValue(geometry.value(), current -> label(owner, "layout", current));
        return new Editor(owner, id, value.value(), count.value(), derived, scope, tag,
                status.value(), receipt.value(), geometry.value(),
                () -> value.update(previous -> previous + 1), () -> count.dispatch().accept(3), callback);
    }

    private static String label(String owner, String kind, String value) {
        requireOriginalDiagnosticPolicy();
        Bench.log("format " + owner + " " + kind);
        return "inspect/" + owner + "/" + kind + "=" + value;
    }

    @JSBody(script = "if (Error.stackTraceLimit !== globalThis.__benchInitialStackLimit)"
            + " throw new Error('Formatter observed changed diagnostic configuration');")
    private static native void requireOriginalDiagnosticPolicy();

    @JSBody(params = "id", script = "var node = document.getElementById(id);"
            + " if (!node) throw new Error('Missing inspection target'); return getComputedStyle(node).width;")
    private static native String measure(String id);
}
