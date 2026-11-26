package jx.react;

import java.util.Objects;
import jx.BinaryValue;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;

/** Native identity and span validation; no Java array representation crosses JSO. */
final class BrowserBinaries {
    private static final int MAX_BYTES = 8 * 1024 * 1024;
    private static final JSObject HANDLES = weakMap();
    private static final JSObject INSPECTOR = newInspector();
    private BrowserBinaries() {}
    static JSObject inspector() { return INSPECTOR; }
    static BinaryValue create(BinaryValue.Kind kind, byte[] bytes) {
        kind = Objects.requireNonNull(kind, "Binary kind");
        bytes = Objects.requireNonNull(bytes, "Binary bytes");
        limit(bytes.length);
        JSObject view = allocate(bytes.length);
        for (int index = 0; index < bytes.length; index++) write(view, index, Byte.toUnsignedInt(bytes[index]));
        return borrow(kind == BinaryValue.Kind.ARRAY_BUFFER ? buffer(view) : view);
    }
    static BinaryValue borrow(JSObject source) {
        source = Objects.requireNonNull(source, "Native binary value");
        String shape = shape(source);
        inspect(INSPECTOR, source, shape, MAX_BYTES);
        Object previous = lookup(HANDLES, source);
        if (previous instanceof NativeBinary value) return value;
        if (previous != null) throw new IllegalStateException("Invalid native binary handle mapping");
        BinaryValue.Kind kind = shape.equals("arraybuffer.v1") ? BinaryValue.Kind.ARRAY_BUFFER : BinaryValue.Kind.UINT8_ARRAY;
        NativeBinary result = new NativeBinary(source, kind);
        remember(HANDLES, source, result);
        return result;
    }
    static JSObject encode(BinaryValue value, BinaryValue.Kind kind, int maximum) {
        if (!(Objects.requireNonNull(value, "Native binary value") instanceof NativeBinary binary))
            throw new IllegalArgumentException("Binary slots require a framework native binary handle");
        if (binary.kind != kind) throw new IllegalArgumentException("Native binary kind differs");
        inspect(INSPECTOR, binary.source, shape(kind), maximum);
        return binary.source;
    }
    static BinaryValue decode(JSObject source, BinaryValue.Kind kind, int maximum) {
        inspect(INSPECTOR, source, shape(kind), maximum);
        return borrow(source);
    }
    private static String shape(BinaryValue.Kind kind) {
        return kind == BinaryValue.Kind.ARRAY_BUFFER ? "arraybuffer.v1" : "uint8array.v1";
    }
    private static void limit(int value) {
        if (value < 0 || value > MAX_BYTES) throw new IllegalArgumentException("Binary byte limit must be 0..8388608");
    }
    private static final class NativeBinary implements BinaryValue {
        private final JSObject source;
        private final Kind kind;
        private NativeBinary(JSObject source, Kind kind) { this.source = source; this.kind = kind; }
        private JSObject span(int maximum) { limit(maximum); return inspect(INSPECTOR, source, shape(kind), maximum); }
        @Override public Kind kind() { return kind; }
        @Override public int byteLength() { return length(span(MAX_BYTES)); }
        @Override public byte[] readBytes(int maxBytes) {
            JSObject view = span(maxBytes);
            byte[] copy = new byte[length(view)];
            for (int index = 0; index < copy.length; index++) copy[index] = (byte) read(view, index);
            return copy;
        }
        @Override public int unsignedByte(int index) {
            JSObject view = span(MAX_BYTES); Objects.checkIndex(index, length(view));
            return read(view, index);
        }
        @Override public void setUnsignedByte(int index, int value) {
            if (value < 0 || value > 255) throw new IllegalArgumentException("Unsigned byte must be 0..255");
            JSObject view = span(MAX_BYTES); Objects.checkIndex(index, length(view));
            write(view, index, value);
        }
    }
    @JSBody(script = "return new WeakMap();") private static native JSObject weakMap();
    @JSBody(params = {"cache", "source"}, script = "return cache.get(source) || null;")
    private static native Object lookup(JSObject cache, JSObject source);
    @JSBody(params = {"cache", "source", "value"}, script = "cache.set(source,value);")
    private static native void remember(JSObject cache, JSObject source, Object value);
    @JSBody(params = "size", script = "return new Uint8Array(size);") private static native JSObject allocate(int size);
    @JSBody(params = "view", script = "return view.buffer;") private static native JSObject buffer(JSObject view);
    @JSBody(params = "view", script = "return view.byteLength;") private static native int length(JSObject view);
    @JSBody(params = {"view", "index"}, script = "return view[index];") private static native int read(JSObject view, int index);
    @JSBody(params = {"view", "index", "value"}, script = "view[index]=value;") private static native void write(JSObject view, int index, int value);
    @JSBody(params = "value", script = """
        try { Object.getOwnPropertyDescriptor(ArrayBuffer.prototype,'byteLength').get.call(value); return 'arraybuffer.v1'; }
        catch (_) { return 'uint8array.v1'; }
        """) private static native String shape(JSObject value);
    @JSBody(params = {"inspect", "source", "kind", "maximum"}, script = "return inspect(source,kind,maximum);")
    private static native JSObject inspect(JSObject inspect, JSObject source, String kind, int maximum);
    @JSBody(script = """
        var arrayLength=Object.getOwnPropertyDescriptor(ArrayBuffer.prototype,'byteLength').get;
        var typed=Object.getPrototypeOf(Uint8Array.prototype);
        var tag=Object.getOwnPropertyDescriptor(typed,Symbol.toStringTag).get;
        var typedBuffer=Object.getOwnPropertyDescriptor(typed,'buffer').get;
        var typedOffset=Object.getOwnPropertyDescriptor(typed,'byteOffset').get;
        var typedLength=Object.getOwnPropertyDescriptor(typed,'byteLength').get;
        var validateTyped=typed.values;
        return function(value,kind,maximum) {
          var backing,offset=0,length;
          if (kind === 'arraybuffer.v1') { length=arrayLength.call(value); backing=value; }
          else if (kind === 'uint8array.v1') {
            if (tag.call(value) !== 'Uint8Array') throw new TypeError('Native binary requires Uint8Array');
            // Intrinsic validation rejects a fixed view made out-of-bounds by a
            // resize. Its byteLength getter alone would misleadingly return zero.
            validateTyped.call(value);
            backing=typedBuffer.call(value); arrayLength.call(backing);
            offset=typedOffset.call(value); length=typedLength.call(value);
          } else throw new TypeError('Unknown native binary kind');
          if (!Number.isSafeInteger(length) || length<0 || length>maximum)
            throw new RangeError('Native binary exceeds byte limit');
          return new Uint8Array(backing,offset,length);
        };
        """) private static native JSObject newInspector();
}
