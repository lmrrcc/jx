package jx.fixture.rsc;

import java.math.BigInteger;
import java.util.List;
import java.util.Objects;
import jx.ClientReference;
import jx.NativeClientPropsContract;
import jx.WireCodec;

/** An exact shared integer contract, independently compiled for server and browser. */
public record BigIntegerProps(String label, BigInteger value) {
    public static final NativeClientPropsContract.BigIntegerSlot<BigIntegerProps> VALUE =
            new NativeClientPropsContract.BigIntegerSlot<>("integer",4096,BigIntegerProps::value);
    @ClientReference(id="bigint.client.v1",module="counter-client",exportName="BigIntegerViewer",propsSchema="bigint-props.v1")
    public static final NativeClientPropsContract<BigIntegerProps,String> CONTRACT = new NativeClientPropsContract<>(
            "bigint.client.v1","bigint-props.v1",new WireCodec<>() {
                public String schema() { return "bigint-label.v1"; }
                public String encode(String value) { return label(value); }
                public String decode(String value) { return label(value); }
            },BigIntegerProps::label,List.of(VALUE),(label,fields)->new BigIntegerProps(label,fields.get(VALUE)));
    public BigIntegerProps {label=label(label);Objects.requireNonNull(value);}
    private static String label(String value) {
        if(value==null||!value.matches("[a-z]{1,32}"))throw new IllegalArgumentException("Invalid BigInt label");
        return value;
    }
}
