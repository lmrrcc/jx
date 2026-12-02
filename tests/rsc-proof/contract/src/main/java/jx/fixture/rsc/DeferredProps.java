package jx.fixture.rsc;

import java.util.List;
import java.util.Objects;
import jx.ClientReference;
import jx.NativeClientPropsContract;
import jx.Promise;
import jx.WireCodec;

/** One explicit result codec, compiled independently by the Flight server and client. */
public record DeferredProps(String request, Promise<String> message) {
    public static final String ID = "promise.client.v1", SCHEMA = "promise-props.v1";
    public static final WireCodec<String> MESSAGE = new WireCodec<>() {
        public String schema() { return "nullable-message.v1"; }
        public String encode(String value) { return value == null ? "N" : "S" + value; }
        public String decode(String value) {
            if (value.equals("N")) return null;
            if (!value.startsWith("S")) throw new IllegalArgumentException("Malformed message payload");
            return value.substring(1);
        }
    };
    public static final NativeClientPropsContract.PromiseSlot<DeferredProps,String> VALUE =
            new NativeClientPropsContract.PromiseSlot<>("message", MESSAGE, DeferredProps::message);
    @ClientReference(id = ID, module = "counter-client", exportName = "DeferredMessage", propsSchema = SCHEMA)
    public static final NativeClientPropsContract<DeferredProps,String> CONTRACT = new NativeClientPropsContract<>(
            ID, SCHEMA, new WireCodec<>() {
                public String schema() { return "request-label.v1"; }
                public String encode(String value) { return label(value); }
                public String decode(String value) { return label(value); }
            }, DeferredProps::request, List.of(VALUE), (request, fields) -> new DeferredProps(request, fields.get(VALUE)));
    public DeferredProps { request = label(request); Objects.requireNonNull(message); }
    private static String label(String value) {
        if (value == null || !value.matches("[a-z]{1,32}")) throw new IllegalArgumentException("Invalid request label");
        return value;
    }
}
