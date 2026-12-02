package jx;

import jx.spi.SourceSite;
import jx.spi.ViewConstruction;

/** Compiler-facing attributed counterparts of {@link Views}. Existing factories and
 * view constructors retain their descriptors and ordinary behavior. Java evaluates all
 * arguments before these methods run; collection/text normalization also precedes the
 * attribution scope. Exactly the new outer element receives the supplied non-null site.
 * No component, effect or ref is invoked. Validation and renderer failures propagate
 * unchanged, and temporary per-thread attribution is restored even after a failure.
 */
public final class SourceViews {
    private SourceViews() {}

    public static View element(SourceSite site, String tag, Attributes attributes, Object... children) {
        var normalized = Views.children(children);
        return ViewConstruction.at(site, () -> new View.Element(tag, attributes, normalized));
    }

    public static View fragment(SourceSite site, Object... children) {
        var normalized = Views.children(children);
        return ViewConstruction.at(site, () -> new View.Fragment(normalized));
    }

    public static <P> View component(SourceSite site, ComponentType<P> component, P props) {
        return component(site, component, props, null);
    }

    public static <P> View component(SourceSite site, ComponentType<P> component, P props, String key) {
        return ViewConstruction.at(site, () -> new View.ComponentView<>(component, props, key));
    }

    public static <P,S,C extends ClassComponent<P,S,?>> View component(
            SourceSite site, ClassComponentType<P,S,C> component, P props, String key, ClassRef<C> ref) {
        return ViewConstruction.at(site, () -> new View.ClassComponentView<>(component, props, key, ref));
    }

    public static <P,S,C extends ClassComponent<P,S,?>> View.ClassPropsView<P,S,C> classPropsView(
            SourceSite site, ClassComponentType<P,S,C> component, ClassProps<P> props, String key, ClassRef<C> ref) {
        return ViewConstruction.at(site, () -> new View.ClassPropsView<>(component, props, key, ref));
    }
}
