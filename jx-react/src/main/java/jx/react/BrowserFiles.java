package jx.react;

import jx.FormData;
import jx.Promise;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;

/** Native immutable File ownership stays within this TeaVM generation. */
final class BrowserFiles {
    private static final JSObject HANDLES = weakMap();
    private BrowserFiles() {}

    static FormData.Value value(JSObject value) {
        if (isText(value)) return new FormData.Text(text(value));
        Object existing = lookup(HANDLES, value);
        if (existing instanceof BrowserFile file) return file;
        if (existing != null) throw new IllegalStateException("Invalid native file mapping");
        BrowserFile file = new BrowserFile(value);
        remember(HANDLES, value, file);
        return file;
    }

    private record BrowserFile(JSObject value) implements FormData.File {
        @Override public String name() { return fileName(value); }
        @Override public String type() { return fileType(value); }
        @Override public long size() { return exactLong(fileSize(value), false); }
        @Override public long lastModified() { return exactLong(fileModified(value), true); }
        @Override public Promise<byte[]> readBytes(int maxBytes) {
            if (maxBytes < 0 || maxBytes > MAX_READ_BYTES) {
                throw new IllegalArgumentException("File read limit must be between 0 and " + MAX_READ_BYTES);
            }
            if (size() > maxBytes) return Promise.rejected(new IllegalArgumentException("File exceeds the requested byte limit"));
            return Promise.create(resolver -> read(value, maxBytes, (bytes, error, overLimit) -> {
                if (overLimit) {
                    resolver.reject(new IllegalArgumentException("File exceeds the requested byte limit"));
                } else if (bytes == null) {
                    resolver.reject(ReactError.fromNative(error));
                } else {
                    int length = byteLength(bytes);
                    // Verify before Java allocation even if a host adapter replaces arrayBuffer.
                    if (length > maxBytes) {
                        resolver.reject(new IllegalArgumentException("File exceeds the requested byte limit"));
                        return;
                    }
                    byte[] result = new byte[length];
                    for (int i = 0; i < length; i++) result[i] = byteAt(bytes, i);
                    resolver.resolve(result);
                }
            }));
        }
    }

    private static long exactLong(double value, boolean signed) {
        if (!safeInteger(value) || (!signed && value < 0))
            throw new IllegalStateException("File metadata is not an exact integer");
        return (long) value;
    }

    @JSBody(params = "value", script = "return Number.isSafeInteger(value);")
    private static native boolean safeInteger(double value);

    @JSFunctor interface Read extends JSObject { void done(JSObject bytes, JSObject error, boolean overLimit); }
    @JSBody(params = {"file", "limit", "done"}, script = """
        // Check before invoking native I/O. A real File is immutable, so its size cannot grow.
        if (file.size > limit) { done(null, null, true); return; }
        Promise.resolve().then(function() { return file.arrayBuffer(); }).then(function(buffer) {
            var bytes = null, overLimit = false;
            try {
                // Intrinsic brand check accepts cross-realm ArrayBuffers without trusting an
                // arbitrary object's byteLength getter. Detached buffers fail conversion.
                var length = Object.getOwnPropertyDescriptor(ArrayBuffer.prototype, 'byteLength').get.call(buffer);
                overLimit = length > limit;
                if (!overLimit) bytes = new Int8Array(buffer);
            } catch (error) { done(null, error, false); return; }
            // Do not catch an exception from a Java completion as a second native read failure.
            done(bytes, null, overLimit);
        }, function(error) { done(null, error, false); });
        """) private static native void read(JSObject file, int limit, Read done);
    @JSBody(script = "return new WeakMap();") private static native JSObject weakMap();
    @JSBody(params = {"handles", "value"}, script = "return handles.get(value) || null;") private static native Object lookup(JSObject handles, JSObject value);
    @JSBody(params = {"handles", "value", "file"}, script = "handles.set(value, file);") private static native void remember(JSObject handles, JSObject value, Object file);
    @JSBody(params = "value", script = "return typeof value === 'string';") private static native boolean isText(JSObject value);
    @JSBody(params = "value", script = "return value;") private static native String text(JSObject value);
    @JSBody(params = "file", script = "return file.name;") private static native String fileName(JSObject file);
    @JSBody(params = "file", script = "return file.type;") private static native String fileType(JSObject file);
    @JSBody(params = "file", script = "return file.size;") private static native double fileSize(JSObject file);
    @JSBody(params = "file", script = "return file.lastModified;") private static native double fileModified(JSObject file);
    @JSBody(params = "bytes", script = "return bytes.length;") private static native int byteLength(JSObject bytes);
    @JSBody(params = {"bytes", "index"}, script = "return bytes[index];") private static native byte byteAt(JSObject bytes, int index);
}
