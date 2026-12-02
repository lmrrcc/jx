package jx;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class DragEffectsContractTest {
    @Test void nativeDropKeywordsRoundTripWithoutCoercion() {
        assertEquals(List.of("none", "copy", "link", "move"),
            List.of(Event.DropEffect.NONE.keyword(), Event.DropEffect.COPY.keyword(),
                Event.DropEffect.LINK.keyword(), Event.DropEffect.MOVE.keyword()));
        assertSame(Event.DropEffect.NONE, Event.DropEffect.fromNative("none"));
        assertSame(Event.DropEffect.COPY, Event.DropEffect.fromNative("copy"));
        assertSame(Event.DropEffect.LINK, Event.DropEffect.fromNative("link"));
        assertSame(Event.DropEffect.MOVE, Event.DropEffect.fromNative("move"));
        assertNull(Event.DropEffect.fromNative(null));
        for (String invalid : List.of("", "COPY", "Copy", " copy", "copy ", "all", "uninitialized", "future")) {
            assertSame(Event.DropEffect.UNKNOWN, Event.DropEffect.fromNative(invalid), invalid);
        }
        assertThrows(IllegalArgumentException.class, Event.DropEffect.UNKNOWN::keyword);
    }

    @Test void nativeAllowedKeywordsRetainMixedCaseAndInitialValue() {
        var values = List.of(Event.EffectAllowed.NONE, Event.EffectAllowed.COPY,
            Event.EffectAllowed.COPY_LINK, Event.EffectAllowed.COPY_MOVE, Event.EffectAllowed.LINK,
            Event.EffectAllowed.LINK_MOVE, Event.EffectAllowed.MOVE, Event.EffectAllowed.ALL,
            Event.EffectAllowed.UNINITIALIZED);
        var keywords = List.of("none", "copy", "copyLink", "copyMove", "link", "linkMove",
            "move", "all", "uninitialized");
        assertEquals(keywords, values.stream().map(Event.EffectAllowed::keyword).toList());
        for (int index = 0; index < keywords.size(); index++) {
            assertSame(values.get(index), Event.EffectAllowed.fromNative(keywords.get(index)));
        }
        assertNull(Event.EffectAllowed.fromNative(null));
        for (String invalid : List.of("", "COPY", "copylink", "copy-link", "copyMove ", " ALL", "future")) {
            assertSame(Event.EffectAllowed.UNKNOWN, Event.EffectAllowed.fromNative(invalid), invalid);
        }
        assertThrows(IllegalArgumentException.class, Event.EffectAllowed.UNKNOWN::keyword);
        assertNotSame(Event.EffectAllowed.NONE, Event.EffectAllowed.UNINITIALIZED);
    }

    @Test void legacyAdapterStillCompilesAndRejectsUnsupportedReadsAndWrites() {
        Event legacy = new LegacyEvent();
        assertEquals("dragstart", legacy.type());
        legacy.preventDefault();
        assertTrue(legacy.defaultPrevented());
        assertThrows(UnsupportedOperationException.class, legacy::dropEffect);
        assertThrows(UnsupportedOperationException.class, legacy::effectAllowed);
        assertThrows(UnsupportedOperationException.class, () -> legacy.setDropEffect(Event.DropEffect.COPY));
        assertThrows(UnsupportedOperationException.class, () -> legacy.setEffectAllowed(Event.EffectAllowed.COPY_MOVE));
        // An unsupported adapter cannot silently accept a write, including invalid input.
        assertThrows(UnsupportedOperationException.class, () -> legacy.setDropEffect(null));
        assertThrows(UnsupportedOperationException.class, () -> legacy.setDropEffect(Event.DropEffect.UNKNOWN));
        assertThrows(UnsupportedOperationException.class, () -> legacy.setEffectAllowed(null));
        assertThrows(UnsupportedOperationException.class, () -> legacy.setEffectAllowed(Event.EffectAllowed.UNKNOWN));
    }

    /** Compiles the pre-existing event interface without implementing any new drag method. */
    private static final class LegacyEvent implements Event {
        private boolean prevented;
        public String type() { return "dragstart"; }
        public EventTarget target() { return null; }
        public EventTarget currentTarget() { return null; }
        public EventTarget relatedTarget() { return null; }
        public double timeStamp() { return 0; }
        public String targetValue() { return ""; }
        public boolean targetChecked() { return false; }
        public boolean shiftKey() { return false; }
        public boolean altKey() { return false; }
        public boolean ctrlKey() { return false; }
        public boolean metaKey() { return false; }
        public String key() { return ""; }
        public String code() { return ""; }
        public boolean repeat() { return false; }
        public int button() { return 0; }
        public int buttons() { return 0; }
        public double clientX() { return 0; }
        public double clientY() { return 0; }
        public double pageX() { return 0; }
        public double pageY() { return 0; }
        public int detail() { return 0; }
        public int pointerId() { return 0; }
        public String pointerType() { return ""; }
        public boolean isPrimary() { return false; }
        public double pressure() { return 0; }
        public double deltaX() { return 0; }
        public double deltaY() { return 0; }
        public int deltaMode() { return 0; }
        public List<Touch> touches() { return List.of(); }
        public List<Touch> changedTouches() { return List.of(); }
        public String data() { return ""; }
        public String transferData(String format) { return ""; }
        public void setTransferData(String format, String value) { throw new UnsupportedOperationException(); }
        public String animationName() { return ""; }
        public String propertyName() { return ""; }
        public double elapsedTime() { return 0; }
        public void preventDefault() { prevented = true; }
        public void stopPropagation() { }
        public boolean defaultPrevented() { return prevented; }
    }
}
