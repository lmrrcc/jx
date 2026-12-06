package jx.conformance;

import java.util.Objects;
import java.util.function.Consumer;
import jx.Async;
import jx.Context;
import jx.Dependencies;
import jx.Hooks;
import jx.ReducerState;
import jx.State;
import jx.conformance.SnapshotTasks.Operation;
import jx.conformance.SnapshotTasks.Outcome;
import jx.conformance.SnapshotTasks.Owner;
import jx.conformance.SnapshotTasks.Request;
import jx.conformance.SnapshotTasks.RequestFailure;
import org.teavm.jso.JSBody;

/** Real async continuations capture immutable inputs but update each current mounted owner. */
public final class AsyncSnapshotHook {
    public record Policy(String name, int delta) {
        public Policy {
            Objects.requireNonNull(name);
            if (name.isBlank() || delta < 1 || delta > 9) throw new IllegalArgumentException("Invalid snapshot policy");
        }
    }
    public record Derived(String text, int width) {}
    private record Captured(String name, int value, int count, Policy policy,
                            InteractionStore.Snapshot snapshot, Derived quote) {
        String text() {
            return name + "|" + value + ":" + count + "|" + policy.name() + ":" + policy.delta()
                    + "|" + snapshot.value() + "@" + snapshot.revision() + "|" + quote.text();
        }
    }
    public record Editor(String name, String id, int value, int count, String policy,
                         String snapshot, Derived quote, String geometry, String pending,
                         String receipt, String notification, boolean ready, Runnable edit,
                         Runnable reduce, Consumer<Request> start) {}

    public static final Context<Policy> POLICY = Hooks.createContext(new Policy("default", 1));
    private AsyncSnapshotHook() {}

    public static Editor useCaptured(String name, int initial, SnapshotTasks tasks, InteractionStore source) {
        Policy policy = Hooks.useContext(POLICY);
        State<Integer> value = Hooks.useState(initial);
        ReducerState<Integer, Integer> count = Hooks.useReducer(Integer::sum, initial * 2);
        InteractionStore.Snapshot snapshot = Hooks.useSyncExternalStore(source);
        Derived quote = Hooks.useMemo(() -> {
            String text = policy.name() + ":" + value.value() + ":" + count.value()
                    + ":" + snapshot.value() + "@" + snapshot.revision();
            Bench.log("snapshot derive " + name + " " + text);
            return new Derived(text, 20 + value.value() + count.value() + snapshot.value() + policy.delta());
        }, Dependencies.of(value.value(), count.value(), policy, snapshot));
        Owner lifetime = Hooks.useMemo(() -> tasks.owner(name), Dependencies.of(tasks, name));
        State<Boolean> ready = Hooks.useState(false);
        State<String> pending = Hooks.useState("idle");
        State<String> receipt = Hooks.useState("none");
        State<String> notification = Hooks.useState("none");
        State<String> geometry = Hooks.useState("unmeasured");
        String id = Hooks.useId();

        Consumer<String> receive = Hooks.useEffectEvent(message -> {
            if (message.startsWith(name + "|")) {
                String observed = message + "|current=" + policy.name() + ":" + policy.delta();
                notification.set(observed);
                Bench.log("snapshot notify " + observed);
            }
        });
        Hooks.useEffect(() -> {
            lifetime.activate();
            Runnable stop = source.observe(receive);
            ready.set(true);
            return () -> { stop.run(); lifetime.dispose(); };
        }, Dependencies.of(lifetime, source));

        Consumer<Request> start = Hooks.useCallback(request -> {
            Captured captured = new Captured(name, value.value(), count.value(), policy, snapshot, quote);
            Operation operation = lifetime.begin(request);
            pending.set("waiting " + request);
            Async.run(() -> {
                try {
                    Outcome outcome = Async.await(operation.consumer());
                    if (outcome.request() != request) throw new IllegalStateException("Mismatched snapshot result");
                    if (!outcome.cancelled() && lifetime.owns(operation)) {
                        // Read the original render handles after the await as well:
                        // they must still expose that render's immutable snapshots.
                        String text = new Captured(name, value.value(), count.value(), policy, snapshot, quote).text();
                        value.update(current -> current + captured.policy().delta());
                        count.dispatch().accept(captured.value());
                        source.increment();
                        receipt.set(text);
                        source.notifyObservers(text);
                        Bench.log("snapshot publish " + request + " " + text);
                        lifetime.finish(operation);
                        pending.set("idle");
                    } else {
                        Bench.log("snapshot cancelled " + name + " " + request);
                    }
                } catch (RequestFailure failure) {
                    if (lifetime.owns(operation)) {
                        receipt.set("failed " + failure.getMessage());
                        pending.set("idle");
                        lifetime.finish(operation);
                        Bench.log("snapshot failure " + name + " " + request);
                    }
                }
            }).whenSettled(ignored -> {}, failure -> {
                throw new AssertionError("Unexpected async snapshot failure", failure);
            });
        }, Dependencies.of(value.value(), count.value(), policy, snapshot, quote, lifetime, source));

        Hooks.useInsertionEffect(() -> {
            InsertionStyles.Sheet sheet = InsertionStyles.install(id, "snapshot-" + name,
                    new InsertionStyles.Rule(quote.width(), "rgb(10, 20, 30)"));
            Bench.log("snapshot insert " + name + " " + quote.width());
            return () -> { sheet.close(); Bench.log("snapshot remove " + name + " " + quote.width()); };
        }, Dependencies.of(id, name, quote));
        Hooks.useLayoutEffect(() -> {
            String width = measure(id);
            geometry.set(width);
            Bench.log("snapshot layout " + name + " " + width);
            return () -> Bench.log("snapshot unlayout " + name + " " + width);
        }, Dependencies.of(id, name, quote));
        Hooks.useDebugValue(receipt.value(), current -> {
            Bench.log("snapshot format " + name);
            return "async/" + name + "=" + current;
        });
        return new Editor(name, id, value.value(), count.value(), policy.name() + ":" + policy.delta(),
                snapshot.value() + "@" + snapshot.revision(), quote, geometry.value(), pending.value(),
                receipt.value(), notification.value(), ready.value(),
                () -> value.update(previous -> previous + 1), () -> count.dispatch().accept(3), start);
    }

    @JSBody(params = "id", script = "var node = document.getElementById(id);"
            + " if (!node) throw new Error('Missing async snapshot target'); return getComputedStyle(node).width;")
    private static native String measure(String id);
}
