package jx;

import java.util.Objects;

/** Public, portable props contract shared by a server and a client component.
 * The codec belongs in their shared JAR and must be pure and immutable. Only its
 * bounded string representation crosses Flight; this is not a serializer for
 * native elements, server references, resources or arbitrary Java objects.
 * Null props are accepted only when the codec explicitly represents them.
 * IDs and schema versions are public build metadata, never authorization.
 */
public record ClientPropsContract<P>(String id, WireCodec<P> props) {
    public ClientPropsContract {
        if (!Objects.requireNonNull(id, "id").matches("[a-z][a-z0-9.-]{0,127}"))
            throw new IllegalArgumentException("Invalid client component ID");
        props = ServerContracts.codec(props);
    }
    /** Encode one immutable props value. The encoded result is non-null and at
     * most {@link WireCodec#MAX_CHARACTERS} UTF-16 code units. Codec failures
     * propagate unchanged; no successful fallback is produced. */
    public String encode(P value) { return payload(props.encode(value)); }
    /** Validate the transport bound before decoding. Schema/ID agreement must
     * additionally be established by the native reference adapter. */
    public P decode(String encoded) { return props.decode(payload(encoded)); }
    private static String payload(String value) {
        Objects.requireNonNull(value, "Client props payload");
        if (value.length() > WireCodec.MAX_CHARACTERS)
            throw new IllegalArgumentException("Client props payload exceeds 65536 UTF-16 code units");
        return value;
    }
}
