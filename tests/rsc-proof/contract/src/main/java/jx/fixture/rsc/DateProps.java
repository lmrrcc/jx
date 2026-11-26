package jx.fixture.rsc;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import jx.ClientReference;
import jx.NativeClientPropsContract;
import jx.WireCodec;

/** The same typed instant contract is compiled independently for server and browser. */
public record DateProps(String label, Instant value) {
    public static final NativeClientPropsContract.DateSlot<DateProps> VALUE =
            new NativeClientPropsContract.DateSlot<>("date",DateProps::value);
    @ClientReference(id="date.client.v1",module="counter-client",exportName="DateViewer",propsSchema="date-props.v1")
    public static final NativeClientPropsContract<DateProps,String> CONTRACT = new NativeClientPropsContract<>(
            "date.client.v1","date-props.v1",new WireCodec<>() {
                public String schema() { return "date-label.v1"; }
                public String encode(String value) { return label(value); }
                public String decode(String value) { return label(value); }
            },DateProps::label,List.of(VALUE),(label,fields)->new DateProps(label,fields.get(VALUE)));
    public DateProps {label=label(label);Objects.requireNonNull(value);}
    private static String label(String value) {
        if(value==null||!value.matches("[a-z]{1,32}"))throw new IllegalArgumentException("Invalid date label");
        return value;
    }
}
