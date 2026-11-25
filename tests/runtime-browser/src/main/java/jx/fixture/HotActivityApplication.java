package jx.fixture;

import jx.*;
import jx.react.React;
import org.teavm.jso.JSBody;

/** Focused lifecycle/checkpoint consumer. Render logging instruments discarded work only. */
public final class HotActivityApplication {
    private HotActivityApplication() {}
    private static final class Gate {
        private Promise<Void> promise;
        private Promise.Resolver<Void> resolver;
        void start() { promise = Promise.create(created -> resolver = created); }
        Promise<Void> promise() {
            if (promise == null) throw new IllegalStateException("Gate owner has not started");
            return promise;
        }
        void stop() {
            Promise.Resolver<Void> current = resolver;
            resolver = null;
            if (current != null) current.resolve(null);
        }
    }
    private static final Gate GATE = new Gate();
    private static final ComponentType<Void> COUNTER = new ComponentType<>(
            "hot.ActivityCounter", "activity-counter:state,effect:1", ignored -> {
        State<Integer> count = Hooks.useState(0);
        Hooks.useEffect(() -> {
            report("counter-setup", count.value());
            return () -> report("counter-cleanup", count.value());
        }, Dependencies.none());
        return button("activity-counter", "Counter " + count.value(), () -> count.update(value -> value + 1));
    });
    private static final ComponentType<Void> PENDING = new ComponentType<>(
            "hot.PendingCounter", "pending-counter:state,transition,layout,use:1", ignored -> {
        State<Integer> count = Hooks.useState(0);
        TransitionState transition = Hooks.useTransition();
        Hooks.useLayoutEffect(() -> { report("pending-commit", count.value()); return null; }, Dependencies.of(count.value()));
        report("pending-render", count.value());
        if (count.value() == 99) Hooks.use(GATE.promise());
        return Views.element("section", Attributes.create(),
                button("pending-counter", "Pending counter " + count.value(), () -> count.update(value -> value + 1)),
                button("start-pending", "Start suspended update", () -> transition.start(() -> count.set(99))),
                Views.element("output", Attributes.create().attr("id", "pending-status"), transition.pending() ? "pending" : "idle"));
    });
    private static final ComponentType<Void> APP = new ComponentType<>(
            "hot.ActivityApplication", "activity-app:state,state,state,effect:1", ignored -> {
        State<Boolean> visible = Hooks.useState(true);
        State<Boolean> mounted = Hooks.useState(true);
        State<Integer> pulse = Hooks.useState(0);
        Hooks.useEffect(() -> { GATE.start(); return GATE::stop; }, Dependencies.none());
        return Views.element("main", Attributes.create(),
                button("activity-hide", "Hide activity", () -> visible.set(false)),
                button("activity-show", "Show activity", () -> visible.set(true)),
                button("activity-remove", "Remove counter", () -> mounted.set(false)),
                button("activity-remount", "Remount counter", () -> mounted.set(true)),
                button("activity-pulse", "Urgent sibling update", () -> pulse.update(value -> value + 1)),
                Views.element("output", Attributes.create().attr("id", "activity-mode"), visible.value() ? "visible" : "hidden"),
                Views.element("output", Attributes.create().attr("id", "activity-pulse-value"), pulse.value()),
                React.activity(visible.value(), mounted.value() ? Views.component(COUNTER, null, "kept") : null),
                React.suspense(Views.element("p", Attributes.create().attr("id", "pending-fallback"), "Waiting"),
                        Views.component(PENDING, null, "pending")));
    });
    public static void main() { React.mountStrict("root", APP, null); }
    private static View button(String id, String text, Runnable action) {
        return Views.element("button", Attributes.create().attr("id", id).on("onClick", event -> action.run()), text);
    }
    @JSBody(params = {"kind", "value"}, script = "if (!globalThis.hotActivityEvents) globalThis.hotActivityEvents = []; globalThis.hotActivityEvents.push({kind: kind, value: value});")
    private static native void report(String kind, int value);
}
