package jx.conformance;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import jx.Promise;

/** Page-owned, bounded resource transports with independently disposable local consumers. */
public final class ResourceTasks {
    public enum Request { FIRST, PEER, OLD, SELECTED, AFTER_STYLE, REMOVED, FRESH, FAILED, RECOVER }
    public enum Slot {
        FIRST("first"), SECOND("second");
        private final String label;
        Slot(String label) { this.label = label; }
        public String label() { return label; }
    }
    public record Policy(String label, int delta, boolean margin) {
        public Policy {
            if (Objects.requireNonNull(label).isBlank() || delta < 1 || delta > 9)
                throw new IllegalArgumentException("Invalid resource policy");
        }
    }
    public record Capture(Policy policy, String amount) {
        public Capture {
            Objects.requireNonNull(policy);
            if (!Objects.requireNonNull(amount).matches("[0-9]{1,2}") || Integer.parseInt(amount) > 20)
                throw new IllegalArgumentException("Invalid captured resource amount");
        }
    }
    public record Receipt(Request request, Slot slot, String label, int delta, String amount,
                          int width, Integer margin, int padding) {
        public Receipt {
            Objects.requireNonNull(request); Objects.requireNonNull(slot);
            Objects.requireNonNull(label); Objects.requireNonNull(amount);
        }
    }
    public record Outcome(boolean cancelled, Receipt receipt) {
        public Outcome { Objects.requireNonNull(receipt); }
    }
    public record Owners(Owner first, Owner second) {
        public Owners { Objects.requireNonNull(first); Objects.requireNonNull(second); }
        public void activate() { first.activate(); second.activate(); }
        public void dispose() { first.dispose(); second.dispose(); }
    }
    public record Pair(Operation first, Operation second) {
        public Pair { Objects.requireNonNull(first); Objects.requireNonNull(second); }
    }
    public record Selection(Operation first, Operation second, Promise<Outcome> firstPromise,
                            Promise<Outcome> secondPromise) {
        public Selection(Pair pair) { this(pair.first(), pair.second(), pair.first().consumer(), pair.second().consumer()); }
    }
    public static final class RequestFailure extends RuntimeException {
        private RequestFailure(Request request, Slot slot) { super("rejected " + request + "/" + slot.label()); }
    }
    private final Map<Request, Map<Slot, Operation>> operations = new EnumMap<>(Request.class);
    private int owners;

    public Owners owners(String name) {
        Objects.requireNonNull(name);
        return new Owners(new Owner(name + "-first", Slot.FIRST), new Owner(name + "-second", Slot.SECOND));
    }
    public void resolve(Request request, Slot slot) { operation(request, slot).settle(false); }
    public void reject(Request request, Slot slot) { operation(request, slot).settle(true); }
    private Operation operation(Request request, Slot slot) {
        Map<Slot, Operation> group = operations.get(Objects.requireNonNull(request));
        Operation operation = group == null ? null : group.get(Objects.requireNonNull(slot));
        if (operation == null) throw new IllegalStateException("Resource has not started");
        return operation;
    }
    public String audit() {
        long consumers = operations.values().stream().flatMap(group -> group.values().stream())
                .filter(operation -> operation.consumer.pending()).count();
        long transports = operations.values().stream().flatMap(group -> group.values().stream())
                .filter(operation -> operation.transport.pending()).count();
        return "owners=" + owners + ";consumers=" + consumers + ";transports=" + transports;
    }
    public final class Owner {
        private final String name;
        private final Slot slot;
        private boolean active;
        private Operation current;
        private Owner(String name, Slot slot) { this.name = name; this.slot = slot; }
        public void activate() {
            if (active || owners >= 4) throw new IllegalStateException("Duplicate/excess resource owner");
            active = true; owners++;
        }
        public Operation begin(Request request, Capture capture) {
            Objects.requireNonNull(request); Objects.requireNonNull(capture);
            if (!active) throw new IllegalStateException("Resource owner is not mounted");
            Map<Slot, Operation> group = operations.computeIfAbsent(request, ignored -> new EnumMap<>(Slot.class));
            if (group.containsKey(slot)) throw new IllegalStateException("Each resource starts once");
            cancel();
            Operation operation = new Operation(this, request, slot, capture);
            current = operation; group.put(slot, operation);
            Bench.log("resource start " + name + " " + request + "/" + slot.label());
            return operation;
        }
        private boolean owns(Operation operation) { return active && current == operation; }
        public void finish(Operation operation) { if (current == operation) current = null; }
        private void cancel() {
            Operation previous = current; current = null;
            if (previous != null) previous.completion.resolve(new Outcome(true, previous.receipt()));
        }
        public void dispose() {
            if (!active) return;
            active = false; owners--; cancel();
        }
    }
    public final class Operation {
        private final Request request;
        private final Slot slot;
        private final Capture capture;
        private Promise.Resolver<Receipt> transportCompletion;
        private final Promise<Receipt> transport = Promise.create(resolver -> transportCompletion = resolver);
        private Promise.Resolver<Outcome> completion;
        private final Promise<Outcome> consumer = Promise.create(resolver -> completion = resolver);
        private Operation(Owner owner, Request request, Slot slot, Capture capture) {
            this.request = request; this.slot = slot; this.capture = capture;
            transport.whenSettled(value -> {
                if (owner.owns(this)) completion.resolve(new Outcome(false, value));
                else Bench.log("resource ignored " + owner.name + " " + request + "/" + slot.label());
            }, failure -> {
                if (owner.owns(this)) completion.reject(failure);
                else Bench.log("resource ignored " + owner.name + " " + request + "/" + slot.label());
            });
        }
        public Request request() { return request; }
        public Slot slot() { return slot; }
        public Promise<Outcome> consumer() { return consumer; }
        private Receipt receipt() {
            Policy policy = capture.policy();
            return new Receipt(request, slot, policy.label(), policy.delta(), capture.amount(),
                    20 + policy.delta() + Integer.parseInt(capture.amount()) + (slot == Slot.SECOND ? 5 : 0),
                    policy.margin() ? policy.delta() + (slot == Slot.SECOND ? 1 : 0) : null, policy.margin() ? 7 : 9);
        }
        private void settle(boolean failed) {
            if (!transport.pending()) throw new IllegalStateException("Resource is not pending");
            if (failed) transportCompletion.reject(new RequestFailure(request, slot));
            else transportCompletion.resolve(receipt());
        }
    }
}
