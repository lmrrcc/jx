package jx.react;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import jx.Promise;
import org.teavm.jso.JSObject;

/** Browser-thread ownership for one explicitly bounded temporary-reference exchange.
 * A value T stays in this Java generation. Only an opaque native placeholder crosses
 * Flight; the server cannot invoke or inspect T. IDs correlate the response, never
 * authorize a server operation. The host remains responsible for authentication,
 * authorization and endpoint policy before using this low-level native boundary.
 * Close on disposal. Success releases ownership only after response EOF; failure,
 * deadline and explicit close also clear retained values. No automatic retries. */
public final class ReactTemporaryReferences<T> implements AutoCloseable {
    /** Opaque identity belonging to exactly one open owner. It contains no T value. */
    public static final class Reference<T> {
        private final ReactTemporaryReferences<T> owner;
        private final JSObject token;
        private Reference(ReactTemporaryReferences<T> owner, JSObject token) { this.owner = owner; this.token = token; }
    }
    private record Entry<T>(Reference<T> reference, T value) {}
    private enum Phase { OPEN, ENCODING, ENCODED, RECEIVING, CLOSED }
    private final String schema;
    private final int capacity;
    private final List<Entry<T>> entries = new ArrayList<>();
    private final JSObject transport;
    private Phase phase = Phase.OPEN;

    /** Creates an owner outside rendering for 1..32 values and a 1..10,000 millisecond deadline.
     * The schema is a lower-case ASCII token matching [a-z][a-z0-9.-]{0,127}, safe
     * for the exact HTTP header comparison without trimming or encoding. Values and result
     * lists are non-null; a response is limited to 64 KiB before Flight decoding. */
    public ReactTemporaryReferences(String schema, int capacity, Duration timeout) {
        this.schema = Objects.requireNonNull(schema, "schema");
        if (!schema.matches("[a-z][a-z0-9.-]{0,127}")) throw new IllegalArgumentException("Invalid temporary-reference schema");
        if (capacity < 1 || capacity > 32) throw new IllegalArgumentException("Temporary-reference capacity must be 1 to 32");
        this.capacity = capacity;
        long millis = Objects.requireNonNull(timeout, "timeout").toMillis();
        if (millis < 1 || millis > 10000) throw new IllegalArgumentException("Temporary-reference deadline must be 1 to 10000 ms");
        transport = TemporaryReferenceBridge.open(schema, capacity, (int) millis, this::release);
    }

    /** Retains the exact non-null Java value until this exchange finishes or closes.
     * Registration is allowed only before encode. No source object is serialized. */
    public Reference<T> retain(T value) {
        require(Phase.OPEN);
        Objects.requireNonNull(value, "temporary value");
        if (entries.size() >= capacity) throw new IllegalStateException("Temporary-reference capacity exceeded");
        Reference<T> reference = new Reference<>(this, TemporaryReferenceBridge.token());
        entries.add(new Entry<>(reference, value));
        return reference;
    }

    /** Framework-native request body. Encodes one bounded list using this owner's
     * private React set. The caller sends it with requestId/schema and signal to
     * its fixed permitted endpoint; passing another owner's reference fails. */
    public Promise<JSObject> encode(List<Reference<T>> references) {
        require(Phase.OPEN);
        Objects.requireNonNull(references, "references");
        if (references.isEmpty() || references.size() > capacity) throw new IllegalArgumentException("Invalid temporary-reference list size");
        references = List.copyOf(references);
        JSObject values = TemporaryReferenceBridge.array();
        for (Reference<T> reference : references) {
            if (reference.owner != this) throw new IllegalArgumentException("Temporary reference belongs to another owner");
            TemporaryReferenceBridge.append(values, reference.token);
        }
        phase = Phase.ENCODING;
        Promise<JSObject> result = React.promise(TemporaryReferenceBridge.encode(transport, values)).map(body -> {
            require(Phase.ENCODING); phase = Phase.ENCODED; return body;
        });
        result.whenSettled(ignored -> {}, failure -> close());
        return result;
    }

    /** Framework-native Response receiver; it may be called once after encoding.
     * The bridge verifies correlation before creating the native decoder, validates
     * the root and exact registered placeholders, and awaits complete EOF. Each T
     * is the original retained Java instance. Wrong, expired or closed ownership
     * rejects; no foreign decoder set can be injected. */
    public Promise<List<T>> receive(JSObject response) {
        return receive(response, () -> {});
    }

    /** Framework progress variant. decoded runs once after the native root's owner,
     * schema and layout validate, before waiting for EOF; no T value is exposed yet.
     * An observer failure rejects the exchange and closes it. The observer must not
     * infer successful completion or invoke temporary values from this notification. */
    public Promise<List<T>> receive(JSObject response, Runnable decoded) {
        require(Phase.ENCODED);
        response = Objects.requireNonNull(response, "response");
        Objects.requireNonNull(decoded, "decoded");
        phase = Phase.RECEIVING;
        Promise<List<T>> result = React.promise(TemporaryReferenceBridge.receive(transport, response, () -> {
                    require(Phase.RECEIVING); decoded.run();
                }))
                .map(values -> {
                    require(Phase.RECEIVING);
                    List<T> resolved = new ArrayList<>();
                    int length = TemporaryReferenceBridge.length(values);
                    if (length < 1 || length > capacity) throw new IllegalArgumentException("Invalid temporary-reference result size");
                    for (int index = 0; index < length; index++) {
                        JSObject token = TemporaryReferenceBridge.at(values, index);
                        Entry<T> match = null;
                        for (Entry<T> entry : entries) if (TemporaryReferenceBridge.same(entry.reference().token, token)) {
                            match = entry; break;
                        }
                        if (match == null) throw new IllegalArgumentException("Returned temporary reference is not owned by this exchange");
                        resolved.add(match.value());
                    }
                    return List.copyOf(resolved);
                });
        result.whenSettled(ignored -> close(), failure -> close());
        return result;
    }

    /** Public correlation token; it grants no server authority. */
    public String requestId() { requireOpen(); return TemporaryReferenceBridge.id(transport); }
    public String schema() { return schema; }
    /** Framework-native AbortSignal. The host passes this exact signal to its fetch. */
    public JSObject signal() { requireOpen(); return TemporaryReferenceBridge.signal(transport); }
    public boolean closed() { return phase == Phase.CLOSED; }
    /** Idempotent disposal; aborts owned native work and forgets all Java values. */
    @Override public void close() {
        if (phase == Phase.CLOSED) return;
        release(); TemporaryReferenceBridge.close(transport);
    }
    private void release() { phase = Phase.CLOSED; entries.clear(); }
    private void require(Phase expected) {
        if (phase != expected) throw new IllegalStateException("Temporary-reference owner is not " + expected.name());
    }
    private void requireOpen() {
        if (phase == Phase.CLOSED) throw new IllegalStateException("Temporary-reference owner is closed");
    }
}
