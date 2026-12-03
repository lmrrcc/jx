package jx.conformance;

import java.util.Objects;
import java.util.function.Consumer;
import jx.Context;
import jx.Dependencies;
import jx.DomRef;
import jx.Hooks;
import jx.ReducerState;
import jx.Ref;
import jx.State;

/** A page-local custom hook. Each invocation owns its state, refs and subscriptions. */
public final class ComposedEditorHook {
    public record Environment(InteractionStore store, int step) {}
    public record Quote(String value) {}
    public record Editor(State<String> draft, int count, String id, DomRef input,
                         String quote, String receipt, int notices, Runnable advance) {}
    public static final Context<Environment> ENVIRONMENT = Hooks.createContext(null);

    private ComposedEditorHook() {}

    public static Editor useEditor(String name, String label) {
        Environment environment = Objects.requireNonNull(Hooks.useContext(ENVIRONMENT));
        InteractionStore.Snapshot snapshot = Hooks.useSyncExternalStore(environment.store());
        State<String> draft = Hooks.useState("");
        ReducerState<Integer, Integer> count = Hooks.useReducer(Integer::sum, 0);
        Ref<Integer> notices = Hooks.useRef(0);
        State<String> receipt = Hooks.useState("none");
        String id = Hooks.useId();
        DomRef input = Hooks.useDomRef();
        int delta = environment.step() * snapshot.value();
        Runnable advance = Hooks.useCallback(() -> {
            count.dispatch().accept(delta);
            draft.update(previous -> previous + "!");
        }, Dependencies.of(delta));
        Quote quote = Hooks.useMemo(() -> new Quote(label + "|" + environment.step() + "|"
                + snapshot.value() + "|" + count.value() + "|" + draft.value()),
                Dependencies.of(label, environment.step(), snapshot, count.value(), draft.value()));
        Consumer<String> notice = Hooks.useEffectEvent(message -> {
            notices.set(notices.current() + 1);
            receipt.set(quote.value() + "|notice=" + notices.current());
            Bench.log("notice " + name + " " + message + " " + quote.value());
        });
        Hooks.useEffect(() -> environment.store().observe(message -> notice.accept(message)),
                Dependencies.of(environment.store()));
        Hooks.useEffect(() -> {
            Bench.log("callback setup " + name + " " + delta);
            return () -> Bench.log("callback cleanup " + name + " " + delta);
        }, Dependencies.of(advance));
        Hooks.useLayoutEffect(() -> {
            Bench.log("layout setup " + name + " " + quote.value() + " dom=" + input.current().value());
            return () -> Bench.log("layout cleanup " + name + " " + quote.value());
        }, Dependencies.of(quote));
        Hooks.useEffect(() -> {
            Bench.log("passive setup " + name + " " + quote.value());
            return () -> Bench.log("passive cleanup " + name + " " + quote.value());
        }, Dependencies.of(quote));
        return new Editor(draft, count.value(), id, input, quote.value(), receipt.value(), notices.current(), advance);
    }
}
