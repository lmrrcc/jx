package jx;

import java.util.Objects;
import java.util.function.BiFunction;

/** Bound asynchronous server action with typed UI state and browser form fields.
 * Previous state is entirely client-controlled; it is not authoritative domain
 * state or evidence of identity, ownership, validation or a committed mutation.
 * Native React owns the useActionState queue. This handle does not own a second queue. */
public final class ServerFormAction<S> {
    /** Build-owned action identifier and state codec shared across runtimes. */
    public record Contract<S>(String id, WireCodec<S> state) {
        public Contract { id = ServerContracts.id(id); state = ServerContracts.codec(state); }
    }
    private final Contract<S> contract;
    private final BiFunction<S,FormData,Promise<S>> transport;
    /** Framework/transport adapter construction. Native React binding additionally registers
     * this exact handle with its renderer; constructing one does not fabricate a server reference. */
    public ServerFormAction(Contract<S> contract, BiFunction<S,FormData,Promise<S>> transport) {
        this.contract = Objects.requireNonNull(contract); this.transport = Objects.requireNonNull(transport);
    }
    public Contract<S> contract() { return contract; }
    /** Explicit asynchronous invocation. Prefer passing this handle to useActionState for forms.
     * Null fields, thrown errors and a null transport promise produce a rejected promise. */
    public Promise<S> call(S previous, FormData fields) {
        try { return Objects.requireNonNull(transport.apply(previous, Objects.requireNonNull(fields, "fields")), "Server transport returned null"); }
        catch (RuntimeException | Error error) { return Promise.rejected(error); }
    }
}
