package jx;

/** Explicit portable schema for typed server-function values or client props.
 * A string is carried inside React's actual Flight protocol; Java objects never
 * cross runtime generations. This first transport supports at most 65,536 UTF-16
 * code units per encoded value, independently of the host's stricter byte limits.
 *
 * <p>Implementations must be immutable, pure and deterministic. Decode must validate
 * every untrusted field and reject incompatible/malformed input. Change schema()
 * whenever its representation becomes incompatible. Null values are supported only
 * when explicitly represented by this codec; the encoded string itself is never null.
 * Resources, identities, credentials and closures are not portable values. This is
 * not an automatic serializer for every value supported by React. */
public interface WireCodec<T> {
    int MAX_CHARACTERS = 65_536;
    String schema();
    String encode(T value);
    T decode(String payload);
}
