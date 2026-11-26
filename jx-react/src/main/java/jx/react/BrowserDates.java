package jx.react;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import jx.DateValue;
import jx.NativeClientPropsContract.DateSlot;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;

/** Schema-owned exact Instant/native Date adaptation within one TeaVM generation. */
final class BrowserDates {
    private static final JSObject SENT = weakMap(), RECEIVED = weakMap();
    private static final JSObject HANDLES = weakMap();
    private static final JSObject HANDLE_ENVELOPES = weakMap();
    private static final DateSlot<Instant> INSTANTS = new DateSlot<>("instant", value -> value);
    private BrowserDates() {}
    static DateValue create(Instant instant) { return borrow(create(INSTANTS.encodeValue(instant))); }
    static DateValue invalid() { return borrow(create(Double.NaN)); }
    static DateValue borrow(JSObject value) {
        value = Objects.requireNonNull(value, "Native Date");
        nativeMilliseconds(value); // Intrinsic brand check also admits native Invalid Date.
        Object previous = lookup(HANDLES, value);
        if (previous instanceof BrowserDate date) return date;
        if (previous != null) throw new IllegalStateException("Invalid native Date handle mapping");
        BrowserDate date = new BrowserDate(value);
        remember(HANDLES, value, date);
        return date;
    }
    static JSObject encode(DateValue value) {
        if (!(Objects.requireNonNull(value, "Native Date handle") instanceof BrowserDate date))
            throw new IllegalArgumentException("Native Date slots require a framework native Date handle");
        return envelope(date.value);
    }
    static DateValue decodeHandle(JSObject envelope) {
        JSObject source = envelopeDate(envelope);
        Object previous = decodedHandle(HANDLE_ENVELOPES, envelope, source);
        if (previous instanceof BrowserDate date) return date;
        if (previous != null) throw new IllegalStateException("Invalid native Date envelope mapping");
        DateValue result = source == null ? invalid() : borrow(source);
        rememberHandle(HANDLE_ENVELOPES, envelope, source, result);
        return result;
    }
    private static final class BrowserDate implements DateValue {
        private final JSObject value;
        private BrowserDate(JSObject value) { this.value = value; }
        @Override public Optional<Instant> instant() {
            double milliseconds = nativeMilliseconds(value);
            return Double.isNaN(milliseconds) ? Optional.empty() : Optional.of(INSTANTS.decodeValue((long) milliseconds));
        }
        @Override public void setInstant(Instant instant) { set(value, INSTANTS.encodeValue(instant)); }
        @Override public void invalidate() { set(value, Double.NaN); }
    }
    @JSBody(params = "milliseconds", script = "return new Date(milliseconds);")
    private static native JSObject create(double milliseconds);
    @JSBody(params = {"value", "milliseconds"}, script = "Date.prototype.setTime.call(value,milliseconds);")
    private static native void set(JSObject value, double milliseconds);
    @JSBody(params = "value", script = "return Date.prototype.getTime.call(value);")
    private static native double nativeMilliseconds(JSObject value);
    @JSBody(params = "date", script = "return Object.freeze({date:date});")
    private static native JSObject envelope(JSObject date);
    @JSBody(params = "envelope", script = """
        if (envelope === null || typeof envelope !== 'object' || Array.isArray(envelope))
          throw new TypeError('Invalid native Date envelope');
        var keys = Reflect.ownKeys(envelope), field = Object.getOwnPropertyDescriptor(envelope,'date');
        if (keys.length !== 1 || keys[0] !== 'date' || !field || !Object.prototype.hasOwnProperty.call(field,'value'))
          throw new TypeError('Invalid native Date envelope');
        if (field.value !== null) Date.prototype.getTime.call(field.value);
        return field.value;
        """) private static native JSObject envelopeDate(JSObject envelope);
    @JSBody(params = {"cache", "envelope", "source"}, script = """
        var previous = cache.get(envelope);
        if (!previous) return null;
        if (previous.source !== source) throw new TypeError('Native Date envelope changed after adaptation');
        return previous.handle;
        """) private static native Object decodedHandle(JSObject cache, JSObject envelope, JSObject source);
    @JSBody(params = {"cache", "envelope", "source", "handle"}, script = "cache.set(envelope,{source:source,handle:handle});")
    private static native void rememberHandle(JSObject cache, JSObject envelope, JSObject source, Object handle);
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
