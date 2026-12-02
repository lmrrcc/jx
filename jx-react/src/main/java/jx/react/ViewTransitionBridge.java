package jx.react;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import jx.react.ViewTransitions.ClassValue;
import jx.Promise;
import jx.Ref;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;
import static jx.react.ViewTransitions.*;

/** Conversion at the public React/WAAPI boundary. Weak associations are generation-local. */
final class ViewTransitionBridge {
    private static final JSObject NAMES = weakMap(), NAME_TOKENS = weakMap(), INSTANCES = weakMap(),
            ANIMATIONS = weakMap(), REFS = weakMap();
    private ViewTransitionBridge() {}
    @JSFunctor interface Cleanup extends JSObject { void run(); }
    @JSFunctor interface Callback extends JSObject { Cleanup run(JSObject instance, String[] types); }
    @JSFunctor interface Attach extends JSObject { void set(JSObject instance); }
    @JSFunctor interface Settled extends JSObject { void run(JSObject value); }

    static JSObject props(Options options) {
        JSObject result = object();
        if (options.name() != null) set(result, "name", name(options.name()));
        Classes classes = options.classes();
        putClass(result, "default", classes.defaultClass());
        putClass(result, "enter", classes.enter()); putClass(result, "exit", classes.exit());
        putClass(result, "update", classes.update()); putClass(result, "share", classes.share());
        Events events = options.events();
        putHandler(result, "onEnter", events.onEnter()); putHandler(result, "onExit", events.onExit());
        putHandler(result, "onUpdate", events.onUpdate()); putHandler(result, "onShare", events.onShare());
        if (options.ref() != null) set(result, "ref", ref(options.ref()));
        return result;
    }
    private static JSObject name(Name name) {
        if (name instanceof TextName text) return Interop.text(text.cssName());
        IdentityName token = (IdentityName) name;
        JSObject existing = nativeLookup(NAMES, token);
        if (existing != null) return existing;
        JSObject value = nameObject(token.cssName());
        nativeRemember(NAMES, token, value); remember(NAME_TOKENS, value, token);
        return value;
    }
    static Name instanceName(JSObject instance) {
        JSObject value = part(instance, "name");
        if (isString(value)) return new TextName(string(value));
        Object token = lookup(NAME_TOKENS, value);
        if (token instanceof IdentityName identity) return identity;
        throw new IllegalStateException("React returned an unknown ViewTransition name token");
    }
    private static void putClass(JSObject props, String property, ClassValue classes) {
        if (classes == null) return;
        if (classes instanceof FixedClass fixed) { set(props, property, Interop.text(fixed.value())); return; }
        JSObject dictionary = object();
        for (TypeClass entry : ((ClassesByType) classes).entries()) set(dictionary, entry.type(), Interop.text(entry.value()));
        set(props, property, dictionary);
    }
    private static void putHandler(JSObject props, String property, Handler handler) {
        if (handler == null) return;
        set(props, property, callback((nativeInstance, types) -> {
            Runnable cleanup = handler.handle(instance(nativeInstance), List.copyOf(Arrays.asList(types)));
            return cleanup == null ? null : cleanup::run;
        }));
    }
    private static Instance instance(JSObject value) {
        Object previous = lookup(INSTANCES, value);
        if (previous instanceof Instance instance) return instance;
        if (previous != null) throw new IllegalStateException("Invalid ViewTransition instance mapping");
        Instance result = new Instance(value); remember(INSTANCES, value, result); return result;
    }
    private static JSObject ref(Ref<Instance> ref) {
        JSObject previous = nativeLookup(REFS, ref);
        if (previous != null) return previous;
        JSObject callback = reference(value -> ref.set(value == null ? null : instance(value)));
        nativeRemember(REFS, ref, callback); return callback;
    }
    static Animation animate(JSObject pseudo, List<Keyframe> frames, Timing timing) {
        JSObject keyframes = array();
        for (Keyframe frame : frames) {
            JSObject value = object();
            for (CssProperty property : frame.properties()) {
                JSObject css = switch (property.value()) {
                    case CssText text -> Interop.text(text.value());
                    case CssNumber number -> Interop.number(number.value());
                };
                set(value, property.name(), css);
            }
            number(value, "offset", frame.offset()); text(value, "easing", frame.easing());
            keyword(value, "composite", frame.composite()); append(keyframes, value);
        }
        JSObject options = object();
        number(options, "duration", timing.duration()); number(options, "delay", timing.delay());
        number(options, "endDelay", timing.endDelay()); number(options, "iterations", timing.iterations());
        number(options, "iterationStart", timing.iterationStart());
        keyword(options, "direction", timing.direction()); keyword(options, "fill", timing.fill());
        keyword(options, "composite", timing.composite()); text(options, "easing", timing.easing());
        text(options, "id", timing.id());
        return animation(animateNative(pseudo, keyframes, options));
    }
    private static void number(JSObject object, String key, Double value) { if (value != null) set(object, key, Interop.number(value)); }
    private static void text(JSObject object, String key, String value) { if (value != null) set(object, key, Interop.text(value)); }
    private static void keyword(JSObject object, String key, Enum<?> value) {
        if (value != null) text(object, key, value.name().toLowerCase(Locale.ROOT).replace('_', '-'));
    }
    private static Animation animation(JSObject value) {
        Object previous = lookup(ANIMATIONS, value);
        if (previous instanceof Animation animation) return animation;
        if (previous != null) throw new IllegalStateException("Invalid animation mapping");
        Animation result = new Animation(value); remember(ANIMATIONS, value, result); return result;
    }
    static List<Animation> animations(JSObject pseudo) {
        JSObject[] nativeValues = animationsNative(pseudo);
        List<Animation> result = new ArrayList<>(nativeValues.length);
        for (JSObject value : nativeValues) result.add(animation(value));
        return List.copyOf(result);
    }
    static Promise<Animation> promise(Animation animation, String property) {
        return Promise.create(resolver -> observe(animation.nativeValue, property,
                ignored -> resolver.resolve(animation), failure -> resolver.reject(ReactError.fromNative(failure))));
    }
    @JSBody(script = "return new WeakMap();") private static native JSObject weakMap();
    @JSBody(script = "return Object.create(null);") private static native JSObject object();
    @JSBody(script = "return [];") private static native JSObject array();
    @JSBody(params = {"array", "value"}, script = "array.push(value);") private static native void append(JSObject array, JSObject value);
    @JSBody(params = {"object", "key", "value"}, script = "object[key] = value;") private static native void set(JSObject object, String key, JSObject value);
    @JSBody(params = {"object", "key"}, script = "return object[key];") static native JSObject part(JSObject object, String key);
    @JSBody(params = "value", script = "return typeof value === 'string';") private static native boolean isString(JSObject value);
    @JSBody(params = "value", script = "return value;") private static native String string(JSObject value);
    @JSBody(params = "cssName", script = "return Object.freeze({toString: function() { return cssName; }});") private static native JSObject nameObject(String cssName);
    @JSBody(params = {"map", "key"}, script = "return map.get(key) || null;") private static native Object lookup(JSObject map, JSObject key);
    @JSBody(params = {"map", "key", "value"}, script = "map.set(key, value);") private static native void remember(JSObject map, JSObject key, Object value);
    @JSBody(params = {"map", "key"}, script = "return map.get(key) || null;") private static native JSObject nativeLookup(JSObject map, Object key);
    @JSBody(params = {"map", "key", "value"}, script = "map.set(key, value);") private static native void nativeRemember(JSObject map, Object key, JSObject value);
    @JSBody(params = "callback", script = "return function(instance, types) { var cleanup = callback(instance, types); return cleanup === null ? undefined : function() { cleanup(); }; };") private static native JSObject callback(Callback callback);
    @JSBody(params = "attach", script = "return function(instance) { attach(instance); };") private static native JSObject reference(Attach attach);
    @JSBody(params = {"pseudo", "frames", "options"}, script = "return pseudo.animate(frames, options);") private static native JSObject animateNative(JSObject pseudo, JSObject frames, JSObject options);
    @JSBody(params = "pseudo", script = "return pseudo.getAnimations();") private static native JSObject[] animationsNative(JSObject pseudo);
    @JSBody(params = {"pseudo", "property"}, script = "return pseudo.getComputedStyle().getPropertyValue(property);") static native String computedStyle(JSObject pseudo, String property);
    @JSBody(params = {"animation", "command"}, script = "animation[command]();") static native void command(JSObject animation, String command);
    @JSBody(params = "animation", script = "return animation.playState;") static native String playState(JSObject animation);
    @JSBody(params = {"animation", "property", "success", "failure"}, script = "animation[property].then(success, failure);") private static native void observe(JSObject animation, String property, Settled success, Settled failure);
}
