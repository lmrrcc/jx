package jx.conformance;

import static jx.Async.await;

import java.util.Objects;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import jx.ActionState;
import jx.Async;
import jx.Context;
import jx.Dependencies;
import jx.FormData;
import jx.Hooks;
import jx.Promise;
import jx.ReducerState;
import jx.Ref;
import jx.State;
import jx.conformance.QueueTasks.Operation;
import jx.conformance.QueueTasks.Outcome;
import jx.conformance.QueueTasks.Owner;
import jx.conformance.QueueTasks.Request;

/** Composed action queue consumer with immutable submissions and committed receipt resources. */
public final class ActionHook {
    public record Policy(String name, int delta) {
        public Policy {
            Objects.requireNonNull(name);
            if (name.isBlank() || delta < 1 || delta > 9) throw new IllegalArgumentException("Invalid action policy");
        }
    }
    private record Amount(String text, int value, boolean valid) {
        static Amount capture(String text) {
            Objects.requireNonNull(text, "Missing action amount");
            if (text.length() > 3) throw new IllegalArgumentException("Action amount exceeds fixture bound");
            if (!text.matches("-?[0-9]{1,2}")) return new Amount("invalid", 0, false);
            int value = Integer.parseInt(text);
            return new Amount(text, value, value >= 0 && value <= 20);
        }
    }
    public record Result(int total, String receipt, boolean valid) {
        public Result {
            Objects.requireNonNull(receipt);
            if (total < 0) throw new IllegalArgumentException("Negative confirmed action total");
        }
        String text() { return total + "|" + receipt + "|" + (valid ? "valid" : "invalid"); }
    }
    public record Receipt(Result result) {
        public Receipt { Objects.requireNonNull(result); }
        public int width() { return 20 + result.total() + (result.valid() ? 0 : 7); }
        public String text() { return result.text(); }
    }
    public record Editor(String name, String id, String draft, int count, String current,
                         ActionState<Result> action, Receipt receipt, String geometry, boolean ready,
                         Consumer<String> edit, Runnable reduce, Runnable export) {}

    private static final Result INITIAL = new Result(0, "initial", true);
    public static final Context<Policy> POLICY = Hooks.createContext(new Policy("default", 1));
    private ActionHook() {}

    public static Editor useQueue(String name, int initial, QueueTasks tasks, InteractionStore source) {
        Policy policy = Hooks.useContext(POLICY);
        State<String> draft = Hooks.useState(Integer.toString(initial));
        ReducerState<Integer, Integer> count = Hooks.useReducer(Math::addExact, initial * 2);
        InteractionStore.Snapshot snapshot = Hooks.useSyncExternalStore(source);
        Owner owner = Hooks.useMemo(() -> tasks.owner(name), Dependencies.of(tasks, name));
        State<Boolean> ready = Hooks.useState(false);
        Hooks.useEffect(() -> {
            owner.activate(); ready.set(true);
            return owner::dispose;
        }, Dependencies.of(owner));
        BiFunction<Result, FormData, Promise<Result>> submit = Hooks.useCallback((previous, data) -> {
            Request request = Request.valueOf(Objects.requireNonNull(data.get("request"), "Missing queue request"));
            if (!owner.active()) {
                Bench.log("action ignored " + name + " " + request);
                return Promise.resolved(previous);
            }
            Amount amount = Amount.capture(data.get("amount"));
            String receipt = request + "/" + policy.name() + ":" + policy.delta() + "|" + amount.text()
                    + ":" + count.value() + "|" + snapshot.value() + "@" + snapshot.revision();
            Bench.log("action begin " + name + " previous=" + previous.total() + " " + receipt);
            Operation operation = owner.begin(request);
            return Async.run(() -> {
                try {
                    Outcome outcome = await(operation.consumer());
                    if (outcome.cancelled() || !owner.owns(operation)) {
                        Bench.log("action cancelled " + name + " " + request);
                        return previous;
                    }
                    int total = amount.valid() ? Math.addExact(previous.total(), Math.addExact(amount.value(),
                            Math.addExact(policy.delta(), Math.addExact(count.value(), snapshot.value())))) : previous.total();
                    Result next = new Result(total, receipt, amount.valid());
                    Bench.log("action finish " + name + " " + next.text());
                    return next;
                } finally { owner.finish(operation); }
            });
        }, Dependencies.of(owner, name, policy, count.value(), snapshot));
        ActionState<Result> action = Hooks.useActionStateAsync(submit, INITIAL);
        Receipt receipt = Hooks.useMemo(() -> new Receipt(action.state()), Dependencies.of(action.state()));
        String id = Hooks.useId();
        State<String> geometry = Hooks.useState("unmeasured");
        Ref<String> committed = Hooks.useRef(null);
        Hooks.useDebugValue(committed, current -> {
            Bench.log("action format " + name);
            return "action/" + name + "=" + (current.current() == null ? "uncommitted" : current.current());
        });
        Consumer<String> receive = Hooks.useEffectEvent(message -> Bench.log("action notify " + name + " " + action.pending() + "|" + receipt.text() + "|" + message));
        Hooks.useEffect(() -> source.observe(receive), Dependencies.of(owner, source));
        Hooks.useEffect(() -> {
            Bench.log("action observe " + name + " " + action.pending() + "|" + receipt.text());
            Runnable close = source.observe(message -> Bench.log("action status " + name + " " + action.pending() + "|" + receipt.text() + "|" + message));
            return () -> { close.run(); Bench.log("action unobserve " + name + " " + action.pending() + "|" + receipt.text()); };
        }, Dependencies.of(owner, source, receipt, action.pending()));
        Runnable export = Hooks.useCallback(() -> Bench.log("action export " + name + " " + receipt.text()),
                Dependencies.of(name, receipt));
        Hooks.useInsertionEffect(() -> {
            InsertionStyles.Sheet sheet = InsertionStyles.install(id, "action-" + name,
                    new InsertionStyles.Rule(receipt.width(), "rgb(10, 20, 30)"));
            Bench.log("action insert " + name + " " + receipt.text());
            return () -> { sheet.close(); Bench.log("action remove " + name + " " + receipt.text()); };
        }, Dependencies.of(id, name, receipt));
        Hooks.useLayoutEffect(() -> {
            geometry.set(InsertionStyles.computed(id));
            Bench.log("action measure " + name + " " + receipt.text());
            return () -> Bench.log("action unmeasure " + name);
        }, Dependencies.of(id, name, receipt));
        Hooks.useLayoutEffect(() -> {
            committed.set(action.pending() + "|" + receipt.text());
            return null;
        }, Dependencies.of(action.pending(), receipt));
        return new Editor(name, id, draft.value(), count.value(), policy.name() + ":" + policy.delta()
                + "|" + snapshot.value() + "@" + snapshot.revision(), action, receipt, geometry.value(), ready.value(),
                text -> {
                    if (Objects.requireNonNull(text).length() > 3) throw new IllegalArgumentException("Draft exceeds fixture bound");
                    draft.set(text);
                }, () -> count.dispatch().accept(3), export);
    }
}
