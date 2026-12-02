package jx.fixture.rsc.client;

import java.time.Instant;
import jx.Views;
import jx.fixture.rsc.DateProps;
import jx.fixture.rsc.DatePropsReferences;
import jx.react.React;
import org.teavm.jso.JSObject;

/** Exercises the actual public Java sender, including values native Date cannot represent. */
final class DatePropsProbe {
    private DatePropsProbe() {}
    static JSObject element(JSObject reference, String mode) {
        Instant instant = switch (mode) {
            case "epoch" -> Instant.EPOCH;
            case "before" -> Instant.ofEpochMilli(-1);
            case "max" -> Instant.ofEpochMilli(8_640_000_000_000_000L);
            case "min" -> Instant.ofEpochMilli(-8_640_000_000_000_000L);
            case "sub-millisecond" -> Instant.ofEpochSecond(0, 1);
            case "above-range" -> Instant.ofEpochMilli(8_640_000_000_000_001L);
            case "overflow" -> Instant.ofEpochSecond(Instant.MAX.getEpochSecond());
            case "null" -> null;
            default -> throw new IllegalArgumentException("Unknown date fixture mode");
        };
        return React.element(Views.component(DatePropsReferences.bindCONTRACT(reference), new DateProps("alpha", instant)));
    }
}
