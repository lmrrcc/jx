package jx.conformance;

import static jx.Async.await;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import jx.Async;
import jx.Context;
import jx.Dependencies;
import jx.Hooks;
import jx.ReducerState;
import jx.Ref;
import jx.State;
import jx.TransitionState;
import jx.conformance.OptimisticTasks.Operation;
import jx.conformance.OptimisticTasks.Outcome;
import jx.conformance.OptimisticTasks.Owner;
import jx.conformance.OptimisticTasks.Request;
import jx.conformance.OptimisticTasks.RequestFailure;

/** Four independently owned optimistic projections over current immutable authoritative inputs. */
public final class OptimisticHook {
    public record Policy(String name, int base, int delta) {
        public Policy {
            Objects.requireNonNull(name);
            if (name.isBlank() || base < 0 || base > 100 || delta < 1 || delta > 9)
                throw new IllegalArgumentException("Invalid optimistic policy");
        }
    }
    public record Receipt(Request request, int amount) {
        public Receipt {
            Objects.requireNonNull(request);
            if (amount < 1 || amount > 29) throw new IllegalArgumentException("Invalid optimistic receipt");
        }
        public String text() { return request + ":" + amount; }
    }
    public record Projection(int total, List<Receipt> items) {
        public Projection { items = List.copyOf(items); }
        public boolean contains(Request request) { return items.stream().anyMatch(item -> item.request() == request); }
        public String itemsText() { return OptimisticHook.text(items); }
        public String text() { return total + "|" + itemsText(); }
        public Projection append(Receipt receipt) {
            if (contains(receipt.request())) return this;
            return new Projection(Math.addExact(total, receipt.amount()), appendMissing(items, receipt));
        }
    }
    public record Derived(int total, List<Receipt> rows, String items, String confirmedItems) {
        public Derived { rows = List.copyOf(rows); Objects.requireNonNull(items); Objects.requireNonNull(confirmedItems); }
        public int width() { return 20 + total; }
        public String text() { return total + "|" + items; }
        public String target() { return rows.isEmpty() ? "base" : rows.getLast().request().name(); }
    }
    public record Editor(String name, String id, String draft, int count, int confirmed, Projection base,
                         Derived view, boolean pending, boolean ready, String diagnostic, String failure,
                         String geometry, Consumer<String> edit, Runnable confirm, Runnable reduce,
                         BiConsumer<Request, String> execute, Runnable export) {}
    public static final Context<Policy> POLICY = Hooks.createContext(new Policy("default", 0, 1));
    private OptimisticHook() {}

    private static String text(List<Receipt> items) {
        return items.stream().map(Receipt::text).collect(Collectors.joining(","));
    }
    private static List<Receipt> appendMissing(List<Receipt> previous, Receipt receipt) {
        if (previous.stream().anyMatch(item -> item.request() == receipt.request())) return previous;
        List<Receipt> next = new ArrayList<>(previous); next.add(receipt); return List.copyOf(next);
    }

    public static Editor useProjection(String name, int initial, OptimisticTasks tasks, InteractionStore source) {
        Policy policy = Hooks.useContext(POLICY);
        State<String> draft = Hooks.useState(Integer.toString(initial));
        State<Integer> confirmed = Hooks.useState(initial);
        ReducerState<Integer, Integer> count = Hooks.useReducer(Math::addExact, initial * 2);
        State<List<Receipt>> receipts = Hooks.useState(List.of());
        State<String> failure = Hooks.useState("");
        Owner owner = Hooks.useMemo(() -> tasks.owner(name), Dependencies.of(tasks, name));
        State<Boolean> ready = Hooks.useState(false);
        Hooks.useEffect(() -> {
            owner.activate(); ready.set(true); return owner::dispose;
        }, Dependencies.of(owner));
        Projection base = Hooks.useMemo(() -> new Projection(policy.base() + confirmed.value() + count.value()
                + receipts.value().stream().mapToInt(Receipt::amount).sum(), receipts.value()),
                Dependencies.of(policy, confirmed.value(), count.value(), receipts.value()));
        ReducerState<Projection, Receipt> projection = Hooks.useOptimistic(base, Projection::append);
        TransitionState transition = Hooks.useTransition();
        String items = projection.value().itemsText(), confirmedItems = base.itemsText();
        Derived view = Hooks.useMemo(() -> new Derived(projection.value().total(), projection.value().items(), items, confirmedItems),
                Dependencies.of(projection.value().total(), items, confirmedItems));
        BiConsumer<Request, String> execute = Hooks.useCallback((request, amount) -> {
            Objects.requireNonNull(request); Objects.requireNonNull(amount);
            if (!amount.matches("[0-9]{1,2}") || Integer.parseInt(amount) > 20)
                throw new IllegalArgumentException("Invalid optimistic submission");
            Receipt receipt = new Receipt(request, Integer.parseInt(amount) + policy.delta());
            Bench.log("optimistic submit " + name + " " + request + "/" + policy.name() + ":" + policy.delta() + "|" + amount);
            transition.startAsync(() -> Async.run(() -> {
                Operation operation = owner.begin(request);
                projection.dispatch().accept(receipt);
                try {
                    Outcome outcome = await(operation.consumer());
                    if (outcome.cancelled() || !owner.owns(operation)) {
                        Bench.log("optimistic cancelled " + name + " " + request); return;
                    }
                    receipts.update(previous -> appendMissing(previous, receipt));
                    Bench.log("optimistic confirmed " + name + " " + request);
                } catch (RequestFailure rejected) {
                    if (request != Request.HANDLED) throw rejected;
                    if (owner.owns(operation)) failure.set(rejected.getMessage());
                    Bench.log("optimistic handled " + name + " " + request);
                } finally { owner.finish(operation); }
            }));
        }, Dependencies.of(owner, name, policy, transition.starter(), projection.dispatch()));
        String diagnostic = base.total() + "=>" + view.total() + "|" + transition.pending() + "|" + view.items();
        String id = Hooks.useId();
        State<String> geometry = Hooks.useState("unmeasured");
        String target = view.target(), targetId = id + "-" + target;
        String phase = target.equals("base") || base.contains(Request.valueOf(target)) ? "confirmed" : "provisional";
        Hooks.useInsertionEffect(() -> {
            InsertionStyles.Sheet sheet = InsertionStyles.install(targetId, "optimistic-" + name,
                    new InsertionStyles.Rule(view.width(), "rgb(10, 20, 30)"));
            Bench.log("optimistic insert " + name + " " + view.text());
            return () -> { sheet.close(); Bench.log("optimistic remove " + name + " " + view.text()); };
        }, Dependencies.of(name, targetId, view));
        Hooks.useLayoutEffect(() -> {
            String observed = target + "|" + phase + "|" + InsertionStyles.computed(targetId);
            geometry.set(observed); Bench.log("optimistic measure " + name + " " + observed);
            return () -> Bench.log("optimistic unmeasure " + name + " " + observed);
        }, Dependencies.of(name, targetId, target, phase, view));
        Ref<String> committed = Hooks.useRef(null);
        Hooks.useLayoutEffect(() -> { committed.set(diagnostic); return null; }, Dependencies.of(diagnostic));
        Hooks.useDebugValue(committed, current -> "optimistic/" + name + "=" + current.current());
        Consumer<String> receive = Hooks.useEffectEvent(message -> Bench.log("optimistic notify " + name + " " + diagnostic + "|" + message));
        Hooks.useEffect(() -> source.observe(receive), Dependencies.of(owner, source));
        Hooks.useEffect(() -> {
            Bench.log("optimistic observe " + name + " " + diagnostic);
            Runnable close = source.observe(message -> Bench.log("optimistic status " + name + " " + diagnostic + "|" + message));
            return () -> { close.run(); Bench.log("optimistic unobserve " + name + " " + diagnostic); };
        }, Dependencies.of(name, view, diagnostic, source));
        Runnable export = Hooks.useCallback(() -> Bench.log("optimistic export " + name + " " + view.text()), Dependencies.of(name, view));
        return new Editor(name, id, draft.value(), count.value(), confirmed.value(), base, view, transition.pending(),
                ready.value(), diagnostic, failure.value(), geometry.value(), value -> {
                    if (Objects.requireNonNull(value).length() > 2) throw new IllegalArgumentException("Draft exceeds fixture bound");
                    draft.set(value);
                }, () -> confirmed.update(previous -> previous + 5), () -> count.dispatch().accept(3), execute, export);
    }
}
