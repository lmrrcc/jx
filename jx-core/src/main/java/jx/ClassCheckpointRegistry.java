package jx;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Immutable, explicitly declared class codecs available in a candidate development runtime.
 * Validation creates temporary candidate-generation state and validates its exact descriptor
 * schema; it never instantiates a component or retains decoded state. All descriptors and their
 * codecs must be safe to initialize before application startup. Codecs must obey the pure,
 * deterministic {@link StateCodec} contract because normal restoration decodes again.
 * Declare the same descriptor instances the candidate application renders; this explicit registry
 * does not discover or prove coverage of a dynamically constructed application tree.
 * Unknown identities reject rather than silently resetting captured state. */
public final class ClassCheckpointRegistry {
    private record Identity(String signature, String schema) {}
    private final Map<Identity,ClassComponentType<?,?,?>> types;

    /** Declares up to 4096 checkpointed descriptors. Duplicate signature/schema identities,
     * descriptors without a checkpoint and null entries are rejected, including duplicate
     * references to the same descriptor. The caller's list is not retained. */
    public ClassCheckpointRegistry(List<ClassComponentType<?,?,?>> descriptors) {
        Objects.requireNonNull(descriptors, "descriptors");
        if (descriptors.size() > 4096) throw new IllegalArgumentException("Class checkpoint registry exceeds 4096 entries");
        Map<Identity,ClassComponentType<?,?,?>> entries = new HashMap<>();
        for (ClassComponentType<?,?,?> type : descriptors) {
            Objects.requireNonNull(type, "descriptor");
            var checkpoint = type.checkpoint();
            if (checkpoint == null) throw new IllegalArgumentException("Class checkpoint registry requires checkpointed descriptors");
            var identity = new Identity(checkpoint.signature(), checkpoint.codec().schema());
            if (entries.putIfAbsent(identity, type) != null)
                throw new IllegalArgumentException("Duplicate class checkpoint signature/schema");
        }
        types = Map.copyOf(entries);
    }

    /** Decodes one bounded payload with the candidate codec and validates aggregate nullability,
     * field presence and field values. Throws for missing identity, malformed metadata, oversized
     * payload or invalid state; decoder exceptions propagate. It does not publish a checkpoint
     * or mutate a mounted component. Browser callers execute synchronously before teardown. */
    public void validate(String signature, String schema, String payload) {
        requireMetadata(signature, "signature"); requireMetadata(schema, "schema");
        Objects.requireNonNull(payload, "payload");
        if (payload.length() > 1048576) throw new IllegalArgumentException("Class checkpoint payload exceeds 1048576 UTF-16 units");
        ClassComponentType<?,?,?> type = types.get(new Identity(signature, schema));
        if (type == null) throw new IllegalArgumentException("Candidate has no declared class checkpoint signature/schema");
        validate(type, payload);
    }

    private static void requireMetadata(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank() || value.length() > 256)
            throw new IllegalArgumentException("Class checkpoint " + name + " must contain 1 to 256 characters");
    }

    private static <S> void validate(ClassComponentType<?,S,?> type, String payload) {
        S state = type.checkpoint().codec().decode(payload);
        type.validateState(state);
    }
}
