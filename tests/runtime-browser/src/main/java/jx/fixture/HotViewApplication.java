package jx.fixture;

import java.util.List;
import jx.*;
import jx.react.React;
import jx.react.ReactDiagnostics;
import org.teavm.jso.JSBody;

/** Retained descriptions shared by distinct mounted forwarding components. */
public final class HotViewApplication {
    private static final Context<String> THEME = Hooks.createContext("outside");
    private static final ComponentType<Void> CHILD = new ComponentType<>("hot.ViewChild", "state,context,layout:1", ignored -> {
        State<Integer> count = Hooks.useState(0);
        String theme = Hooks.useContext(THEME);
        String snapshot = theme + ":" + count.value();
        event("render:" + snapshot);
        Hooks.useLayoutEffect(() -> {
            owner(ReactDiagnostics.captureOwnerStack());
            event("layout:" + snapshot);
            return () -> event("cleanup:" + snapshot);
        }, Dependencies.none());
        return Views.element("button", Attributes.create().attr("data-testid", "bound-counter")
                .on("onClick", e -> count.update(n -> n + 1)), snapshot);
    });
    private static final ComponentType<View> FORWARDER = new ComponentType<>("hot.ViewForwarder", "no-hooks:1", view -> view);
    private static final ComponentType<Void> APP = new ComponentType<>("hot.ViewApplication", "pulse,reverse,theme,memo:1", ignored -> {
        State<Integer> pulse = Hooks.useState(0);
        State<Boolean> reverse = Hooks.useState(false);
        State<String> theme = Hooks.useState("light");
        View retained = Hooks.useMemo(() -> {
            View child = Views.element("section", Attributes.create(), Views.component(CHILD, null));
            return portal() ? React.portal(React.documentBody(), child) : child;
        }, Dependencies.none());
        View first = Views.component(FORWARDER, retained, "first");
        View second = Views.component(FORWARDER, retained, "second");
        return THEME.provide(theme.value(), Views.element("main", Attributes.create(),
            Views.element("output", Attributes.create().attr("data-testid", "bound-pulse"), pulse.value()),
            button("Pulse binding owner", e -> pulse.update(n -> n + 1)),
            button("Reverse binding owners", e -> reverse.update(value -> !value)),
            button("Change binding context", e -> theme.set("dark")),
            reverse.value() ? List.of(second, first) : List.of(first, second)));
    });
    public static void main() { React.mountStrict("root", APP, null); }
    private static View button(String text, EventHandler action) {
        return Views.element("button", Attributes.create().on("onClick", action), text);
    }
    @JSBody(script = "return !!globalThis.hotBindingPortal;") private static native boolean portal();
    @JSBody(params = "value", script = "(globalThis.hotBindingEvents ||= []).push(value);")
    private static native void event(String value);
    @JSBody(params = "value", script = "(globalThis.hotBindingOwners ||= []).push(value);")
    private static native void owner(String value);
}
