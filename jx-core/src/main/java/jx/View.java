package jx;

import java.util.List;
import java.util.Objects;
import jx.spi.ViewConstruction;

/** An immutable description of elements. Descriptions do not invoke child components. */
public sealed interface View permits View.Element, View.Text, View.Fragment, View.ComponentView, View.ClassComponentView, View.ClassPropsView, View.Provider, View.Empty, View.Items, View.Keyed, View.Extension {
    /** Renderer-specific, explicitly typed extension boundary; unsupported implementations fail explicitly. */
    non-sealed interface Extension extends View {
        /** The native node's explicit reconciliation key, or null when absent. An extension is
         * opaque to child traversal; being a node alone does not make it a valid element. */
        default String key() { return null; }
    }
    /** A renderer extension representing a valid element, as distinct from an opaque node such
     * as a portal. A renderer must support replacing its key without adding a wrapper element. */
    interface ElementExtension extends Extension {}
    record Element(String tag, Attributes attributes, List<View> children) implements View {
        public Element(String tag, Attributes attributes, List<View> children) {
            if (!Objects.requireNonNull(tag).matches("[A-Za-z][A-Za-z0-9:_-]*")) throw new IllegalArgumentException("Invalid element name: " + tag);
            this.tag = tag;
            this.attributes = Objects.requireNonNull(attributes);
            this.children = List.copyOf(children);
            ViewConstruction.created(this);
        }
    }
    record Text(String value) implements View {
        public Text(String value) {
            this.value = Objects.requireNonNull(value);
            ViewConstruction.created(this);
        }
    }
    record Fragment(List<View> children) implements View {
        public Fragment(List<View> children) {
            this.children = List.copyOf(children);
            ViewConstruction.created(this);
        }
    }
    /** A replacement reconciliation key on an existing element. This is metadata, not another
     * element: renderers must preserve the underlying type, props, refs and children. Nested
     * replacements collapse to the original description and the newest key.
     * @throws IllegalArgumentException if element is text, empty, a collection or an opaque node */
    record Keyed(View element, String key) implements View {
        public Keyed(View element, String key) {
            Objects.requireNonNull(element); Objects.requireNonNull(key);
            if (!Views.isValidElement(element)) throw new IllegalArgumentException("Only an element can receive a replacement key");
            View original = element;
            while (element instanceof Keyed previous) element = previous.element();
            this.element = element;
            this.key = key;
            ViewConstruction.created(this);
            ViewConstruction.copied(this, original, false);
        }
    }
    record ComponentView<P>(ComponentType<P> component, P props, String key) implements View {
        public ComponentView(ComponentType<P> component, P props, String key) {
            this.component = Objects.requireNonNull(component);
            this.props = props;
            this.key = key;
            ViewConstruction.created(this);
        }
    }
    record ClassComponentView<P,S,C extends ClassComponent<P,S,?>>(ClassComponentType<P,S,C> component,
            P props, String key, ClassRef<C> ref) implements View {
        public ClassComponentView(ClassComponentType<P,S,C> component, P props, String key, ClassRef<C> ref) {
            Objects.requireNonNull(component).propsSchema().validate(props);
            this.component = component;
            this.props = props;
            this.key = key;
            this.ref = ref;
            ViewConstruction.created(this);
        }
    }
    /** Raw schema-owned class input, resolved by native defaults before Java props decoding.
     * Null overrides creates an element; non-null overrides copies it using cloneElement.
     * Keeping original input separate preserves native resolution: createElement applies
     * defaults before explicit clone overrides, which can reintroduce own-undefined until
     * the class renders. No class peer is copied. Repeated copies flatten their overrides. */
    record ClassPropsView<P,S,C extends ClassComponent<P,S,?>>(ClassComponentType<P,S,C> component,
            ClassProps<P> input, String key, ClassRef<C> ref, ClassProps<P> overrides) implements View {
        public ClassPropsView(ClassComponentType<P,S,C> component, ClassProps<P> input, String key,
                ClassRef<C> ref, ClassProps<P> overrides) {
            ClassSchema<P> schema = Objects.requireNonNull(component, "component").propsSchema();
            if (Objects.requireNonNull(input, "input").schema() != schema || overrides != null && overrides.schema() != schema)
                throw new IllegalArgumentException("Class input props belong to another descriptor schema");
            this.component = component;
            this.input = input;
            this.key = key;
            this.ref = ref;
            this.overrides = overrides;
            ViewConstruction.created(this);
        }
        public ClassPropsView(ClassComponentType<P,S,C> component, ClassProps<P> props, String key, ClassRef<C> ref) {
            this(component, props, key, ref, null);
        }
        /** Combined author input before native default resolution; this is not native
         * element.props. Use input/overrides for the two distinct construction phases. */
        public ClassProps<P> props() { return overrides == null ? input : input.overlay(overrides); }
    }
    /** A child position that renders nothing: what a null or boolean child becomes. It keeps its
     * place among its siblings, so a sibling after it keeps its identity when it is replaced. */
    record Empty() implements View {
        public static final Empty INSTANCE = new Empty();
        public Empty() { ViewConstruction.created(this); }
    }
    /** A collection given as one child, like an array child in React. It holds one position among
     * its siblings however many items it has; its items are matched by key, then by order.
     * {@code staticChildren} identifies individually authored sibling positions, whose implicit
     * keys React can validate as fixed. It must remain false for dynamic collections and mapped
     * results, which still require the usual list-key validation. This flag changes validation
     * metadata only; it does not add a fragment or change reconciliation keys. */
    record Items(List<View> children, boolean staticChildren) implements View {
        public Items(List<View> children, boolean staticChildren) {
            this.children = List.copyOf(children);
            this.staticChildren = staticChildren;
            ViewConstruction.created(this);
        }
        /** A dynamic collection, preserving React's validation of explicit list keys. */
        public Items(List<View> children) { this(children, false); }
    }
    record Provider<T>(Context<T> context, T value, List<View> children) implements View {
        public Provider(Context<T> context, T value, List<View> children) {
            this.context = Objects.requireNonNull(context);
            this.value = value;
            this.children = List.copyOf(children);
            ViewConstruction.created(this);
        }
    }
}
