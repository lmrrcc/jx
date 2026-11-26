package jx.react;

import java.time.Instant;
import jx.NativeClientPropsContract.DateSlot;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;

/** Schema-owned exact Instant/native Date adaptation within one TeaVM generation. */
final class BrowserDates {
    private static final JSObject SENT = weakMap(), RECEIVED = weakMap();
    private BrowserDates() {}
    static <P> JSObject encode(DateSlot<P> slot, Instant instant) {
        return encode(SENT, instant, slot.encodeValue(instant));
    }
    static <P> Instant decode(DateSlot<P> slot, JSObject value) {
        long millis = (long) milliseconds(value);
        Object previous = lookup(RECEIVED, value);
        if (previous instanceof Instant instant) {
            if (instant.toEpochMilli() != millis) throw new IllegalArgumentException("Native Date changed after adaptation");
            return instant;
        }
        if (previous != null) throw new IllegalStateException("Invalid native Date mapping");
        Instant instant = slot.decodeValue(millis);
        remember(RECEIVED, value, instant);
        return instant;
    }
    @JSBody(script = "return new WeakMap();") private static native JSObject weakMap();
    @JSBody(params = {"cache", "instant", "millis"}, script = """
        var value = cache.get(instant);
        if (!value) { value = new Date(millis); cache.set(instant,value); }
        else if (Date.prototype.getTime.call(value) !== millis) throw new TypeError('Native Date changed after encoding');
        return value;
        """) private static native JSObject encode(JSObject cache, Object instant, double millis);
    @JSBody(params = "value", script = """
        var millis = Date.prototype.getTime.call(value);
        if (!Number.isSafeInteger(millis) || Math.abs(millis) > 8640000000000000)
          throw new TypeError('Invalid native Date instant');
        return millis;
        """) private static native double milliseconds(JSObject value);
    @JSBody(params = {"cache", "value"}, script = "return cache.get(value) || null;")
    private static native Object lookup(JSObject cache, JSObject value);
    @JSBody(params = {"cache", "value", "instant"}, script = "cache.set(value,instant);")
    private static native void remember(JSObject cache, JSObject value, Object instant);
}
