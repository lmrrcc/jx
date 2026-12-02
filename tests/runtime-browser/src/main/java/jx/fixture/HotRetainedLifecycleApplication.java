package jx.fixture;

import jx.*;
import jx.react.React;
import org.teavm.jso.JSBody;

/** Construction-cache witnesses only: no checkpoint capture or speculative-state promotion. */
public final class HotRetainedLifecycleApplication {
    private record ChildProps(int version) {}
    private record OwnerProps(int version, int pulse) {}
    private static final class Gate {
        private Promise.Resolver<Boolean> resolver;
        private final Promise<Boolean> promise = Promise.create(value -> resolver = value);
        void release() { resolver.resolve(true); }
    }
    private static final Gate GATE = new Gate();
    private static final ComponentType<ChildProps> CHILD = new ComponentType<>("hot.LifecycleChild", "state,layout:1", props -> {
        State<Integer> count = Hooks.useState(0);
        String value = props.version() + ":" + count.value();
        event("child:render:" + value);
        Hooks.useLayoutEffect(() -> {
            event("child:layout:" + value);
            return () -> event("child:cleanup:" + value);
        }, Dependencies.none());
        return Views.element("button", Attributes.create().attr("data-testid", "lifecycle-child")
                .on("onClick", e -> count.update(previous -> previous + 1)), value);
    });
    private static final ComponentType<OwnerProps> HIDDEN_OWNER = new ComponentType<>("hot.HiddenRetainedOwner", "memo:1", props -> {
        View retained = Hooks.useMemo(() -> Views.component(CHILD, new ChildProps(props.version())), Dependencies.of(props.version()));
        event("owner:render:" + props.version() + ":" + props.pulse());
        return Views.element("section", Attributes.create(),
                output("hidden-owner-value", props.version() + ":" + props.pulse()), retained);
    });
    private static final ComponentType<Void> HIDDEN_APP = new ComponentType<>("hot.HiddenRetainedApplication", "visible,version,pulse:1", ignored -> {
        State<Boolean> visible = Hooks.useState(true);
        State<Integer> version = Hooks.useState(0), pulse = Hooks.useState(0);
        return Views.element("main", Attributes.create(),
                button("Hide retained activity", e -> visible.set(false)),
                button("Show retained activity", e -> visible.set(true)),
                button("Replace hidden memo", e -> version.update(n -> n + 1)),
                button("Pulse hidden owner", e -> pulse.update(n -> n + 1)),
                output("activity-visible", visible.value().toString()),
                React.activity(visible.value(), Views.component(HIDDEN_OWNER, new OwnerProps(version.value(), pulse.value()))));
    });
    private static final ComponentType<Void> SUSPENDER = new ComponentType<>("hot.RetainedGate", "use-promise:1", ignored -> {
        event("gate:render");
        Hooks.use(GATE.promise);
        return output("released-gate", "released");
    });
    private static final ComponentType<Void> ABORTED_APP = new ComponentType<>("hot.AbortedRetainedApplication", "show,pulse,memo:1", ignored -> {
        State<Boolean> show = Hooks.useState(false);
        State<Integer> pulse = Hooks.useState(0);
        View retained = Hooks.useMemo(() -> Views.component(CHILD, new ChildProps(7)), Dependencies.none());
        View body = show.value()
                ? Views.element("section", Attributes.create(), retained, Views.component(SUSPENDER, null))
                : output("aborted-idle", "idle");
        return Views.element("main", Attributes.create(),
                button("Start retained transition", e -> React.startTransition(() -> show.set(true))),
                button("Cancel retained transition", e -> show.set(false)),
                button("Release retained gate", e -> GATE.release()),
                button("Mount retained value", e -> show.set(true)),
                button("Pulse retained owner", e -> pulse.update(n -> n + 1)),
                output("retained-pulse", pulse.value()),
                React.suspense(output("retained-pending", "pending"), body));
    });
    public static void main() {
        React.mountStrict("root", scenario().equals("hidden") ? HIDDEN_APP : ABORTED_APP, null);
    }
    private static View button(String label, EventHandler action) {
        return Views.element("button", Attributes.create().on("onClick", action), label);
    }
    private static View output(String id, Object value) {
        return Views.element("output", Attributes.create().attr("data-testid", id), value);
    }
    @JSBody(script = "return new URLSearchParams(location.search).get('scenario') || 'hidden';")
    private static native String scenario();
    @JSBody(params = "value", script = "(globalThis.hotRetainedEvents ||= []).push(value);")
    private static native void event(String value);
}
