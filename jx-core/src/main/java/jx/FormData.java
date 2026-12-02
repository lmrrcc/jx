package jx;

import java.util.List;
import java.util.Objects;

/** Read-only fields captured by a browser submission, supplied by React to a form action or
 * {@link FormStatus}. Names may repeat; iteration follows the submission's entry order.
 * The browser adapter and its file handles belong to one JavaScript/TeaVM generation and must
 * not be placed in portable hot-reload checkpoints. Retaining a handle retains its native data.
 * The three text methods remain available to existing adapters; typed enumeration is additive. */
public interface FormData {
    /** The first entry's text, or null if absent or a file. A later text entry with the same name
     * does not replace a first file entry. Use {@link #getValue} to distinguish file from absence. */
    String get(String name);
    /** Every text value for the name in entry order, omitting files. */
    List<String> getAll(String name);
    /** Whether any text or file entry has the name. */
    boolean has(String name);

    /** The first typed value, or null if absent. A null name is rejected. */
    default Value getValue(String name) {
        Objects.requireNonNull(name, "name");
        for (Entry entry : entries()) if (entry.name().equals(name)) return entry.value();
        return null;
    }

    /** Immutable snapshot of all values with this name, including files and duplicates. */
    default List<Value> getAllValues(String name) {
        Objects.requireNonNull(name, "name");
        return entries().stream().filter(entry -> entry.name().equals(name)).map(Entry::value).toList();
    }

    /** Immutable snapshot of all entries in submission order. Files remain borrowed immutable
     * browser file handles; their bytes are not loaded by enumeration. Existing text-only
     * adapters need to implement this capability explicitly: the default throws rather than
     * fabricate a complete list from text-only queries. */
    default List<Entry> entries() {
        throw new UnsupportedOperationException("This FormData adapter does not expose typed entries");
    }

    /** A string or a browser file, without an untyped payload. */
    sealed interface Value permits Text, File {}

    /** A non-null text value; empty strings are preserved. */
    record Text(String value) implements Value {
        public Text { Objects.requireNonNull(value, "value"); }
    }

    /** One entry. Empty names and duplicate names are valid; neither member may be null. */
    record Entry(String name, Value value) {
        public Entry { Objects.requireNonNull(name, "name"); Objects.requireNonNull(value, "value"); }
    }

    /** Read-only file data. The browser implementation wraps an immutable native File and keeps
     * stable Java handle identity for that File within one TeaVM generation. Other adapters must
     * honor the same immutable-data contract; their handle identity is implementation-defined.
     * Metadata is untrusted user input, not a filesystem path or validated content type.
     * Large files remain inspectable even when they exceed the whole-file reading limit.
     * No slicing, streaming, cancellation, upload, or checkpoint serialization is implied. */
    non-sealed interface File extends Value {
        /** JX's whole-file read ceiling, independent of the native File API's capabilities. */
        int MAX_READ_BYTES = 8 * 1024 * 1024;
        String name();
        /** Browser-reported MIME type, possibly empty. */
        String type();
        /** Nonnegative byte count. The browser adapter rejects non-integral metadata or values
         * outside JavaScript's exact safe-integer range with IllegalStateException. */
        long size();
        /** Browser-reported Unix epoch milliseconds, including valid negative timestamps.
         * The same safe-integer validation as {@link #size()} applies. */
        long lastModified();

        /** Reads on the browser thread. Every successful call returns a fresh byte array owned by
         * its caller; mutating it cannot change the file or another read. {@code maxBytes} must be
         * in 0..MAX_READ_BYTES (zero permits an empty file), otherwise this method throws
         * IllegalArgumentException before starting work. A file exceeding the limit rejects the
         * returned promise without reading; native read failures also reject. The result's size
         * is checked before a Java byte array is allocated. Native arrayBuffer work cannot be
         * canceled through this API; its allocation is bounded by the verified immutable size. */
        Promise<byte[]> readBytes(int maxBytes);
    }
}
