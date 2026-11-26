package jx;

import java.util.List;

/**
 * A borrowed view of an element involved in an {@link Event}. Use it inside the
 * handler; it is not a general DOM handle and offers no mutation.
 * The built-in React adapter preserves reference identity for the same native
 * node, across target/currentTarget/relatedTarget and handlers in one TeaVM
 * generation. A replacement node has a new identity even if its HTML id is
 * unchanged. A retained Java reference retains that node; release it when its
 * owner is disposed, and never pass it through a hot-reload checkpoint.
 */
public interface EventTarget {
    /** The upper-case tag name for HTML elements, for example {@code INPUT}. */
    String tagName();
    /** The element id, or an empty string. */
    String id();
    /** The form control value, or an empty string. */
    String value();
    /** Whether a checkbox or radio is checked. */
    boolean checked();
    /** Captures the file input's current ordered selection without reading bytes. Call inside
     * the event handler; the returned immutable list and native File handles remain usable
     * after the input changes or is removed. An empty selection or a non-file target returns
     * an empty list. {@code maxFiles} is a nonnegative application budget checked before any
     * file is copied; negative or exceeded limits throw IllegalArgumentException, never return
     * a partial selection. Handles retain their native data in one TeaVM generation and are
     * not portable checkpoints. Existing adapters must implement this additive capability. */
    default List<FormData.File> files(int maxFiles) {
        throw new UnsupportedOperationException("This target adapter does not expose selected files");
    }
    /** An attribute value, or an empty string when absent. */
    String attribute(String name);
    /** Media elements: the playback position in seconds. */
    double currentTime();
    /** Media elements: whether playback is paused. */
    boolean paused();
}
