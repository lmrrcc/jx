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
import jx.conformance.SnapshotTasks.Request;

/** Declares composed resources before a controlled read; native React owns their commitment. */
public final class SuspenseHook {
    public record Policy(String name, int delta) {
        public Policy {
            Objects.requireNonNull(name);
            if (name.isBlank() || delta < 1 || delta > 9) throw new IllegalArgumentException("Invalid suspended policy");
        }
    }
    public record Selection(Request request, Policy policy, String amount, Operation operation) {
        public Selection {
            Objects.requireNonNull(request); Objects.requireNonNull(policy); Objects.requireNonNull(operation);
            if (!Objects.requireNonNull(amount).matches("[0-9]{1,2}") || Integer.parseInt(amount) > 20)
                throw new IllegalArgumentException("Invalid suspended amount");
        }
    }
    public record Quote(String text, int width) {
        public Quote { Objects.requireNonNull(text); }
    }
    public record Editor(String name, String id, Quote quote, String geometry, Runnable increment) {}
    public static final Context<Policy> POLICY = Hooks.createContext(new Policy("default", 1));
    private SuspenseHook() {}

    public static Editor useCommitted(String name, Selection selection, InteractionStore source) {
        Policy policy = Hooks.useContext(POLICY);
        ReducerState<Integer, Integer> count = Hooks.useReducer(Math::addExact, 0);
        InteractionStore.Snapshot snapshot = Hooks.useSyncExternalStore(source);
        Quote quote = Hooks.useMemo(() -> new Quote(selection.request() + "/" + policy.name() + ":" + policy.delta()
                + "|" + selection.amount() + "|" + count.value() + "|" + snapshot.value() + "@" + snapshot.revision(),
                20 + policy.delta() + Integer.parseInt(selection.amount()) + count.value() + snapshot.value()),
                Dependencies.of(selection, policy, count.value(), snapshot));
        Consumer<String> callback = Hooks.useCallback(message -> Bench.log("suspended notify " + name + " " + quote.text() + "|" + message),
                Dependencies.of(name, quote));
        Hooks.useEffect(() -> {
            Bench.log("suspended observe " + name + " " + quote.text());
            Runnable close = source.observe(callback);
            return () -> { close.run(); Bench.log("suspended unobserve " + name + " " + quote.text()); };
        }, Dependencies.of(name, source, quote, callback));
        String id = Hooks.useId();
        State<String> geometry = Hooks.useState("unmeasured");
        Ref<String> committed = Hooks.useRef(null);
        Hooks.useInsertionEffect(() -> {
            InsertionStyles.Sheet sheet = InsertionStyles.install(id, "suspended-" + name,
                    new InsertionStyles.Rule(quote.width(), "rgb(10, 20, 30)"));
            Bench.log("suspended insert " + name + " " + quote.text());
            return () -> { sheet.close(); Bench.log("suspended remove " + name + " " + quote.text()); };
        }, Dependencies.of(id, name, quote));
        Hooks.useLayoutEffect(() -> {
            geometry.set(InsertionStyles.computed(id)); committed.set(quote.text());
            Bench.log("suspended layout " + name + " " + quote.text());
            return () -> Bench.log("suspended unlayout " + name + " " + quote.text());
        }, Dependencies.of(id, name, quote));
        Hooks.useDebugValue(committed, value -> "suspended/" + name + "=" + value.current());
        return new Editor(name, id, quote, geometry.value(), () -> count.dispatch().accept(1));
    }
}
