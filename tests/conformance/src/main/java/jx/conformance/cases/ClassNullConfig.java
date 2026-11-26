package jx.conformance.cases;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import jx.*;
import jx.conformance.Bench;

/** Java's existing typed empty input corresponds to React's absent config argument. */
public final class ClassNullConfig {
    private ClassNullConfig() {}
    public record EmptyProps() {}
    public record DefaultProps(String label, String note) {}
    public record Model(int count, String derived) {}
    private static final ClassSchema<EmptyProps> EMPTY = new ClassSchema<>(List.of(), reader -> new EmptyProps());
    private static final ClassSchema.Field<DefaultProps,String> LABEL = ClassSchema.field("label", ClassSchema.STRING, DefaultProps::label);
    private static final ClassSchema.Field<DefaultProps,String> NOTE = ClassSchema.field("note", ClassSchema.STRING.nullable(), DefaultProps::note);
    private static final ClassSchema<DefaultProps> PROPS = new ClassSchema<>(List.of(LABEL, NOTE),
            reader -> new DefaultProps(reader.get(LABEL), reader.get(NOTE)));
    private static final ClassSchema.Field<Model,Integer> COUNT = ClassSchema.field("count", ClassSchema.INTEGER, Model::count);
    private static final ClassSchema.Field<Model,String> DERIVED = ClassSchema.field("derived", ClassSchema.STRING, Model::derived);
    private static final ClassSchema<Model> STATE = new ClassSchema<>(List.of(COUNT, DERIVED),
            reader -> new Model(reader.get(COUNT), reader.get(DERIVED)));
    private static final ClassProps<DefaultProps> DEFAULTS = ClassProps.empty(PROPS).set(LABEL, "fallback").set(NOTE, "ready");
    private static final ClassComponentType<EmptyProps,Model,EmptyNormal> EMPTY_NORMAL =
            ClassComponentType.normal("NullConfigEmptyNormal", EMPTY, STATE, EmptyNormal::new, Set.of())
                    .withDerivedStateFromProps((props, state) -> derive("empty-normal", summary(props)));
    private static final ClassComponentType<EmptyProps,Model,EmptyPure> EMPTY_PURE =
            ClassComponentType.pure("NullConfigEmptyPure", EMPTY, STATE, EmptyPure::new, Set.of())
                    .withDerivedStateFromProps((props, state) -> derive("empty-pure", summary(props)));
    private static final ClassComponentType<DefaultProps,Model,DefaultNormal> DEFAULT_NORMAL =
            ClassComponentType.normal("NullConfigDefaultNormal", PROPS, STATE, DefaultNormal::new, Set.of())
                    .withDefaultProps(DEFAULTS)
                    .withDerivedStateFromProps((props, state) -> derive("default-normal", summary(props)));
    private static final ClassComponentType<DefaultProps,Model,DefaultPure> DEFAULT_PURE =
            ClassComponentType.pure("NullConfigDefaultPure", PROPS, STATE, DefaultPure::new, Set.of())
                    .withDerivedStateFromProps((props, state) -> derive("default-pure", summary(props)))
                    .withDefaultProps(DEFAULTS);
    public static final ComponentType<Void> JX = new ComponentType<>("ClassNullConfig", ignored -> render());

    private static String summary(EmptyProps props) {
        Objects.requireNonNull(props, "React must supply an object aggregate");
        return "object:empty";
    }
    private static String summary(DefaultProps props) {
        Objects.requireNonNull(props, "React must supply an object aggregate");
        return "object:" + props.label() + "|" + (props.note() == null ? "null" : props.note());
    }
    private static String constructed(String kind, String summary) {
        Bench.log(kind + ":constructor:" + summary);
        return summary;
    }
    private static StatePatch<Model> derive(String kind, String summary) {
        Bench.log(kind + ":derive:" + summary);
        return STATE.patch().set(DERIVED, summary);
    }
    private static <P> void increment(ClassComponent<P,Model,?> peer) {
        peer.setState((state, props) -> STATE.patch().set(COUNT, state.count() + 1));
    }
    private static View output(String kind, String summary, String initial, Model model, Runnable increment) {
        Bench.log(kind + ":render");
        return Views.element("article", Attributes.create(),
                Views.element("output", Attributes.create().attr("data-testid", "input-props"), summary),
                Views.element("output", Attributes.create().attr("data-testid", "input-constructor"), initial),
                Views.element("output", Attributes.create().attr("data-testid", "input-derived"), model.derived()),
                button("Increment", increment),
                Views.element("output", Attributes.create().attr("data-testid", "input-count"), model.count()));
    }
    public static final class EmptyNormal extends ClassComponent<EmptyProps,Model,Void> {
        private final String initial;
        public EmptyNormal(EmptyProps props) { super(props, new Model(0, "")); initial = constructed("empty-normal", summary(props)); }
        @Override public View render() { return output("empty-normal", summary(props()), initial, state(), () -> increment(this)); }
    }
    public static final class EmptyPure extends PureComponent<EmptyProps,Model,Void> {
        private final String initial;
        public EmptyPure(EmptyProps props) { super(props, new Model(0, "")); initial = constructed("empty-pure", summary(props)); }
        @Override public View render() { return output("empty-pure", summary(props()), initial, state(), () -> increment(this)); }
    }
    public static final class DefaultNormal extends ClassComponent<DefaultProps,Model,Void> {
        private final String initial;
        public DefaultNormal(DefaultProps props) { super(props, new Model(0, "")); initial = constructed("default-normal", summary(props)); }
        @Override public View render() { return output("default-normal", summary(props()), initial, state(), () -> increment(this)); }
    }
    public static final class DefaultPure extends PureComponent<DefaultProps,Model,Void> {
        private final String initial;
        public DefaultPure(DefaultProps props) { super(props, new Model(0, "")); initial = constructed("default-pure", summary(props)); }
        @Override public View render() { return output("default-pure", summary(props()), initial, state(), () -> increment(this)); }
    }
    private static View button(String text, Runnable action) {
        return Views.element("button", Attributes.create().on("onClick", event -> action.run()), text);
    }
    private static View section(String id, View child) {
        return Views.element("section", Attributes.create().attr("data-testid", "input-" + id), ClassInputObserver.observe(child, id));
    }
    private static View render() {
        State<String> mode = Hooks.useState("null");
        // null/undefined/{} all mean absent configuration in React. JX has one typed
        // representation, independent of the fixture's label for the native call form.
        ClassProps<EmptyProps> empty = ClassProps.empty(EMPTY);
        ClassProps<DefaultProps> defaults = ClassProps.empty(PROPS);
        if (mode.value().equals("null-field")) defaults = defaults.set(NOTE, null);
        return Views.element("main", Attributes.create(),
                button("Use null config", () -> mode.set("null")),
                button("Use undefined config", () -> mode.set("undefined")),
                button("Use empty config", () -> mode.set("empty")),
                button("Use explicit null field", () -> mode.set("null-field")),
                Views.element("output", Attributes.create().attr("data-testid", "config-mode"), mode.value()),
                section("empty-normal", Views.classPropsView(EMPTY_NORMAL, empty)),
                section("empty-pure", Views.classPropsView(EMPTY_PURE, empty)),
                section("default-normal", Views.classPropsView(DEFAULT_NORMAL, defaults)),
                section("default-pure", Views.classPropsView(DEFAULT_PURE, defaults)));
    }
}
