package jx.fixture.rsc.client;

import java.time.Instant;
import java.util.Optional;
import jx.DateValue;
import jx.Views;
import jx.fixture.rsc.DateHandleProps;
import jx.fixture.rsc.DateHandlePropsReferences;
import jx.react.React;
import org.teavm.jso.JSObject;

final class DateHandlesProbe {
    private DateHandlesProbe() {}
    static JSObject element(JSObject reference, String mode) {
        DateValue first = switch (mode) {
            case "epoch" -> React.date(Instant.EPOCH);
            case "invalid" -> React.invalidDate();
            case "foreign" -> new DateValue() {
                @Override public Optional<Instant> instant() { throw new AssertionError("Unbound handle must not be read"); }
                @Override public void setInstant(Instant value) { throw new AssertionError("Unbound handle must not be mutated"); }
                @Override public void invalidate() { throw new AssertionError("Unbound handle must not be mutated"); }
            };
            default -> throw new IllegalArgumentException("Unknown dates fixture mode");
        };
        return React.element(Views.component(DateHandlePropsReferences.bindCONTRACT(reference),
                new DateHandleProps("alpha", first, React.date(Instant.EPOCH))));
    }
    static boolean sameNative(JSObject source) { return React.date(source) == React.date(source); }
    static void mutateNative(JSObject source, String mode) {
        DateValue value = React.date(source);
        switch (mode) {
            case "invalid" -> value.invalidate();
            case "max" -> value.setInstant(Instant.ofEpochMilli(8_640_000_000_000_000L));
            case "min" -> value.setInstant(Instant.ofEpochMilli(-8_640_000_000_000_000L));
            case "sub" -> value.setInstant(Instant.ofEpochSecond(0, 1));
            case "large" -> value.setInstant(Instant.ofEpochMilli(8_640_000_000_000_001L));
            case "null" -> value.setInstant(null);
            default -> throw new IllegalArgumentException("Unknown dates mutation");
        }
    }
}
