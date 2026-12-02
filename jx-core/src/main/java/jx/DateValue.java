package jx;

import java.time.Instant;
import java.util.Optional;

/** An identity-bearing, mutable native Date handle within one JavaScript generation.
 * The framework adapter returns the same handle for the same native Date and distinct
 * handles for distinct native Dates, including equal-valued dates. It borrows the date:
 * native aliases observe mutations in both directions. Retaining it retains that date.
 * Use only on the JavaScript runtime thread; this handle is not portable checkpoint data.
 * Mutations belong in event handlers or effects, never component rendering. */
public interface DateValue {
    /** Reads the current value as an immutable snapshot. Empty means native Invalid Date,
     * not null, absence or epoch. The Instant's identity is not the handle's identity. */
    Optional<Instant> instant();

    /** Sets the native Date to an exact millisecond instant within its inclusive range
     * of ±8,640,000,000,000,000 epoch milliseconds. Null, finer precision or overflow
     * fails before mutation. No render or state update is scheduled automatically. */
    void setInstant(Instant instant);

    /** Sets native Invalid Date explicitly. The same handle and all its aliases remain
     * valid; a subsequent setInstant restores a valid date. No render is scheduled. */
    void invalidate();
}
