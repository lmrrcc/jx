package jx.react;

import jx.FormData;
import jx.Promise;
import java.util.Objects;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;

/** Native immutable File ownership stays within this TeaVM generation. */
final class BrowserFiles {
    private static final JSObject HANDLES = weakMap();
    private static final JSObject ENVELOPES = weakMap(), RECEIVED = weakMap();
    private BrowserFiles() {}

    static FormData.File create(byte[] contents, String name, String type, long modified) {
        contents = Objects.requireNonNull(contents, "File contents");
        name = Objects.requireNonNull(name, "File name");
        type = Objects.requireNonNull(type, "File type");
        if (contents.length > FormData.File.MAX_READ_BYTES || name.length() > 1024 || type.length() > 256)
            throw new IllegalArgumentException("File contents or metadata exceeds its creation limit");
        if (modified < -9_007_199_254_740_991L || modified > 9_007_199_254_740_991L)
            throw new IllegalArgumentException("File timestamp must be an exact native safe integer");
        JSObject bytes = nativeBytes(contents.length);
        for (int i = 0; i < contents.length; i++) byteAt(bytes, i, Byte.toUnsignedInt(contents[i]));
        return borrow(create(bytes, name, type, (double) modified));
    }

    @JSBody(params = "size", script = "return new Uint8Array(size);")
    private static native JSObject nativeBytes(int size);
    @JSBody(params = {"bytes", "index", "value"}, script = "bytes[index] = value;")
    private static native void byteAt(JSObject bytes, int index, int value);
    @JSBody(params = {"bytes", "name", "type", "modified"},
            script = "return new File([bytes], name, {type:type,lastModified:modified});")
    private static native JSObject create(JSObject bytes, String name, String type, double modified);

    static FormData.File borrow(JSObject value) {
        requireFile(Objects.requireNonNull(value));
        if (value(value) instanceof FormData.File file) return file;
        throw new IllegalStateException("Native File did not produce a file handle");
    }
    static JSObject encode(FormData.File value, int limit) {
        if (!(Objects.requireNonNull(value, "Native file slot") instanceof BrowserFile file))
            throw new IllegalArgumentException("Native File slots require a framework native File handle");
        return encode(ENVELOPES, file.value(), limit);
    }
    static FormData.File decode(JSObject envelope, int limit) {
        return borrow(decode(RECEIVED, envelope, limit));
    }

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

    @JSBody(params = "file", script = """
        Object.getOwnPropertyDescriptor(File.prototype,'name').get.call(file);
        Object.getOwnPropertyDescriptor(File.prototype,'lastModified').get.call(file);
        Object.getOwnPropertyDescriptor(Blob.prototype,'size').get.call(file);
        """) private static native void requireFile(JSObject file);
    @JSBody(params = {"cache", "file", "limit"}, script = """
        var name = Object.getOwnPropertyDescriptor(File.prototype,'name').get.call(file);
        var modified = Object.getOwnPropertyDescriptor(File.prototype,'lastModified').get.call(file);
        var size = Object.getOwnPropertyDescriptor(Blob.prototype,'size').get.call(file);
        var type = Object.getOwnPropertyDescriptor(Blob.prototype,'type').get.call(file);
        if (!Number.isSafeInteger(size) || size < 0 || size > limit || name.length > 1024 ||
            type.length > 256 || !Number.isSafeInteger(modified))
          throw new TypeError('Native file metadata or size exceeds its contract');
        var result = cache.get(file);
        if (!result) { result = Object.freeze({blob:file, name:name, modified:modified}); cache.set(file,result); }
        return result;
        """) private static native JSObject encode(JSObject cache, JSObject file, int limit);
    @JSBody(params = {"cache", "envelope", "limit"}, script = """
        if (envelope === null || typeof envelope !== 'object' || Array.isArray(envelope)) throw new TypeError('Invalid native file envelope');
        var names = ['blob','name','modified'], keys = Reflect.ownKeys(envelope), values = [];
        if (keys.length !== names.length || keys.some(function(key) { return names.indexOf(key) < 0; }))
          throw new TypeError('Invalid native file envelope');
        names.forEach(function(name) {
          var field = Object.getOwnPropertyDescriptor(envelope,name);
          if (!field || !Object.prototype.hasOwnProperty.call(field,'value')) throw new TypeError('Native file accessors are not supported');
          values.push(field.value);
        });
        var blob = values[0], name = values[1], modified = values[2];
        var size = Object.getOwnPropertyDescriptor(Blob.prototype,'size').get.call(blob);
        var type = Object.getOwnPropertyDescriptor(Blob.prototype,'type').get.call(blob);
        if (!Number.isSafeInteger(size) || size < 0 || size > limit || typeof name !== 'string' ||
            name.length > 1024 || type.length > 256 || !Number.isSafeInteger(modified))
          throw new TypeError('Native file metadata or size exceeds its contract');
        var cached = cache.get(envelope);
        if (cached) {
          if (cached.blob !== blob || cached.name !== name || cached.modified !== modified)
            throw new TypeError('Native file payload changed after decoding');
          return cached.file;
        }
        var file = new File([blob], name, {type:type,lastModified:modified});
        cache.set(envelope,{blob:blob,name:name,modified:modified,file:file});
        return file;
        """) private static native JSObject decode(JSObject cache, JSObject envelope, int limit);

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
