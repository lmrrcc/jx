package jx.conformance;

import java.util.Objects;
import java.util.function.Supplier;
import jx.Context;
import jx.Dependencies;
import jx.DomRef;
import jx.Hooks;
import jx.ReducerState;
import jx.Ref;
import jx.State;
import jx.conformance.InsertionStyles.Rule;
import jx.conformance.InsertionStyles.Sheet;

/** Each call owns its stylesheet and local queues; no resource is created during rendering. */
public final class InsertedEditorHook {
    public record Environment(InteractionStore store, CommitSignals signals, int step, String color) {}
    public record Editor(State<Integer> draft, int count, String id, DomRef input, int width,
                         Runnable queueState, Runnable queueReducer, Runnable inspect) {}
    public static final Context<Environment> ENVIRONMENT = Hooks.createContext(null);

    private InsertedEditorHook() {}

    public static Editor useEditor(String name, String label, int bias) {
        Environment environment = Objects.requireNonNull(Hooks.useContext(ENVIRONMENT));
        InteractionStore.Snapshot snapshot = Hooks.useSyncExternalStore(environment.store());
        State<Integer> draft = Hooks.useState(0);
        ReducerState<Integer, Integer> count = Hooks.useReducer(Integer::sum, 0);
        String id = Hooks.useId();
        DomRef input = Hooks.useDomRef();
        Ref<Sheet> installed = Hooks.useRef(null);
        int width = 20 + environment.step() * snapshot.value() + bias + draft.value() + count.value();
        Rule rule = Hooks.useMemo(() -> new Rule(width, environment.color()),
                Dependencies.of(width, environment.color()));
        Supplier<Sheet> factory = Hooks.useCallback(() -> InsertionStyles.install(id, name, rule),
                Dependencies.of(id, name, rule));
        Runnable diagnostic = Hooks.useEffectEvent(() ->
                Bench.log("diagnostic " + name + " " + label + " " + rule.width()));
        Supplier<String> measure = Hooks.useCallback(() -> rule.width() + " " + InsertionStyles.computed(id),
                Dependencies.of(rule, id));
        Runnable notification = Hooks.useEffectEvent(() ->
                Bench.log("layout notice " + name + " " + label + " " + measure.get()));

        // Deliberately declared before insertion: the commit phases, not hook order,
        // must make the rule available to layout.
        Hooks.useLayoutEffect(() -> {
            Bench.log("layout " + name + " " + measure.get()
                    + " draft=" + input.current().value());
            return () -> Bench.log("layout cleanup " + name + " " + rule.width());
        }, Dependencies.of(measure));
        Hooks.useLayoutEffect(() -> environment.signals().subscribe(() -> notification.run()),
                Dependencies.of(environment.signals()));
        Hooks.useEffect(() -> {
            Bench.log("passive " + name + " " + rule.width() + " " + InsertionStyles.computed(id));
            return () -> Bench.log("passive cleanup " + name + " " + rule.width());
        }, Dependencies.of(rule));
        Hooks.useEffect(() -> environment.store().observe(message ->
                Bench.log("notice " + name + " " + message + " " + InsertionStyles.computed(id))),
                Dependencies.of(environment.store(), id, name));
        Hooks.useInsertionEffect(() -> {
            Sheet sheet = factory.get();
            installed.set(sheet);
            Bench.log("insert " + name + " " + rule.width());
            diagnostic.run();
            return () -> {
                sheet.close();
                if (installed.current() == sheet) installed.set(null);
                Bench.log("remove " + name + " " + rule.width());
            };
        }, Dependencies.of(factory));

        Runnable queueState = () -> {
            draft.update(previous -> previous + 1);
            draft.update(previous -> previous + 1);
            Bench.log("queued state " + name + " " + draft.value());
        };
        Runnable queueReducer = () -> {
            count.dispatch().accept(environment.step());
            count.dispatch().accept(environment.step());
            Bench.log("queued reducer " + name + " " + count.value());
        };
        Runnable inspect = () -> Bench.log("handle " + name + " "
                + (installed.current() != null && installed.current().connected())
                + " " + InsertionStyles.computed(id));
        return new Editor(draft, count.value(), id, input, width, queueState, queueReducer, inspect);
    }
}
