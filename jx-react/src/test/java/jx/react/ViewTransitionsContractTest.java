package jx.react;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static jx.react.ViewTransitions.*;
import static org.junit.jupiter.api.Assertions.*;

class ViewTransitionsContractTest {
    @Test void sharingTokensKeepIdentityWhileTextNamesUseValues() {
        var first = new IdentityName("shared");
        var second = new IdentityName("shared");
        assertNotEquals(first, second);
        assertEquals("shared", first.cssName());
        assertEquals(new TextName("shared"), new TextName("shared"));
        assertNotEquals(new TextName("shared"), first);
        assertThrows(NullPointerException.class, () -> new IdentityName(null));
        assertThrows(NullPointerException.class, () -> new TextName(null));
    }

    @Test void typeClassesSnapshotOrderAndRejectDuplicateOrNullEntries() {
        var entries = new ArrayList<>(List.of(new TypeClass("default", "auto"),
                new TypeClass("__proto__", "none"), new TypeClass("constructor", "custom")));
        var classes = new ClassesByType(entries);
        entries.clear();
        assertEquals(List.of(new TypeClass("default", "auto"),
                new TypeClass("__proto__", "none"), new TypeClass("constructor", "custom")), classes.entries());
        assertThrows(UnsupportedOperationException.class, () -> classes.entries().clear());
        assertThrows(IllegalArgumentException.class, () -> new ClassesByType(List.of(
                new TypeClass("type", "first"), new TypeClass("type", "second"))));
        assertThrows(NullPointerException.class, () -> new ClassesByType(null));
        var nullEntry = new ArrayList<TypeClass>();
        nullEntry.add(null);
        assertThrows(NullPointerException.class, () -> new ClassesByType(nullEntry));
        assertThrows(NullPointerException.class, () -> new TypeClass(null, "class"));
        assertThrows(NullPointerException.class, () -> new TypeClass("type", null));
        assertThrows(NullPointerException.class, () -> new FixedClass(null));
        assertTrue(new ClassesByType(List.of()).entries().isEmpty());
    }

    @Test void optionsAllowOmittedNativePropsButRequireTheirValueGroups() {
        var defaults = Options.defaults();
        assertNull(defaults.name());
        assertNull(defaults.ref());
        assertEquals(Classes.defaults(), defaults.classes());
        assertEquals(Events.none(), defaults.events());
        assertEquals(defaults, new Options(null, Classes.defaults(), Events.none(), null));
        assertThrows(NullPointerException.class, () -> new Options(null, null, Events.none()));
        assertThrows(NullPointerException.class, () -> new Options(null, Classes.defaults(), null));
        var name = new IdentityName("card");
        var options = new Options(name, Classes.defaults(), Events.none());
        assertSame(name, options.name());
    }

    @Test void keyframesSnapshotPropertiesAndReserveTimingFields() {
        var properties = new ArrayList<>(List.of(new CssProperty("opacity", 0.5),
                new CssProperty("transform", "translateX(1px)"), new CssProperty("--accent", "red")));
        var frame = new Keyframe(properties, 0.25, "linear", Composite.AUTO);
        properties.clear();
        assertEquals(List.of(new CssProperty("opacity", 0.5), new CssProperty("transform", "translateX(1px)"),
                new CssProperty("--accent", "red")), frame.properties());
        assertThrows(UnsupportedOperationException.class, () -> frame.properties().clear());
        assertThrows(IllegalArgumentException.class, () -> new Keyframe(List.of(
                new CssProperty("opacity", 0.0), new CssProperty("opacity", 1.0))));
        for (String invalid : List.of("offset", "easing", "composite", "__proto__", "constructor", "prototype", "", "font-size"))
            assertThrows(IllegalArgumentException.class, () -> new CssProperty(invalid, "value"), invalid);
        assertThrows(NullPointerException.class, () -> new CssProperty(null, "value"));
        assertThrows(NullPointerException.class, () -> new CssProperty("opacity", (CssValue) null));
        assertThrows(NullPointerException.class, () -> new CssText(null));
        assertThrows(NullPointerException.class, () -> new Keyframe(null));
        var nullProperty = new ArrayList<CssProperty>();
        nullProperty.add(null);
        assertThrows(NullPointerException.class, () -> new Keyframe(nullProperty));
    }

    @Test void offsetsAndCssNumbersRejectNonFiniteOrOutOfRangeValues() {
        assertNull(new Keyframe(List.of()).offset());
        assertEquals(0.0, new Keyframe(List.of(), 0.0, null, null).offset().doubleValue());
        assertEquals(1.0, new Keyframe(List.of(), 1.0, null, null).offset().doubleValue());
        for (double invalid : new double[] {-0.01, 1.01, Double.NaN, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY})
            assertThrows(IllegalArgumentException.class, () -> new Keyframe(List.of(), invalid, null, null));
        for (double invalid : new double[] {Double.NaN, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY})
            assertThrows(IllegalArgumentException.class, () -> new CssNumber(invalid));
        assertEquals(-5.0, new CssNumber(-5).value());
        assertEquals(Double.doubleToRawLongBits(-0.0), Double.doubleToRawLongBits(new CssNumber(-0.0).value()));
    }

    @Test void timingSeparatesFiniteDelaysAndDurationsFromUnboundedIterations() {
        var defaults = new Timing(null, null, null, null, null, null, null, null, null, null);
        assertNull(defaults.duration());
        assertEquals(0.0, Timing.milliseconds(0).duration().doubleValue());
        var forever = new Timing(10.0, -2.0, -3.0, Double.POSITIVE_INFINITY, 0.5,
                Direction.ALTERNATE, Fill.BOTH, "linear", Composite.ADD, "owned");
        assertEquals(Double.POSITIVE_INFINITY, forever.iterations().doubleValue());
        assertEquals(-2.0, forever.delay().doubleValue());
        assertEquals(-3.0, forever.endDelay().doubleValue());
        for (double invalid : new double[] {-1, Double.NaN, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY}) {
            assertThrows(IllegalArgumentException.class, () -> Timing.milliseconds(invalid));
            assertThrows(IllegalArgumentException.class, () -> new Timing(null, null, null, null, invalid,
                    null, null, null, null, null));
        }
        for (double invalid : new double[] {-1, Double.NaN, Double.NEGATIVE_INFINITY})
            assertThrows(IllegalArgumentException.class, () -> new Timing(null, null, null, invalid, null,
                    null, null, null, null, null));
        for (double invalid : new double[] {Double.NaN, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY}) {
            assertThrows(IllegalArgumentException.class, () -> new Timing(null, invalid, null, null, null,
                    null, null, null, null, null));
            assertThrows(IllegalArgumentException.class, () -> new Timing(null, null, invalid, null, null,
                    null, null, null, null, null));
        }
        assertThrows(IllegalArgumentException.class, () -> new Timing(null, null, null, null, null,
                null, null, null, Composite.AUTO, null));
    }
}
