package jx;

/** A borrowed native binary identity within one JavaScript generation. Repeated
 * adaptation of the same native object returns the same handle; distinct objects
 * remain distinct. Retaining a view also retains its backing buffer, which may
 * be larger than the exposed span. The API exposes
 * only the object's byte span, never a view's possibly pooled backing buffer.
 * Use on the JavaScript runtime thread. This is not portable checkpoint data. */
public interface BinaryValue {
    enum Kind {
        ARRAY_BUFFER(1,"arraybuffer.v1"), UINT8_ARRAY(1,"uint8array.v1"),
        INT8_ARRAY(1,"int8array.v1"), UINT8_CLAMPED_ARRAY(1,"uint8clampedarray.v1"),
        INT16_ARRAY(2,"int16array.v1"), UINT16_ARRAY(2,"uint16array.v1"),
        INT32_ARRAY(4,"int32array.v1"), UINT32_ARRAY(4,"uint32array.v1"),
        FLOAT32_ARRAY(4,"float32array.v1"), FLOAT64_ARRAY(8,"float64array.v1"),
        BIGINT64_ARRAY(8,"bigint64array.v1"), BIGUINT64_ARRAY(8,"biguint64array.v1"),
        DATA_VIEW(1,"dataview.v1");
        private final int bytesPerElement;
        private final String wireTag;
        Kind(int bytesPerElement,String wireTag) { this.bytesPerElement=bytesPerElement; this.wireTag=wireTag; }
        /** Required factory byte-length alignment. ArrayBuffer and DataView operate
         * on bytes and therefore have alignment one. No endianness is implied. */
        public int bytesPerElement() { return bytesPerElement; }
        /** Stable native slot discriminator; the enclosing schema still owns the
         * complete field layout and its compatibility version. */
        public String wireTag() { return wireTag; }
    }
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
