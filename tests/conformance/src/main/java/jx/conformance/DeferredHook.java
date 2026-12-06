package jx.conformance;

import java.util.Objects;
import java.util.function.Consumer;
import jx.Context;
import jx.Dependencies;
import jx.Hooks;
import jx.ReducerState;
import jx.Ref;
import jx.State;
import jx.conformance.SnapshotTasks.Operation;
import jx.conformance.SnapshotTasks.Outcome;
import jx.conformance.SnapshotTasks.Owner;
import jx.conformance.SnapshotTasks.Request;

/** Urgent inputs and deferred immutable previews have distinct commit ownership. */
public final class DeferredHook {
    public record Policy(String name, int delta) {
        public Policy {
            Objects.requireNonNull(name);
            if (name.isBlank() || delta < 1 || delta > 9) throw new IllegalArgumentException("Invalid deferred policy");
        }
    }
    private record Gate(Request request, Operation operation) {
        Gate {
            if ((request == null) != (operation == null)) throw new IllegalArgumentException("Incomplete deferred gate");
        }
        String text() { return request == null ? "initial" : request.name(); }
    }
    private record Selection(Gate gate, Policy policy, int value, int count, InteractionStore.Snapshot snapshot) {
        Selection { Objects.requireNonNull(gate); Objects.requireNonNull(policy); Objects.requireNonNull(snapshot); }
        String text() {
            return gate.text() + "/" + policy.name() + ":" + policy.delta() + "|" + value + ":" + count
                    + "|" + snapshot.value() + "@" + snapshot.revision();
        }
        int width() { return 20 + value + count + snapshot.value() + policy.delta(); }
    }
    private record Debug(String current, String preview) { String text() { return current + " => " + preview; } }
    public record Editor(String name, String id, int value, int count, String current, String preview,
                         int width, String geometry, boolean stale, boolean ready,
                         Runnable edit, Runnable reduce, Runnable action, Consumer<Request> start) {}

    public static final Context<Policy> POLICY = Hooks.createContext(new Policy("default", 1));
    private DeferredHook() {}

    public static Editor usePreview(String name, int initial, SnapshotTasks tasks, InteractionStore source) {
        Policy policy = Hooks.useContext(POLICY);
        State<Integer> value = Hooks.useState(initial);
        ReducerState<Integer, Integer> count = Hooks.useReducer(Integer::sum, initial * 2);
        InteractionStore.Snapshot snapshot = Hooks.useSyncExternalStore(source);
        State<Gate> gate = Hooks.useStateLazy(() -> new Gate(null, null));
        Owner lifetime = Hooks.useMemo(() -> tasks.owner(name), Dependencies.of(tasks, name));
        State<Boolean> ready = Hooks.useState(false);
        Hooks.useEffect(() -> {
            lifetime.activate(); ready.set(true);
            return lifetime::dispose;
        }, Dependencies.of(lifetime));
        Selection selected = Hooks.useMemo(() -> new Selection(gate.value(), policy, value.value(), count.value(), snapshot),
                Dependencies.of(gate.value(), policy, value.value(), count.value(), snapshot));
        Selection deferred = Hooks.useDeferredValue(selected);
        Ref<Debug> committed = Hooks.useRef(null);
        Hooks.useDebugValue(committed, current -> {
            Bench.log("deferred format " + name);
            return "deferred/" + name + "=" + (current.current() == null ? "uncommitted" : current.current().text());
        });
        if (deferred.gate().operation() != null) {
            Outcome outcome = Hooks.use(deferred.gate().operation().consumer());
            if (outcome.request() != deferred.gate().request()) throw new IllegalStateException("Mismatched deferred result");
        }
        String id = Hooks.useId();
        State<String> geometry = Hooks.useState("unmeasured");
        Runnable action = Hooks.useCallback(() -> Bench.log("deferred action " + name + " " + deferred.text()),
                Dependencies.of(name, deferred));
        Consumer<String> receive = Hooks.useEffectEvent(message -> Bench.log("deferred notify " + name + " " + selected.text() + " => " + deferred.text() + "|" + message));
        Hooks.useEffect(() -> source.observe(receive), Dependencies.of(lifetime, source));
        Hooks.useEffect(() -> {
            if (deferred.gate().operation() != null) lifetime.finish(deferred.gate().operation());
            Bench.log("deferred commit " + name + " " + deferred.text());
            return () -> Bench.log("deferred uncommit " + name + " " + deferred.text());
        }, Dependencies.of(lifetime, deferred));
        Hooks.useInsertionEffect(() -> {
            InsertionStyles.Sheet sheet = InsertionStyles.install(id, "deferred-" + name,
                    new InsertionStyles.Rule(deferred.width(), "rgb(10, 20, 30)"));
            Bench.log("deferred insert " + name + " " + deferred.text());
            return () -> { sheet.close(); Bench.log("deferred remove " + name + " " + deferred.text()); };
        }, Dependencies.of(id, name, deferred));
        Hooks.useLayoutEffect(() -> {
            geometry.set(InsertionStyles.computed(id));
            committed.set(new Debug(selected.text(), deferred.text()));
            Bench.log("deferred layout " + name + " " + selected.text() + " => " + deferred.text());
            return () -> Bench.log("deferred unlayout " + name);
        }, Dependencies.of(id, name, selected, deferred));
        return new Editor(name, id, value.value(), count.value(), selected.text(), deferred.text(), deferred.width(),
                geometry.value(), selected != deferred, ready.value(), () -> value.update(previous -> previous + 1),
                () -> count.dispatch().accept(3), action, request -> {
                    Operation operation = lifetime.begin(request);
                    gate.set(new Gate(request, operation));
                });
    }
}
