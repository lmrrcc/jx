package jx.react;

import java.math.BigInteger;
import jx.NativeClientPropsContract.BigIntegerSlot;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;

/** Exact primitive conversion: no Number intermediary or identity cache. */
final class BrowserBigIntegers {
    private BrowserBigIntegers() {}
    static <P> JSObject encode(BigIntegerSlot<P> slot, BigInteger value) {
        return nativeValue(slot.encodeValue(value));
    }
    static <P> BigInteger decode(BigIntegerSlot<P> slot, JSObject value) {
        return slot.decodeValue(decimal(value, slot.maxBits()));
    }
    static JSObject scalar(BigInteger value) { return nativeValue(value.toString()); }
    @JSBody(params="value",script="return BigInt(value);")
    private static native JSObject nativeValue(String value);
    @JSBody(params={"value","bits"},script="""
        if (typeof value !== 'bigint') throw new TypeError('Invalid native BigInt');
        var bound = BigInt(1) << BigInt(bits);
        if (value <= -bound || value >= bound) throw new RangeError('Native BigInt exceeds magnitude bit limit');
        return value.toString();
        """)
    private static native String decimal(JSObject value, int bits);
}
