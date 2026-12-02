package jx.fixture.rsc;

import java.util.List;
import java.util.Objects;
import jx.ClientReference;
import jx.DateValue;
import jx.NativeClientPropsContract;
import jx.WireCodec;

/** Identity-bearing native Dates, separately owned by each compiled generation. */
public record DateHandleProps(String label, DateValue first, DateValue second) {
    public static final NativeClientPropsContract.DateHandleSlot<DateHandleProps> FIRST =
            new NativeClientPropsContract.DateHandleSlot<>("first", DateHandleProps::first);
    public static final NativeClientPropsContract.DateHandleSlot<DateHandleProps> SECOND =
            new NativeClientPropsContract.DateHandleSlot<>("second", DateHandleProps::second);
    @ClientReference(id="dates.client.v1", module="counter-client", exportName="DateHandles", propsSchema="dates-props.v1")
    public static final NativeClientPropsContract<DateHandleProps,String> CONTRACT = new NativeClientPropsContract<>(
            "dates.client.v1", "dates-props.v1", new WireCodec<>() {
                public String schema() { return "dates-label.v1"; }
                public String encode(String value) { return label(value); }
                public String decode(String value) { return label(value); }
            }, DateHandleProps::label, List.of(FIRST, SECOND),
            (label, fields) -> new DateHandleProps(label, fields.get(FIRST), fields.get(SECOND)));
    public DateHandleProps { label = label(label); Objects.requireNonNull(first); Objects.requireNonNull(second); }
    private static String label(String value) {
        if (value == null || !value.matches("[a-z]{1,32}")) throw new IllegalArgumentException("Invalid dates label");
        return value;
    }
}
