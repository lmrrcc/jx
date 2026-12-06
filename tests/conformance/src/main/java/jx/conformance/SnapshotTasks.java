package jx.conformance;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import jx.Promise;

/** Bounded, page-owned transport gates with separately disposable hook consumers. */
public final class SnapshotTasks {
    public enum Request { FIRST, SECOND, PEER, UPDATED, REMOVED, FRESH, FAILED, RECOVER, SUPERSEDED, REPLACEMENT }
    public record Outcome(boolean cancelled, Request request) {
        public Outcome { Objects.requireNonNull(request); }
    }
    public static final class RequestFailure extends RuntimeException {
        private RequestFailure(Request request) { super("rejected " + request); }
    }

    private final Map<Request, Operation> operations = new EnumMap<>(Request.class);
    private int owners;

    public Owner owner(String name) { return new Owner(Objects.requireNonNull(name)); }

    public void resolve(Request request) { operation(request).settle(false); }
    public void reject(Request request) { operation(request).settle(true); }

    private Operation operation(Request request) {
        Operation operation = operations.get(Objects.requireNonNull(request));
        if (operation == null) throw new IllegalStateException("Request has not started: " + request);
        return operation;
    }

    public String audit() {
        long consumers = operations.values().stream().filter(operation -> operation.consumer.pending()).count();
        long transports = operations.values().stream().filter(operation -> operation.transport.pending()).count();
        return "owners=" + owners + ";consumers=" + consumers + ";transports=" + transports;
    }

    /** One mounted custom-hook call owns this token, including across Strict replay. */
    public final class Owner {
        private final String name;
        private boolean active;
        private Operation current;

        private Owner(String name) { this.name = name; }

        public void activate() {
            if (active || owners >= 4) throw new IllegalStateException("Duplicate/excess snapshot owner");
            active = true;
            owners++;
        }

        public Operation begin(Request request) {
            Objects.requireNonNull(request);
            if (!active) throw new IllegalStateException("Snapshot owner is not mounted");
            if (operations.containsKey(request)) throw new IllegalStateException("Each gate starts once: " + request);
            cancel();
            Operation operation = new Operation(this, request);
            current = operation;
            operations.put(request, operation);
            Bench.log("snapshot start " + name + " " + request);
            return operation;
        }

        public boolean owns(Operation operation) { return active && current == operation; }
        public void finish(Operation operation) { if (current == operation) current = null; }

        private void cancel() {
            Operation previous = current;
            current = null;
            if (previous != null) previous.completion.resolve(new Outcome(true, previous.request));
        }

        public void dispose() {
            if (!active) return;
            active = false;
            owners--;
            cancel();
        }
    }

    /** Cancellation settles only the local await; late transport settlement remains observable. */
    public final class Operation {
        private final Request request;
        private Promise.Resolver<Request> transportCompletion;
        private final Promise<Request> transport = Promise.create(resolver -> transportCompletion = resolver);
        private Promise.Resolver<Outcome> completion;
        private final Promise<Outcome> consumer = Promise.create(resolver -> completion = resolver);

        private Operation(Owner owner, Request request) {
            this.request = request;
            transport.whenSettled(value -> {
                if (owner.owns(this)) completion.resolve(new Outcome(false, value));
                else Bench.log("snapshot ignored " + owner.name + " " + request);
            }, failure -> {
                if (owner.owns(this)) completion.reject(failure);
                else Bench.log("snapshot ignored " + owner.name + " " + request);
            });
        }

        public Promise<Outcome> consumer() { return consumer; }

        private void settle(boolean failed) {
            if (!transport.pending()) throw new IllegalStateException("Transport already settled: " + request);
            if (failed) transportCompletion.reject(new RequestFailure(request));
            else transportCompletion.resolve(request);
        }
    }
}
