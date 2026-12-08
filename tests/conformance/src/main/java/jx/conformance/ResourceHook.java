package jx.conformance;

import java.util.Objects;
import java.util.function.Consumer;
import jx.Dependencies;
import jx.Hooks;
import jx.Promise;
import jx.ReducerState;
import jx.Ref;
import jx.State;
import jx.conformance.ResourceTasks.Operation;
import jx.conformance.ResourceTasks.Outcome;
import jx.conformance.ResourceTasks.Owner;
import jx.conformance.ResourceTasks.Receipt;

/** Composes stable state slots before use and commit-owned resources after its resolved record. */
public final class ResourceHook {
    public record Quote(String text, int width) { public Quote { Objects.requireNonNull(text); } }
    public record Editor(String name, String id, Receipt receipt, Quote view, String geometry,
                         Runnable increment, Runnable add) {}
    private ResourceHook() {}
    public static Editor useReceipt(String name, Operation operation, Promise<Outcome> promise,
                                    Owner owner, InteractionStore source) {
        InteractionStore.Snapshot snapshot = Hooks.useSyncExternalStore(source);
        State<Integer> count = Hooks.useState(0);
        ReducerState<Integer, Integer> total = Hooks.useReducer(Math::addExact, 0);
        Receipt receipt = Hooks.use(promise).receipt();
        if (receipt.request() != operation.request() || receipt.slot() != operation.slot())
            throw new IllegalStateException("Mismatched resource receipt");
        Quote view = Hooks.useMemo(() -> new Quote(receipt.request() + "/" + receipt.slot().label() + "/"
                + receipt.label() + ":" + receipt.delta() + "|" + receipt.amount() + "|" + count.value() + "|"
                + total.value() + "|" + snapshot.value() + "@" + snapshot.revision(),
                receipt.width() + count.value() + total.value() + snapshot.value()),
                Dependencies.of(receipt, count.value(), total.value(), snapshot));
        Consumer<String> callback = Hooks.useCallback(message -> Bench.log("resource notify " + name + " " + view.text() + "|" + message),
                Dependencies.of(name, view));
        Hooks.useEffect(() -> {
            Bench.log("resource observe " + name + " " + view.text());
            Runnable close = source.observe(callback);
            return () -> { close.run(); Bench.log("resource unobserve " + name + " " + view.text()); };
        }, Dependencies.of(name, source, view, callback));
        String id = Hooks.useId();
        State<String> geometry = Hooks.useState("unmeasured");
        Ref<String> committed = Hooks.useRef(null);
        Hooks.useInsertionEffect(() -> {
            InsertionStyles.Sheet sheet = InsertionStyles.install(id, "resource-" + name,
                    new InsertionStyles.Rule(view.width(), "rgb(10, 20, 30)"));
            Bench.log("resource insert " + name + " " + view.text());
            return () -> { sheet.close(); Bench.log("resource remove " + name + " " + view.text()); };
        }, Dependencies.of(id, name, view));
        Hooks.useLayoutEffect(() -> {
            geometry.set(InsertionStyles.computed(id)); committed.set(view.text());
            Bench.log("resource layout " + name + " " + view.text());
            return () -> Bench.log("resource unlayout " + name + " " + view.text());
        }, Dependencies.of(id, name, view));
        Hooks.useDebugValue(committed, value -> "resource/" + name + "=" + value.current());
        Hooks.useEffect(() -> { owner.finish(operation); return null; }, Dependencies.of(owner, operation));
        return new Editor(name, id, receipt, view, geometry.value(),
                () -> count.update(previous -> previous + 1), () -> total.dispatch().accept(3));
    }
}
