package jx;

import java.util.Objects;

/** Validation shared by the two public, transport-independent contract descriptors. */
final class ServerContracts {
    private ServerContracts() {}
    static String id(String id) {
        if (!Objects.requireNonNull(id, "id").matches("[a-z][a-z0-9.-]{0,127}"))
            throw new IllegalArgumentException("Server function ID must be 1 to 128 lowercase letters, digits, dots or hyphens");
        return id;
    }
    static <T> WireCodec<T> codec(WireCodec<T> codec) {
        String schema = Objects.requireNonNull(Objects.requireNonNull(codec, "codec").schema(), "schema");
        if (schema.isBlank() || schema.length() > 128)
            throw new IllegalArgumentException("Wire schema must contain 1 to 128 characters");
        return codec;
    }
}
