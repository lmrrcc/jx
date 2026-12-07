package jx.conformance;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import jx.Promise;

/** Fixture-only gates: serial queue bodies own disposable consumers and independent transports. */
public final class QueueTasks {
    public enum Request { FIRST, SECOND, PEER, INVALID, VALID, REMOVED,
        DISPOSED_QUEUED, FRESH, FAILED, REJECTED_QUEUED, RECOVER }
    public record Outcome(boolean cancelled, Request request) {
        public Outcome { Objects.requireNonNull(request); }
    }
    public static final class RequestFailure extends RuntimeException {
        private RequestFailure(Request request) { super("queued rejection " + request); }
    }
    private static final class Period {
        private boolean active = true;
        private Operation current;
    }

    private final Map<Request, Operation> operations = new EnumMap<>(Request.class);
    private int owners;

    public Owner owner(String name) {
        if (Objects.requireNonNull(name).isBlank()) throw new IllegalArgumentException("Empty queue owner");
        return new Owner(name);
    }
    public void resolve(Request request) { operation(request).settle(false); }
    public void reject(Request request) { operation(request).settle(true); }
    private Operation operation(Request request) {
        Operation value = operations.get(Objects.requireNonNull(request));
        if (value == null) throw new IllegalStateException("Queue request has not started: " + request);
        return value;
    }
    public String audit() {
        long consumers = operations.values().stream().filter(value -> value.consumer.pending()).count();
        long transports = operations.values().stream().filter(value -> value.transport.pending()).count();
        return "owners=" + owners + ";consumers=" + consumers + ";transports=" + transports;
    }

    /** One committed hook call; Strict Mode replay creates a distinct active period. */
    public final class Owner {
        private final String name;
        private Period period;
        private Owner(String name) { this.name = name; }
        public boolean active() { return period != null && period.active; }
        public void activate() {
            if (active() || owners >= 4) throw new IllegalStateException("Duplicate/excess queue owner");
            period = new Period(); owners++;
        }
        public Operation begin(Request request) {
            Objects.requireNonNull(request);
            if (!active()) throw new IllegalStateException("Queue owner is not mounted");
            if (period.current != null) throw new IllegalStateException("React started concurrent queue bodies");
            if (operations.containsKey(request)) throw new IllegalStateException("Each queue gate starts once: " + request);
            Operation value = new Operation(name, period, request);
            period.current = value; operations.put(request, value);
            Bench.log("queue task start " + name + " " + request);
            return value;
        }
        public boolean owns(Operation value) {
            return active() && period == value.period && period.current == value;
        }
        public void finish(Operation value) {
            if (period == value.period && period.current == value) period.current = null;
        }
        public void dispose() {
            if (!active()) return;
            period.active = false; owners--;
            Operation value = period.current;
            period.current = null;
            if (value != null) value.completion.resolve(new Outcome(true, value.request));
        }
    }

    public final class Operation {
        private final Period period;
        private final Request request;
        private Promise.Resolver<Request> transportCompletion;
        private final Promise<Request> transport = Promise.create(resolver -> transportCompletion = resolver);
        private Promise.Resolver<Outcome> completion;
        private final Promise<Outcome> consumer = Promise.create(resolver -> completion = resolver);
        private Operation(String name, Period period, Request request) {
            this.period = period; this.request = request;
            transport.whenSettled(value -> {
                if (period.active && period.current == this) completion.resolve(new Outcome(false, value));
                else Bench.log("queue task ignored " + name + " " + request);
            }, failure -> {
                if (period.active && period.current == this) completion.reject(failure);
                else Bench.log("queue task ignored " + name + " " + request);
            });
        }
        public Promise<Outcome> consumer() { return consumer; }
        private void settle(boolean failed) {
            if (!transport.pending()) throw new IllegalStateException("Queue transport already settled: " + request);
            if (failed) transportCompletion.reject(new RequestFailure(request));
            else transportCompletion.resolve(request);
        }
    }
}
