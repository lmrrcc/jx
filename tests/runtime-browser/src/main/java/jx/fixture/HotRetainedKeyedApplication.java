package jx.fixture;

import java.util.List;
import jx.*;
import jx.react.React;
import org.teavm.jso.JSBody;

/** The same retained keyed descriptions move directly between sibling positions. */
public final class HotRetainedKeyedApplication {
    private record Props(String id) {}
    private static final ComponentType<Props> CHILD = new ComponentType<>("hot.RetainedKeyedChild", "state,layout:1", props -> {
        State<Integer> count = Hooks.useState(0);
        event("render:" + props.id() + ":" + count.value());
        Hooks.useLayoutEffect(() -> {
            event("layout:" + props.id());
            return () -> event("cleanup:" + props.id());
        }, Dependencies.none());
        return Views.element("button", Attributes.create().attr("data-testid", "keyed-child-" + props.id())
                .on("onClick", e -> count.update(value -> value + 1)), props.id() + ":" + count.value());
    });
    private static final ComponentType<Void> APP = new ComponentType<>("hot.RetainedKeyedApplication", "pulse,reverse,memo:1", ignored -> {
        State<Integer> pulse = Hooks.useState(0);
        State<Boolean> reverse = Hooks.useState(false);
        List<View> retained = Hooks.useMemo(() -> List.of(
                Views.component(CHILD, new Props("a"), "a"),
                Views.component(CHILD, new Props("b"), "b")), Dependencies.none());
        return Views.element("main", Attributes.create(),
                Views.element("button", Attributes.create().on("onClick", e -> pulse.update(value -> value + 1)), "Pulse keyed owner"),
                Views.element("button", Attributes.create().on("onClick", e -> reverse.update(value -> !value)), "Reverse keyed siblings"),
                Views.element("output", Attributes.create().attr("data-testid", "keyed-owner-pulse"), pulse.value()),
                reverse.value() ? List.of(retained.get(1), retained.get(0)) : retained);
    });
    public static void main() { React.mountStrict("root", APP, null); }
    @JSBody(params = "value", script = "(globalThis.hotKeyedEvents ||= []).push(value);")
    private static native void event(String value);
}
