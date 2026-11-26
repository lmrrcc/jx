package jx.fixture;

import java.util.Collections;
import jx.*;
import jx.react.React;
import jx.react.ReactTesting;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;

/** Public View/root consumer for construction capacity, failed plans, and root disposal. */
public final class HotBindingLimitsApplication {
    private static React.Root current;
    private static React.Root closed;
    private static final ComponentType<Void> COUNTER = new ComponentType<>("hot.BindingLimitCounter", "state,layout:1", ignored -> {
        State<Integer> count = Hooks.useState(0);
        event("render:" + count.value());
        Hooks.useLayoutEffect(() -> {
            event("layout");
            return () -> event("cleanup");
        }, Dependencies.none());
        return Views.element("button", Attributes.create().attr("data-testid", "limit-counter")
                .on("onClick", e -> count.update(value -> value + 1)), "Count " + count.value());
    });
    // This is exactly the same Java View before/after failure and after remount.
    private static final View RETAINED = Views.component(COUNTER, null);
    private static final View EXCESSIVE = new View.Items(Collections.nCopies(4097, RETAINED), true);
    private static final View SMALL = new View.Items(Collections.nCopies(2, RETAINED), true);
    private static final ComponentType<Boolean> ATTEMPT = new ComponentType<>("hot.BindingLimitAttempt", "no-hooks:1", excessive ->
            excessive ? EXCESSIVE : Views.element("section", Attributes.create().attr("data-testid", "small-retry"), SMALL));
    private static final ComponentType<Void> APP = new ComponentType<>("hot.BindingLimitApplication", "pulse,mode,attempt:1", ignored -> {
        State<Integer> pulse = Hooks.useState(0), mode = Hooks.useState(0), attempt = Hooks.useState(0);
        View attempted = mode.value() == 0 ? new View.Text("idle") : Views.component(ATTEMPT, mode.value() == 1);
        View boundary = React.boundary(attempted,
                failure -> Views.element("output", Attributes.create().attr("data-testid", "binding-limit-error"), failure.getMessage()));
        return Views.element("main", Attributes.create(),
                Views.element("section", Attributes.create().attr("data-testid", "warm-counter"), RETAINED),
                button("Pulse limit owner", () -> pulse.update(value -> value + 1)),
                button("Exceed binding capacity", () -> { mode.set(1); attempt.update(value -> value + 1); }),
                button("Retry small binding", () -> { mode.set(2); attempt.update(value -> value + 1); }),
                Views.element("output", Attributes.create().attr("data-testid", "limit-pulse"), pulse.value()),
                new View.Keyed(boundary, "attempt-" + attempt.value()));
    });
    public static void main() {
        export(action -> React.thenable(ReactTesting.act((Runnable) () -> {
            switch (action) {
                case "close" -> { closed = current; current.close(); current = null; }
                case "mount" -> mount();
                case "close-again" -> closed.close();
                default -> throw new IllegalArgumentException("Unknown root lifecycle action");
            }
        })));
        mount();
    }
    private static void mount() {
        if (current != null) throw new IllegalStateException("Fixture root already mounted");
        current = React.mountStrict("root", APP, null,
                React.RootOptions.defaults().withCaughtError(error -> caught(error.error().getMessage())));
    }
    private static View button(String text, Runnable action) {
        return Views.element("button", Attributes.create().on("onClick", e -> action.run()), text);
    }
    @JSFunctor private interface Action extends JSObject { JSObject run(String action); }
    @JSBody(params = "action", script = """
        globalThis.hotBindingLifecycle = function(name) {
            var previous = globalThis.IS_REACT_ACT_ENVIRONMENT;
            globalThis.IS_REACT_ACT_ENVIRONMENT = true;
            try {
                return action(name).then(function(value) {
                    globalThis.IS_REACT_ACT_ENVIRONMENT = previous; return value;
                }, function(error) {
                    globalThis.IS_REACT_ACT_ENVIRONMENT = previous; throw error;
                });
            } catch (error) { globalThis.IS_REACT_ACT_ENVIRONMENT = previous; throw error; }
        };
        """)
    private static native void export(Action action);
    @JSBody(params = "value", script = "(globalThis.hotLimitEvents ||= []).push(value);")
    private static native void event(String value);
    @JSBody(params = "value", script = "(globalThis.hotLimitCaught ||= []).push(value);")
    private static native void caught(String value);
}
