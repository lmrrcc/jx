package jx.fixture.rsc;

import java.util.List;
import java.util.Objects;
import jx.BinaryValue;
import jx.ClientReference;
import jx.NativeClientPropsContract;
import jx.WireCodec;

/** A shared binary layout, independently loaded by the server and browser. */
public record BinaryProps(String label, BinaryValue first, BinaryValue alias, BinaryValue other, BinaryValue buffer) {
    public static final NativeClientPropsContract.BinarySlot<BinaryProps> FIRST = slot("first", BinaryProps::first);
    public static final NativeClientPropsContract.BinarySlot<BinaryProps> ALIAS = slot("alias", BinaryProps::alias);
    public static final NativeClientPropsContract.BinarySlot<BinaryProps> OTHER = slot("other", BinaryProps::other);
    public static final NativeClientPropsContract.BinarySlot<BinaryProps> BUFFER = new NativeClientPropsContract.BinarySlot<>(
            "buffer", BinaryValue.Kind.ARRAY_BUFFER, 16, BinaryProps::buffer);
    @ClientReference(id="binary.client.v1", module="counter-client", exportName="BinaryViewer", propsSchema="binary-props.v1")
    public static final NativeClientPropsContract<BinaryProps,String> CONTRACT = new NativeClientPropsContract<>(
            "binary.client.v1", "binary-props.v1", new WireCodec<>() {
                public String schema() { return "binary-label.v1"; }
                public String encode(String value) { return label(value); }
                public String decode(String value) { return label(value); }
            }, BinaryProps::label, List.of(FIRST,ALIAS,OTHER,BUFFER),
            (label,fields)->new BinaryProps(label,fields.get(FIRST),fields.get(ALIAS),fields.get(OTHER),fields.get(BUFFER)));
    public BinaryProps { label=label(label); Objects.requireNonNull(first); Objects.requireNonNull(alias); Objects.requireNonNull(other); Objects.requireNonNull(buffer); }
    private static NativeClientPropsContract.BinarySlot<BinaryProps> slot(String name, java.util.function.Function<BinaryProps,BinaryValue> value) {
        return new NativeClientPropsContract.BinarySlot<>(name,BinaryValue.Kind.UINT8_ARRAY,16,value);
    }
    private static String label(String value) {
        if(value==null||!value.matches("[a-z]{1,32}"))throw new IllegalArgumentException("Invalid binary label");
        return value;
    }
}
