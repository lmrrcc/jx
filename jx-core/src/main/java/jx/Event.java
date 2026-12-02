package jx;

import java.util.List;

/**
 * Typed access to a React synthetic event, valid only while its handler runs.
 *
 * <p>One interface covers every event family. An accessor that does not apply to
 * the event at hand returns an empty string, zero, {@code false}, an empty list or,
 * for targets and absent drag effects, {@code null}. File snapshots and drag
 * effects require explicit adapter support. Values are read from the browser
 * event when the accessor is called, so read what you need inside the handler and
 * keep the values, not the event.
 */
public interface Event {
    /** One contact point of a touch event. */
    record Touch(int identifier, double clientX, double clientY) {}

    /** Browser drag feedback. NONE is a real transfer value, not absence.
     * UNKNOWN represents an unrecognized native value and cannot be assigned. */
    enum DropEffect {
        NONE("none"), COPY("copy"), LINK("link"), MOVE("move"), UNKNOWN(null);
        private final String keyword;
        DropEffect(String keyword) { this.keyword = keyword; }
        /** Standard browser spelling; UNKNOWN throws IllegalArgumentException. */
        public String keyword() {
            if (keyword == null) throw new IllegalArgumentException("Unknown drop effect cannot be assigned");
            return keyword;
        }
        /** Decodes a browser value; null denotes no drag transfer, not NONE.
         * Unrecognized non-null strings map to UNKNOWN without coercion. */
        public static DropEffect fromNative(String value) {
            if (value == null) return null;
            for (DropEffect effect : values()) if (value.equals(effect.keyword)) return effect;
            return UNKNOWN;
        }
    }

    /** Allowed drag operations. UNINITIALIZED is the browser's initial drag value;
     * UNKNOWN represents an unrecognized native value and cannot be assigned. */
    enum EffectAllowed {
        NONE("none"), COPY("copy"), COPY_LINK("copyLink"), COPY_MOVE("copyMove"),
        LINK("link"), LINK_MOVE("linkMove"), MOVE("move"), ALL("all"),
        UNINITIALIZED("uninitialized"), UNKNOWN(null);
        private final String keyword;
        EffectAllowed(String keyword) { this.keyword = keyword; }
        /** Standard browser spelling; UNKNOWN throws IllegalArgumentException. */
        public String keyword() {
            if (keyword == null) throw new IllegalArgumentException("Unknown allowed effect cannot be assigned");
            return keyword;
        }
        /** Decodes a browser value; null denotes no drag transfer. Unrecognized
         * non-null strings map to UNKNOWN; spellings are case-sensitive. */
        public static EffectAllowed fromNative(String value) {
            if (value == null) return null;
            for (EffectAllowed effect : values()) if (value.equals(effect.keyword)) return effect;
            return UNKNOWN;
        }
    }

    /** The event name without the {@code on} prefix, for example {@code click}. */
    String type();
    /** The element the event was dispatched to; never null for DOM events. */
    EventTarget target();
    /** The element whose handler is running. */
    EventTarget currentTarget();
    /** The other element of a focus or pointer transition, or null. */
    EventTarget relatedTarget();
    /** Milliseconds since the page's time origin. */
    double timeStamp();

    /** Whether the underlying event bubbles through the DOM. React's delegated
     * capture handlers can also observe events for which this is false. */
    default boolean bubbles() {
        throw new UnsupportedOperationException("This event adapter does not expose bubbling metadata");
    }

    /** Whether the native browser event's default action can be canceled.
     * React may still record a preventDefault call when this is false. */
    default boolean cancelable() {
        throw new UnsupportedOperationException("This event adapter does not expose cancellation metadata");
    }

    /** React's numeric dispatch phase: 0 none, 1 capture, 2 target, 3 bubble.
     * Read within the handler; do not infer the phase from currentTarget. */
    default int eventPhase() {
        throw new UnsupportedOperationException("This event adapter does not expose dispatch phase");
    }

    /** Browser-reported event provenance. Script-dispatched DOM events are
     * untrusted; this metadata does not authorize server-owned operations. */
    default boolean isTrusted() {
        throw new UnsupportedOperationException("This event adapter does not expose event provenance");
    }

    /** Shorthand for {@code target().value()}. */
    String targetValue();
    /** Shorthand for {@code target().checked()}. */
    boolean targetChecked();

    boolean shiftKey();
    boolean altKey();
    boolean ctrlKey();
    boolean metaKey();

    /** Keyboard: the key value, for example {@code Enter} or {@code a}. */
    String key();
    /** Keyboard: the physical key, for example {@code KeyA}. */
    String code();
    /** Keyboard: whether the key is being held down. */
    boolean repeat();

    /** Mouse and pointer: the button that changed; 0 is the main button. */
    int button();
    /** Mouse and pointer: the bit mask of buttons currently pressed. */
    int buttons();
    double clientX();
    double clientY();
    double pageX();
    double pageY();
    /** Mouse: the click count. */
    int detail();

    int pointerId();
    /** Pointer: {@code mouse}, {@code pen} or {@code touch}. */
    String pointerType();
    boolean isPrimary();
    double pressure();

    double deltaX();
    double deltaY();
    /** Wheel: 0 for pixels, 1 for lines, 2 for pages. */
    int deltaMode();

    /** Touch: all current contact points. */
    List<Touch> touches();
    /** Touch: the contact points that changed in this event. */
    List<Touch> changedTouches();

    /** Composition and input events: the text involved. */
    String data();
    /** Clipboard and drag events: the data stored under a format such as {@code text/plain}. */
    String transferData(String format);
    /** Clipboard and drag events: stores data under a format; ignored when the event carries no transfer. */
    void setTransferData(String format, String value);

    /** Captures an immutable ordered snapshot of the clipboard or drag transfer's files,
     * without reading their bytes. Call inside the handler: native transfer data can become
     * inaccessible after dispatch. The returned files remain usable after that dispatch and
     * retain their native immutable data within this TeaVM generation; they cannot cross a
     * hot-reload checkpoint. Protected/empty stores and unrelated events produce an empty list.
     * {@code maxFiles} is a nonnegative application budget, checked before copying any file;
     * a negative budget or larger selection throws IllegalArgumentException, without truncation.
     * Existing event adapters must explicitly implement this additive capability. */
    default List<FormData.File> transferFiles(int maxFiles) {
        throw new UnsupportedOperationException("This event adapter does not expose transfer files");
    }

    /** Reads the drag transfer's current feedback while this handler runs.
     * Returns null for an event without dataTransfer (including clipboard events),
     * NONE for the native "none" value, or UNKNOWN for an unrecognized value.
     * Existing adapters must implement this additive capability explicitly. */
    default DropEffect dropEffect() {
        throw new UnsupportedOperationException("This event adapter does not expose drag effects");
    }
    /** Requests native drag feedback during this handler. This does not accept a drop:
     * use preventDefault where required, and the selected operation must be allowed
     * by the browser's drag store. The browser owns validity and completion.
     * Null throws NullPointerException and UNKNOWN throws IllegalArgumentException
     * before any native write; an unrelated event throws IllegalStateException.
     * Existing adapters without support throw UnsupportedOperationException. */
    default void setDropEffect(DropEffect value) {
        throw new UnsupportedOperationException("This event adapter does not expose drag effects");
    }
    /** Reads allowed drag operations during this handler; null means no dataTransfer,
     * not NONE or UNINITIALIZED. Unrecognized values return UNKNOWN. */
    default EffectAllowed effectAllowed() {
        throw new UnsupportedOperationException("This event adapter does not expose drag effects");
    }
    /** Requests the allowed operations during a dragstart handler. The native setter
     * leaves the value unchanged in read-only/protected stores; read effectAllowed()
     * for the actual value. JX does not emulate a successful write or retain an event.
     * Null/UNKNOWN/no-transfer/unsupported-adapter errors match setDropEffect. */
    default void setEffectAllowed(EffectAllowed value) {
        throw new UnsupportedOperationException("This event adapter does not expose drag effects");
    }

    String animationName();
    /** Transition events: the CSS property that finished. */
    String propertyName();
    /** Animation and transition events: seconds the effect has been running. */
    double elapsedTime();

    void preventDefault();
    void stopPropagation();
    boolean defaultPrevented();

    /** React's indication that preventDefault was called. This can be true even
     * when a noncancelable native event still performs its default action.
     * Existing adapters inherit their defaultPrevented contract. */
    default boolean isDefaultPrevented() { return defaultPrevented(); }

    /** Whether stopPropagation was called on this React dispatch object.
     * Stopping propagation does not imply default prevention. */
    default boolean isPropagationStopped() {
        throw new UnsupportedOperationException("This event adapter does not expose propagation state");
    }
}
