package jx.react;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import jx.Promise;
import jx.Ref;
import org.teavm.jso.JSObject;

/** Typed public React ViewTransition options and its browser animation handles.
 * React owns activation, scheduling and callback/cleanup timing. Handles are borrowed from
 * the current browser generation, never serializable/checkpoint values. */
public final class ViewTransitions {
    private ViewTransitions() {}

    /** A native string name or an object-identity sharing key. CSS names must be valid for
     * the host browser; automatic names are preferred except for shared-element transitions. */
    public sealed interface Name permits TextName, IdentityName { String cssName(); }
    public record TextName(String cssName) implements Name {
        public TextName { Objects.requireNonNull(cssName, "cssName"); }
    }
    /** Declare once and reuse on both sides of a shared transition. Two tokens with equal
     * CSS text are distinct React keys; they must not be mounted with colliding CSS names.
     * The same Java token maps to the same native object within one TeaVM generation.
     * React 19.3.1's public pseudo-element helpers do not resolve its escaped object-name CSS
     * selectors; use TextName when controlling pseudo animations. JX preserves native behavior. */
    public static final class IdentityName implements Name {
        private final String cssName;
        public IdentityName(String cssName) { this.cssName = Objects.requireNonNull(cssName, "cssName"); }
        @Override public String cssName() { return cssName; }
    }
    /** A literal class value (including auto/none) or a transition-type lookup table. */
    public sealed interface ClassValue permits FixedClass, ClassesByType {}
    public record FixedClass(String value) implements ClassValue {
        public FixedClass { Objects.requireNonNull(value, "value"); }
    }
    public record TypeClass(String type, String value) {
        public TypeClass { Objects.requireNonNull(type, "type"); Objects.requireNonNull(value, "value"); }
    }
    /** Immutable lookup entries; a "default" entry is the fallback when no type matches.
     * React combines matches in active-type order; any matching "none" suppresses animation.
     * Empty tables are valid. Duplicate keys are rejected; prototype-looking keys are ordinary
     * own keys in a prototype-free native dictionary. */
    public record ClassesByType(List<TypeClass> entries) implements ClassValue {
        public ClassesByType {
            entries = List.copyOf(entries);
            var keys = new HashSet<String>();
            for (TypeClass entry : entries)
                if (!keys.add(entry.type())) throw new IllegalArgumentException("Duplicate transition type: " + entry.type());
        }
    }
    /** Null members leave the corresponding native prop absent. */
    public record Classes(ClassValue defaultClass, ClassValue enter, ClassValue exit, ClassValue update, ClassValue share) {
        public static Classes defaults() { return new Classes(null, null, null, null, null); }
    }
    /** Called after the native transition is ready. Types is an immutable snapshot, possibly
     * empty. Return owned cleanup, or null for none. React invokes cleanup when the native
     * transition finishes (including skip); it is not a component-unmount effect. Exceptions
     * propagate unchanged through the native callback path; this adapter does not catch them. */
    @FunctionalInterface public interface Handler { Runnable handle(Instance instance, List<String> types); }
    public record Events(Handler onEnter, Handler onExit, Handler onUpdate, Handler onShare) {
        public static Events none() { return new Events(null, null, null, null); }
    }
    /** Native component props. Name/ref may be null; classes and events must be non-null.
     * Ref holds the same typed instance seen by callbacks, and is cleared on detach. */
    public record Options(Name name, Classes classes, Events events, Ref<Instance> ref) {
        public Options(Name name, Classes classes, Events events) { this(name, classes, events, null); }
        public Options { Objects.requireNonNull(classes, "classes"); Objects.requireNonNull(events, "events"); }
        public static Options defaults() { return new Options(null, Classes.defaults(), Events.none()); }
    }

    /** A stable wrapper for React's public instance; name object identity is preserved.
     * Pseudo-elements cease to represent active transition images after completion. Retain
     * only as long as needed; use the callback's cleanup to cancel owned animations. */
    public static final class Instance {
        private final Name name;
        private final PseudoElement group, imagePair, oldImage, newImage;
        Instance(JSObject nativeValue) {
            name = ViewTransitionBridge.instanceName(nativeValue);
            group = new PseudoElement(ViewTransitionBridge.part(nativeValue, "group"));
            imagePair = new PseudoElement(ViewTransitionBridge.part(nativeValue, "imagePair"));
            oldImage = new PseudoElement(ViewTransitionBridge.part(nativeValue, "old"));
            newImage = new PseudoElement(ViewTransitionBridge.part(nativeValue, "new"));
        }
        public Name name() { return name; }
        public PseudoElement group() { return group; }
        public PseudoElement imagePair() { return imagePair; }
        public PseudoElement oldImage() { return oldImage; }
        public PseudoElement newImage() { return newImage; }
    }

    public sealed interface CssValue permits CssText, CssNumber {}
    public record CssText(String value) implements CssValue {
        public CssText { Objects.requireNonNull(value, "value"); }
    }
    public record CssNumber(double value) implements CssValue {
        public CssNumber { finite(value, "CSS number"); }
    }
    /** A CSS camelCase or custom property in a keyframe; timing fields use their own typed slots. */
    public record CssProperty(String name, CssValue value) {
        public CssProperty {
            if (!Objects.requireNonNull(name).matches("(?:[a-zA-Z][a-zA-Z0-9]*|--[a-zA-Z0-9-]+)")
                    || List.of("offset", "easing", "composite", "__proto__", "constructor", "prototype").contains(name))
                throw new IllegalArgumentException("Invalid keyframe CSS property: " + name);
            Objects.requireNonNull(value, "value");
        }
        public CssProperty(String name, String value) { this(name, new CssText(value)); }
        public CssProperty(String name, double value) { this(name, new CssNumber(value)); }
    }
    public enum Composite { REPLACE, ADD, ACCUMULATE, AUTO }
    /** One Web Animations keyframe. Offset null means native distribution; otherwise [0,1].
     * The browser validates CSS/easing support. Properties are copied and duplicate names fail. */
    public record Keyframe(List<CssProperty> properties, Double offset, String easing, Composite composite) {
        public Keyframe(List<CssProperty> properties) { this(properties, null, null, null); }
        public Keyframe {
            properties = List.copyOf(properties);
            if (offset != null && (!Double.isFinite(offset) || offset < 0 || offset > 1))
                throw new IllegalArgumentException("Keyframe offset must be between 0 and 1");
            var names = new HashSet<String>();
            for (CssProperty property : properties)
                if (!names.add(property.name())) throw new IllegalArgumentException("Duplicate keyframe property: " + property.name());
        }
    }
    public enum Direction { NORMAL, REVERSE, ALTERNATE, ALTERNATE_REVERSE }
    public enum Fill { NONE, FORWARDS, BACKWARDS, BOTH, AUTO }
    /** Verified time-based Web Animations options. Null members use native defaults; null
     * duration is the native automatic duration. Times are milliseconds; delays may be
     * negative, duration/iterationStart/iterations may not. Infinite iterations are allowed
     * and require explicit cancellation. Scroll timelines/ranges are not offered by this binding. */
    public record Timing(Double duration, Double delay, Double endDelay, Double iterations, Double iterationStart,
            Direction direction, Fill fill, String easing, Composite composite, String id) {
        public Timing {
            if (duration != null) nonnegative(duration, "duration", false);
            if (delay != null) finite(delay, "delay");
            if (endDelay != null) finite(endDelay, "endDelay");
            if (iterations != null) nonnegative(iterations, "iterations", true);
            if (iterationStart != null) nonnegative(iterationStart, "iterationStart", false);
            if (composite == Composite.AUTO) throw new IllegalArgumentException("Animation composite cannot be auto");
        }
        public static Timing milliseconds(double duration) { return new Timing(duration, null, null, null, null, null, null, null, null, null); }
    }
    /** React's public pseudo-element methods; no private selector/scope fields are accessed. */
    public static final class PseudoElement {
        private final JSObject nativeValue;
        PseudoElement(JSObject nativeValue) { this.nativeValue = Objects.requireNonNull(nativeValue); }
        /** Starts an owned native animation. The input is snapshotted; offset ordering and
         * CSS/easing validity are checked by the browser. Keep the handle and cancel in cleanup. */
        public Animation animate(List<Keyframe> frames, Timing timing) {
            return ViewTransitionBridge.animate(nativeValue, List.copyOf(frames), Objects.requireNonNull(timing));
        }
        /** Snapshot of current native animations; handles retain native identity, not ownership. */
        public List<Animation> animations() { return ViewTransitionBridge.animations(nativeValue); }
        /** Native computed CSS property value; property uses CSS spelling, e.g. animation-name. */
        public String computedStyle(String property) { return ViewTransitionBridge.computedStyle(nativeValue, Objects.requireNonNull(property)); }
    }
    /** Time-based native Animation handle. cancel/close release an animation you own; handles
     * returned by animations() are borrowed until the application elects to control them.
     * Native finished/ready rejection is propagated, including AbortError after cancellation.
     * These handles and promises do not cross TeaVM generations. */
    public static final class Animation implements AutoCloseable {
        final JSObject nativeValue;
        Animation(JSObject nativeValue) { this.nativeValue = Objects.requireNonNull(nativeValue); }
        public void cancel() { ViewTransitionBridge.command(nativeValue, "cancel"); }
        @Override public void close() { cancel(); }
        public void finish() { ViewTransitionBridge.command(nativeValue, "finish"); }
        public void pause() { ViewTransitionBridge.command(nativeValue, "pause"); }
        public void play() { ViewTransitionBridge.command(nativeValue, "play"); }
        public void reverse() { ViewTransitionBridge.command(nativeValue, "reverse"); }
        public String playState() { return ViewTransitionBridge.playState(nativeValue); }
        public Promise<Animation> finished() { return ViewTransitionBridge.promise(this, "finished"); }
        public Promise<Animation> ready() { return ViewTransitionBridge.promise(this, "ready"); }
    }
    private static void finite(double value, String name) {
        if (!Double.isFinite(value)) throw new IllegalArgumentException(name + " must be finite");
    }
    private static void nonnegative(double value, String name, boolean infinity) {
        if (Double.isNaN(value) || value < 0 || !infinity && !Double.isFinite(value))
            throw new IllegalArgumentException(name + " must be nonnegative" + (infinity ? "" : " and finite"));
    }
}
