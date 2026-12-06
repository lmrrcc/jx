package jx.conformance;

import java.util.Objects;
import java.util.function.Consumer;
import jx.Async;
import jx.Context;
import jx.Dependencies;
import jx.Hooks;
import jx.Promise;
import jx.ReducerState;
import jx.Ref;
import jx.State;
import jx.TransitionState;
import jx.conformance.SnapshotTasks.Operation;
import jx.conformance.SnapshotTasks.Outcome;
import jx.conformance.SnapshotTasks.Owner;
import jx.conformance.SnapshotTasks.Request;
import jx.conformance.SnapshotTasks.RequestFailure;
import jx.react.React;
import org.teavm.jso.JSBody;

/** Controlled hook actions keep urgent ownership while native React coordinates pending commits. */
public final class TransitionHook {
    public record Policy(String name, int delta) {
        public Policy {
            Objects.requireNonNull(name);
            if (name.isBlank() || delta < 1 || delta > 9) throw new IllegalArgumentException("Invalid transition policy");
        }
    }
    public record Scene(String request, Policy policy) {
        public Scene { Objects.requireNonNull(request); Objects.requireNonNull(policy); }
        public String text() { return request + "/" + policy.name() + ":" + policy.delta(); }
    }
    public record Quote(String text, int width) {}
    private record Debug(boolean pending, String scene, String quote) {
        String text() { return pending + "|" + scene + "|" + quote; }
    }
    public record Editor(String name, String id, int value, int count, String policy,
                         String snapshot, Scene scene, Quote quote, String geometry,
                         boolean pending, String failure, boolean ready, Runnable edit,
                         Runnable reduce, Consumer<Request> start) {}

    public static final Context<Policy> POLICY = Hooks.createContext(new Policy("default", 1));
    public static final Context<Scene> SCENE = Hooks.createContext(new Scene("default", new Policy("default", 1)));
    private TransitionHook() {}

    public static Editor useSelected(String name, int initial, SnapshotTasks tasks, InteractionStore source) {
        Policy policy = Hooks.useContext(POLICY);
        State<Integer> value = Hooks.useState(initial);
        ReducerState<Integer, Integer> count = Hooks.useReducer(Integer::sum, initial * 2);
        State<Scene> scene = Hooks.useStateLazy(() -> new Scene("initial", policy));
        InteractionStore.Snapshot snapshot = Hooks.useSyncExternalStore(source);
        Quote quote = Hooks.useMemo(() -> {
            String text = scene.value().text() + "|" + value.value() + ":" + count.value()
                    + "|" + snapshot.value() + "@" + snapshot.revision();
            Bench.log("transition derive " + name + " " + text);
            return new Quote(text, 20 + value.value() + count.value() + snapshot.value() + scene.value().policy().delta());
        }, Dependencies.of(scene.value(), value.value(), count.value(), snapshot));
        Owner lifetime = Hooks.useMemo(() -> tasks.owner(name), Dependencies.of(tasks, name));
        State<Boolean> ready = Hooks.useState(false);
        State<String> failure = Hooks.useState("none");
        State<String> geometry = Hooks.useState("unmeasured");
        TransitionState transition = Hooks.useTransition();
        Ref<Debug> committed = Hooks.useRef(null);
        String id = Hooks.useId();

        Hooks.useEffect(() -> {
            lifetime.activate();
            ready.set(true);
            return lifetime::dispose;
        }, Dependencies.of(lifetime));
        Hooks.useEffect(() -> {
            String status = name + "|" + transition.pending() + "|" + scene.value().text();
            Bench.log("transition observe " + status);
            Runnable stop = source.observe(message -> Bench.log("transition observed " + status + "|" + message));
            return () -> { stop.run(); Bench.log("transition unobserve " + status); };
        }, Dependencies.of(lifetime, source, transition.pending(), scene.value()));

        Consumer<Request> start = Hooks.useCallback(request -> {
            Operation operation = lifetime.begin(request);
            Scene selected = new Scene(request.name(), policy);
            transition.startAsync(() -> {
                Promise<Void> completion = Async.run(() -> {
                    try {
                        Outcome outcome = Async.await(operation.consumer());
                        if (outcome.request() != request) throw new IllegalStateException("Mismatched transition result");
                        if (!outcome.cancelled() && lifetime.owns(operation)) {
                            React.startTransition(() -> { scene.set(selected); failure.set("none"); });
                            Bench.log("transition selected " + name + " " + selected.text());
                            lifetime.finish(operation);
                        } else Bench.log("transition cancelled " + name + " " + request);
                    } catch (RequestFailure rejected) {
                        if (lifetime.owns(operation)) {
                            React.startTransition(() -> failure.set("failed " + rejected.getMessage()));
                            Bench.log("transition failure " + name + " " + request);
                            lifetime.finish(operation);
                        }
                    }
                });
                return completion;
            });
        }, Dependencies.of(policy, lifetime, transition.starter()));

        Hooks.useInsertionEffect(() -> {
            InsertionStyles.Sheet sheet = InsertionStyles.install(id, "transition-" + name,
                    new InsertionStyles.Rule(quote.width(), "rgb(10, 20, 30)"));
            Bench.log("transition insert " + name + " " + quote.text());
            return () -> { sheet.close(); Bench.log("transition remove " + name + " " + quote.text()); };
        }, Dependencies.of(id, name, quote));
        Hooks.useLayoutEffect(() -> {
            String observed = measure(id) + "|" + transition.pending();
            geometry.set(observed);
            committed.set(new Debug(transition.pending(), scene.value().text(), quote.text()));
            Bench.log("transition layout " + name + " " + observed);
            return () -> Bench.log("transition unlayout " + name + " " + observed);
        }, Dependencies.of(id, name, quote, transition.pending()));
        Hooks.useDebugValue(committed, current -> {
            Bench.log("transition format " + name);
            return "transition/" + name + "=" + (current.current() == null ? "uncommitted" : current.current().text());
        });
        return new Editor(name, id, value.value(), count.value(), policy.name() + ":" + policy.delta(),
                snapshot.value() + "@" + snapshot.revision(), scene.value(), quote, geometry.value(),
                transition.pending(), failure.value(), ready.value(),
                () -> value.update(previous -> previous + 1), () -> count.dispatch().accept(3), start);
    }

    @JSBody(params = "id", script = "var node = document.getElementById(id);"
            + " if (!node) throw new Error('Missing transition target'); return getComputedStyle(node).width;")
    private static native String measure(String id);
}
