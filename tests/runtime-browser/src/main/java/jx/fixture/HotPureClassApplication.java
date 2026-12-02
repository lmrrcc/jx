package jx.fixture;

import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import jx.*;
import jx.react.React;
import jx.react.ReactTesting;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSBodyImport;
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;

/** Native PureComponent checkpoint consumer; React owns comparison and update queues. */
public final class HotPureClassApplication {
    private HotPureClassApplication() {}
    public record Props(String label, int minimum) {}
    public record Model(int count) {}
    private static final Context<String> THEME = new Context<>("light");
    private static final int INITIAL = initialCount();
    private static final ClassSchema.Field<Props,String> LABEL = ClassSchema.field("label", ClassSchema.STRING, Props::label);
    private static final ClassSchema.Field<Props,Integer> MINIMUM = ClassSchema.field("minimum", ClassSchema.INTEGER, Props::minimum);
    private static final ClassSchema<Props> PROPS = new ClassSchema<>(List.of(LABEL, MINIMUM),
            reader -> new Props(reader.get(LABEL), reader.get(MINIMUM)));
    private static final ClassSchema.Field<Model,Integer> COUNT = ClassSchema.field("count", ClassSchema.INTEGER, Model::count);
    private static final ClassSchema<Model> MODEL = new ClassSchema<>(List.of(COUNT), reader -> new Model(reader.get(COUNT)));
    private static final StateCodec<Model> CODEC = new StateCodec<>() {
        public String schema() { return "fixture:pure-count:1"; }
        public String encode(Model model) { return Integer.toString(model.count()); }
        public Model decode(String payload) { return new Model(Integer.parseInt(payload)); }
    };
    private static final ClassRef<Peer> REF = new ClassRef<>(value -> {
        if (value instanceof Peer peer) return peer;
        throw new IllegalArgumentException("Expected current-generation Pure peer");
    });
    private static ClassComponentType<Props,Model,Peer> type;
    private static Peer first;
    private static Peer retained;
    private static Promise<Void> gate;
    private static Promise.Resolver<Void> release;
    private static final ComponentType<Integer> CHILD = new ComponentType<>("hot.PureChild", "pure-child:state,effect,use:1", count -> {
        State<Integer> pulse = Hooks.useState(0);
        Hooks.useEffect(() -> {
            event("setup", Integer.toString(count));
            return () -> event("cleanup", Integer.toString(count));
        }, Dependencies.of(count));
        if (count == 99) Hooks.use(gate);
        return button("pure-descendant", "Descendant " + pulse.value(), () -> pulse.update(value -> value + 1));
    });
    public static class Peer extends PureComponent<Props,Model,Void> {
        private final Supplier<String> theme;
        Peer(Props props, Supplier<String> theme) { super(props, new Model(INITIAL)); this.theme = theme; }
        void empty() { setState(MODEL.patch(), this::completed); }
        void same() { setState(MODEL.patch().set(COUNT, state().count()), this::completed); }
        void triple() {
            setState((state, props) -> MODEL.patch().set(COUNT, state.count() + 1), this::completed);
            setState((state, props) -> MODEL.patch().set(COUNT, state.count() + 1), this::completed);
            setState((state, props) -> MODEL.patch().set(COUNT, state.count() + 1), this::completed);
        }
        void force() { forceUpdate(this::completed); }
        private void completed() { event("callback", Integer.toString(state().count())); }
        @Override protected void componentDidMount() { event("mount", Integer.toString(state().count())); }
        @Override protected void componentDidUpdate(Props props, Model previous, Void snapshot) { event("commit", Integer.toString(state().count())); }
        @Override protected void componentWillUnmount() { event("unmount", Integer.toString(state().count())); }
        @Override public View render() {
            String text = state().count() + ":" + theme.get();
            event("render", text);
            return Views.element("section", Attributes.create(),
                    Views.element("output", Attributes.create().attr("id", "pure-value"), text),
                    Views.component(CHILD, state().count()));
        }
    }
    public static final class PolicyPeer extends Peer {
        PolicyPeer(Props props, Supplier<String> theme) { super(props, theme); }
        @Override protected boolean shouldComponentUpdate(Props props, Model state) { return false; }
    }
    private static final ComponentType<Void> APP = new ComponentType<>("hot.PureCheckpointApp", "pure:state,state,state,state,state,layout,effect:1", ignored -> {
        State<Integer> pulse = Hooks.useState(0);
        State<Integer> minimum = Hooks.useState(0);
        State<String> theme = Hooks.useState("light");
        State<Boolean> visible = Hooks.useState(true);
        State<Boolean> mounted = Hooks.useState(true);
        Hooks.useLayoutEffect(() -> { if (first == null) first = REF.current(); return null; }, Dependencies.none());
        Hooks.useEffect(() -> {
            gate = Promise.create(resolver -> release = resolver);
            return () -> { if (release != null) release.resolve(null); release = null; };
        }, Dependencies.none());
        return Views.element("main", Attributes.create(),
                Views.element("output", Attributes.create().attr("id", "pure-status"), "ready"),
                Views.element("output", Attributes.create().attr("id", "pure-pulse"), pulse.value()),
                button("pure-equal", "Equal props", () -> pulse.update(value -> value + 1)),
                button("pure-empty", "Empty patch", () -> REF.current().empty()),
                button("pure-same", "Same state", () -> REF.current().same()),
                button("pure-triple", "Add three", () -> REF.current().triple()),
                button("pure-force", "Force", () -> REF.current().force()),
                button("pure-context", "Dark context", () -> theme.set("dark")),
                button("pure-derived", "Derived five", () -> minimum.set(5)),
                button("pure-abandon", "Suspend derived state", () -> React.startTransition(() -> minimum.set(99))),
                button("pure-hide", "Hide", () -> { retained = REF.current(); visible.set(false); }),
                button("pure-show", "Show", () -> visible.set(true)),
                button("pure-remove", "Remove", () -> mounted.set(false)),
                button("pure-remount", "Remount", () -> mounted.set(true)),
                THEME.provide(theme.value(), React.suspense(Views.element("p", Attributes.create(), "Waiting"),
                        React.activity(visible.value(), mounted.value()
                                ? Views.component(type, new Props("Pure", minimum.value()), "pure", REF) : null))));
    });
    private static final ComponentType<String> ERROR = new ComponentType<>("hot.PureAdmissionError", error ->
            Views.element("output", Attributes.create().attr("id", "pure-status"), "rejected: " + error));
    private static final ComponentType<Void> EXTERNAL = new ComponentType<>("hot.ExternalPureCheckpoint", ignored ->
            Views.component(type, new Props("External", 0), "external-pure", null));
    public static void main() {
        PureCheckpointNativeProbe.install();
        boolean custom = customPolicy();
        try {
            Set<ClassComponentType.Lifecycle> lifecycle = custom
                    ? Set.of(ClassComponentType.Lifecycle.MOUNT, ClassComponentType.Lifecycle.UPDATE,
                            ClassComponentType.Lifecycle.UNMOUNT, ClassComponentType.Lifecycle.SHOULD_UPDATE)
                    : Set.of(ClassComponentType.Lifecycle.MOUNT, ClassComponentType.Lifecycle.UPDATE, ClassComponentType.Lifecycle.UNMOUNT);
            type = ClassComponentType.pureWithContext(custom ? "hot.PureCheckpointPolicy" : "hot.PureCheckpoint", PROPS, MODEL, THEME,
                            (Props props, Supplier<String> theme) -> custom ? new PolicyPeer(props, theme) : new Peer(props, theme), lifecycle)
                    .withDerivedStateFromProps((props, state) -> props.minimum() > state.count() ? MODEL.patch().set(COUNT, props.minimum()) : null)
                    .withStateCheckpoint("pure-count:1", CODEC);
        } catch (IllegalArgumentException failure) {
            React.mountStrict("root", ERROR, failure.getMessage());
            return;
        }
        install(() -> REF.current() != null && REF.current() == first,
                () -> REF.current().state().count(),
                () -> React.thenable(ReactTesting.act((Runnable) () -> retained.triple())));
        installExternal(React.exportComponent(EXTERNAL, ignored -> null), nativeReact(), nativeCreateRoot());
        React.mountStrict("root", APP, null);
    }
    private static View button(String id, String label, Runnable action) {
        return Views.element("button", Attributes.create().attr("id", id).on("onClick", event -> action.run()), label);
    }
    @JSBody(script = "return Runtime;", imports = @JSBodyImport(alias = "Runtime", fromModule = "react"))
    private static native JSObject nativeReact();
    @JSBody(script = "return Client.createRoot;", imports = @JSBodyImport(alias = "Client", fromModule = "react-dom/client"))
    private static native JSObject nativeCreateRoot();
    @JSBody(params = {"component", "runtime", "createRoot"}, script = """
        globalThis.hotPureExternalMount = function() {
            var container = document.createElement('div');
            container.id = 'external-pure-root'; document.body.appendChild(container);
            var root = createRoot(container);
            root.render(runtime.createElement(component));
            globalThis.hotPureExternalUnmount = function() {
                root.unmount(); container.remove();
                globalThis.hotPureExternalUnmount = null;
            };
        };
        """) private static native void installExternal(JSObject component, JSObject runtime, JSObject createRoot);
    @JSFunctor interface Same extends JSObject { boolean same(); }
    @JSFunctor interface Count extends JSObject { int count(); }
    @JSFunctor interface Hidden extends JSObject { JSObject run(); }
    @JSBody(params = {"same", "count", "hidden"}, script = """
        globalThis.hotPurePeerIdentity = same;
        globalThis.hotPureState = count;
        globalThis.hotPureHiddenIncrement = async function() {
            var previous = globalThis.IS_REACT_ACT_ENVIRONMENT;
            globalThis.IS_REACT_ACT_ENVIRONMENT = true;
            try { await hidden(); } finally { globalThis.IS_REACT_ACT_ENVIRONMENT = previous; }
        };
        """) private static native void install(Same same, Count count, Hidden hidden);
    @JSBody(script = "return new URLSearchParams(location.search).get('custom') === 'true';") private static native boolean customPolicy();
    @JSBody(script = "return globalThis.pureDifferentInitial ? 41 : 0;") private static native int initialCount();
    @JSBody(params = {"kind", "value"}, script = "if (!globalThis.pureEvents) globalThis.pureEvents = []; globalThis.pureEvents.push({kind:kind,value:value});")
    private static native void event(String kind, String value);
}
