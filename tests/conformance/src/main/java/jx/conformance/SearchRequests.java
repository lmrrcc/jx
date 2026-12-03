package jx.conformance;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import jx.Promise;

/** Manually completed, bounded transport for the concurrent search consumer. */
public final class SearchRequests {
    public record Request(String query, Promise<String> value) {}
    private static final class Pending {
        private Promise.Resolver<String> resolver;
        private final Request request;
        private Pending(String query) {
            request = new Request(query, Promise.create(next -> resolver = next));
        }
    }
    public static final Request READY = new Request("ready", null);
    private final List<Pending> requests = new ArrayList<>();

    /** Called by an input event, never by rendering. */
    public Request request(String query) {
        Objects.requireNonNull(query);
        if (query.equals("ready")) return READY;
        for (Pending pending : requests) {
            if (pending.request.query().equals(query)) return pending.request;
        }
        if (requests.size() >= 8) throw new IllegalStateException("Search fixture request limit reached");
        Pending pending = new Pending(query);
        requests.add(pending);
        return pending.request;
    }

    /** The audit runs after the promise observers registered by React's suspended render. */
    public void complete(String query, boolean fail, Consumer<String> audit) {
        for (Pending pending : requests) {
            if (!pending.request.query().equals(query)) continue;
            pending.request.value().whenSettled(value -> audit.accept("resolved " + query),
                    error -> audit.accept("rejected " + query));
            if (fail) pending.resolver.reject(new IllegalStateException("search failed " + query));
            else pending.resolver.resolve(query);
            return;
        }
        throw new IllegalStateException("Search was not started: " + query);
    }

    public void close() {
        for (Pending pending : requests) pending.resolver.resolve(pending.request.query());
    }
}
