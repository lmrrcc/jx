package jx;

/** A borrowed native binary identity within one JavaScript generation. Repeated
 * adaptation of the same native object returns the same handle; distinct objects
 * remain distinct. Retaining a view also retains its backing buffer, which may
 * be larger than the exposed span. The API exposes
 * only the object's byte span, never a view's possibly pooled backing buffer.
 * Use on the JavaScript runtime thread. This is not portable checkpoint data. */
public interface BinaryValue {
    enum Kind { ARRAY_BUFFER, UINT8_ARRAY }
    Kind kind();
    /** Current span length; detached buffers, out-of-bounds resized views and
     * spans above 8 MiB fail explicitly. Native resizes are observed on every call. */
    int byteLength();
    /** Returns a fresh owned copy. The caller's ceiling must be between zero and
     * 8 MiB and is checked against the current span before allocating the copy. */
    byte[] readBytes(int maxBytes);
    /** Reads a byte as an unsigned integer, with an index relative to this span. */
    int unsignedByte(int index);
    /** Changes one byte. Index and value (0..255) are checked before mutation.
     * Native aliases observe the write; no React update is scheduled. Call only
     * from handlers/effects, never during rendering. */
    void setUnsignedByte(int index, int value);
}
