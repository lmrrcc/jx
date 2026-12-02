package jx;

import java.util.Objects;
import java.util.function.Function;

/** Typed asynchronous handle to a server function. A handle is not authorization:
 * the server must authenticate, validate and authorize every invocation. The injected
 * transport owns request limits and disposal; calls are not retried automatically.
 * This contract is an initial explicit codec boundary, not the final G0 generated ABI. */
public final class ServerFunction<I,O> {
    /** Build-owned public identifier and immutable codecs shared by client and server.
     * IDs reveal no secret and cannot be used as an access-control mechanism. */
    public record Contract<I,O>(String id, WireCodec<I> input, WireCodec<O> output) {
        public Contract { id = ServerContracts.id(id); input = ServerContracts.codec(input); output = ServerContracts.codec(output); }
    }
    private final Contract<I,O> contract;
    private final Function<I,Promise<O>> transport;
    /** Framework/transport adapter construction; application consumers receive a bound handle.
     * A thrown transport error or null promise becomes a rejected promise, never fake success. */
    public ServerFunction(Contract<I,O> contract, Function<I,Promise<O>> transport) {
        this.contract = Objects.requireNonNull(contract); this.transport = Objects.requireNonNull(transport);
    }
    public Contract<I,O> contract() { return contract; }
    /** Calls once. Input and decoded output follow the contract's codec, including its null rules.
     * A failed or disconnected call does not establish whether a server mutation committed. */
    public Promise<O> call(I input) {
        try { return Objects.requireNonNull(transport.apply(input), "Server transport returned null"); }
        catch (RuntimeException | Error error) { return Promise.rejected(error); }
    }
}
