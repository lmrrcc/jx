package jx.spi;

import java.util.ArrayList;
import java.util.List;
import java.util.ServiceConfigurationError;
import java.util.Set;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import jx.*;

/** Public test-only SPI implementations and compiling consumers, loaded in isolation. */
public final class ViewConstructionFixture {
    private ViewConstructionFixture() {}

    private record Event(View copy, View original, boolean refReplaced) {}
    private static final List<Event> EVENTS = new ArrayList<>();
    private static int supportChecks;

    public static class Inactive implements ViewConstructionRuntime {
        @Override public boolean supports() { supportChecks++; return false; }
        @Override public void created(View view) { throw new AssertionError("Unsupported provider called"); }
        @Override public void copied(View copy, View original, boolean refReplaced) { throw new AssertionError("Unsupported provider called"); }
    }

    public static class Recording implements ViewConstructionRuntime {
        @Override public boolean supports() { supportChecks++; return true; }
        @Override public void created(View view) {
            switch (view) {
                case View.Element value -> check(value.tag() != null && value.attributes() != null && value.children() != null);
                case View.Text value -> check(value.value() != null);
                case View.Fragment value -> check(value.children() != null);
                case View.Keyed value -> check(value.element() != null && value.key() != null);
                case View.ComponentView<?> value -> check(value.component() != null && "functional".equals(value.props()));
                case View.ClassComponentView<?,?,?> value -> check(value.component() != null && value.props() instanceof Model);
                case View.ClassPropsView<?,?,?> value -> check(value.component() != null && value.input() != null);
                case View.Empty ignored -> { }
                case View.Items value -> check(value.children() != null);
                case View.Provider<?> value -> check(value.context() != null && value.children() != null);
                case View.Extension value -> check(value instanceof Extra extra && "extension".equals(extra.value));
            }
            EVENTS.add(new Event(view, null, false));
        }
        @Override public void copied(View copy, View original, boolean refReplaced) {
            check(EVENTS.stream().anyMatch(event -> event.copy() == copy && event.original() == null));
            EVENTS.add(new Event(copy, original, refReplaced));
        }
    }

    public static final class NoProvider implements Runnable {
        @Override public void run() {
            View view = Views.element("p", Attributes.create(), "text");
            check(view instanceof View.Element element && element.children().equals(List.of(new View.Text("text"))));
            check(Views.cloneElement(view, null) instanceof View.Element);
            expect(NullPointerException.class, () -> ViewConstruction.created(null));
            expect(NullPointerException.class, () -> ViewConstruction.copied(view, null, false));
            check(supportChecks <= 1);
        }
    }

    public static final class AllRecords implements Runnable {
        @Override public void run() {
            var child = new View.Text("child");
            var children = new ArrayList<View>(List.of(child));
            var element = new View.Element("span", Attributes.create(), children);
            var fragment = new View.Fragment(children);
            var items = new View.Items(children, true);
            var context = new Context<String>("default");
            var provider = new View.Provider<>(context, null, children);
            var functional = new View.ComponentView<>(FUNCTIONAL, "functional", "key");
            var classView = new View.ClassComponentView<>(CLASS, new Model(2), "class", null);
            var raw = new View.ClassPropsView<>(CLASS, ClassProps.empty(MODEL), "raw", null);
            var empty = View.Empty.INSTANCE;
            new View.Empty();
            var keyed = new View.Keyed(element, "keyed");
            copied(keyed, element, false);
            var extra = new Extra("extension");
            children.clear();
            check(element.children().equals(List.of(child)) && fragment.children().equals(List.of(child)));
            check(items.staticChildren() && items.children().equals(List.of(child)));
            check(provider.context() == context && provider.value() == null && provider.children().equals(List.of(child)));
            check(functional.component() == FUNCTIONAL && classView.component() == CLASS && raw.input().schema() == MODEL);
            check(EVENTS.stream().anyMatch(event -> event.copy() == empty));
            check(EVENTS.stream().anyMatch(event -> event.copy() == extra));
            int before = EVENTS.size();
            expect(IllegalArgumentException.class, () -> new View.Element("<bad>", Attributes.create(), List.of()));
            expect(NullPointerException.class, () -> new View.Text(null));
            expect(NullPointerException.class, () -> new View.Fragment(null));
            expect(NullPointerException.class, () -> new View.Items(null));
            expect(NullPointerException.class, () -> new View.Provider<>(null, null, List.of()));
            expect(NullPointerException.class, () -> new View.ComponentView<>(null, null, null));
            expect(NullPointerException.class, () -> new View.ClassComponentView<>(CLASS, null, null, null));
            expect(NullPointerException.class, () -> new View.ClassPropsView<>(CLASS, null, null, null));
            expect(IllegalArgumentException.class, () -> new View.Keyed(child, "bad"));
            check(EVENTS.size() == before && supportChecks == 1);
        }
    }

    public static final class Copies implements Runnable {
        @Override public void run() {
            var domRef = new DomRef();
            var dom = new View.Element("button", Attributes.create().ref(domRef), List.of());
            View noRef = Views.cloneElement(dom, Attributes.create().attr("title", "copy"));
            copied(noRef, dom, false);
            View sameRef = Views.cloneElement(dom, Attributes.create().ref(domRef));
            copied(sameRef, dom, true);
            View key = new View.Keyed(dom, "old");
            View nextKey = new View.Keyed(key, "new");
            copied(nextKey, key, false);
            check(nextKey instanceof View.Keyed next && next.element() == dom);
            View keyCopy = Views.cloneElement(nextKey, Attributes.create().attr("title", "retained"));
            copied(keyCopy, nextKey, false);
            check("new".equals(Views.key(keyCopy)));
            var functional = Views.componentView(FUNCTIONAL, "functional", "function");
            copied(Views.cloneElement(functional, null), functional, false);
            copied(Views.cloneElementWithKey(functional, value -> value, "next"), functional, false);
            ClassRef<Counter> ref = new ClassRef<>(value -> {
                if (value instanceof Counter counter) return counter;
                throw new IllegalArgumentException("Not a counter");
            });
            var classView = Views.componentView(CLASS, new Model(1), "class", ref);
            copied(Views.cloneElement(classView, null), classView, false);
            copied(Views.cloneElement(classView, null, null, ref), classView, true);
            copied(Views.cloneElement(classView, null, null, null), classView, true);
            var raw = Views.classPropsView(CLASS, ClassProps.empty(MODEL), "raw", ref);
            copied(Views.cloneClassProps(raw, null), raw, false);
            copied(Views.cloneClassProps(raw, null, null, ref), raw, true);
            copied(Views.cloneClassProps(raw, null, null, null), raw, true);
            check(ref.current() == null && supportChecks == 1);
        }
    }

    private static final RuntimeException FAILURE = new IllegalArgumentException("original provider failure");
    private static final Error ERROR = new AssertionError("original provider error");
    public static final class Failing extends Recording {
        @Override public void created(View view) {
            if (view instanceof View.Text text && text.value().equals("fail")) throw FAILURE;
            if (view instanceof View.Text text && text.value().equals("error")) throw ERROR;
            super.created(view);
        }
        @Override public void copied(View copy, View original, boolean refReplaced) {
            if (refReplaced) throw FAILURE;
            super.copied(copy, original, false);
        }
    }
    public static final class CallbackFailure implements Runnable {
        @Override public void run() {
            check(expect(RuntimeException.class, () -> new View.Text("fail")) == FAILURE);
            new View.Text("after failure");
            check(expect(Error.class, () -> new View.Text("error")) == ERROR);
            new View.Text("after error");
            var original = new View.Element("div", Attributes.create(), List.of());
            check(expect(RuntimeException.class, () -> Views.cloneElement(original, Attributes.create().ref(new DomRef()))) == FAILURE);
            copied(Views.cloneElement(original, null), original, false);
        }
    }

    public static final class Recursive extends Recording {
        @Override public void created(View view) {
            if (view instanceof View.Text text && text.value().equals("recursive")) new View.Text("nested");
            super.created(view);
        }
    }
    public static final class RecursiveCallback implements Runnable {
        @Override public void run() {
            expect(IllegalStateException.class, () -> new View.Text("recursive"));
            View after = new View.Text("after recursive failure");
            check(EVENTS.size() == 1 && EVENTS.getFirst().copy() == after);
        }
    }
    public static final class SecondActive extends Recording {}
    public static final class RecursiveSupports extends Recording {
        @Override public boolean supports() { new View.Text("invalid discovery"); return true; }
    }
    public static final class RecursiveConstructor extends Recording {
        public RecursiveConstructor() { new View.Text("invalid constructor"); }
    }
    public static final class DiscoveryFailure implements Runnable {
        @Override public void run() {
            var failure = expect(IllegalStateException.class, () -> new View.Text("first"));
            check(expect(IllegalStateException.class, () -> new View.Text("second")) == failure);
            check(EVENTS.isEmpty());
        }
    }
    public static final class ConstructorFailure implements Runnable {
        @Override public void run() {
            var failure = expect(ServiceConfigurationError.class, () -> new View.Text("first"));
            check(failure.getCause() instanceof IllegalStateException);
            check(expect(ServiceConfigurationError.class, () -> new View.Text("second")) == failure);
        }
    }

    public static final class Concurrent extends Inactive {
        private static final CyclicBarrier BARRIER = new CyclicBarrier(2);
        private static final AtomicInteger CALLS = new AtomicInteger();
        @Override public boolean supports() { supportChecks++; return true; }
        @Override public void created(View view) {
            try { BARRIER.await(5, TimeUnit.SECONDS); }
            catch (Exception failure) { throw new AssertionError("Callbacks must be independently entered", failure); }
            CALLS.incrementAndGet();
        }
    }
    public static final class ConcurrentCalls implements Runnable {
        @Override public void run() {
            var failed = new AtomicReference<Throwable>();
            Runnable create = () -> {
                try { new View.Text("concurrent"); }
                catch (Throwable failure) { failed.compareAndSet(null, failure); }
            };
            Thread first = new Thread(create), second = new Thread(create);
            first.start(); second.start();
            try { first.join(10_000); second.join(10_000); }
            catch (InterruptedException failure) { Thread.currentThread().interrupt(); throw new AssertionError(failure); }
            check(!first.isAlive() && !second.isAlive());
            if (failed.get() != null) throw new AssertionError(failed.get());
            check(Concurrent.CALLS.get() == 2 && supportChecks == 1);
        }
    }

    public static final class P01 extends Inactive {} public static final class P02 extends Inactive {}
    public static final class P03 extends Inactive {} public static final class P04 extends Inactive {}
    public static final class P05 extends Inactive {} public static final class P06 extends Inactive {}
    public static final class P07 extends Inactive {} public static final class P08 extends Inactive {}
    public static final class P09 extends Inactive {} public static final class P10 extends Inactive {}
    public static final class P11 extends Inactive {} public static final class P12 extends Inactive {}
    public static final class P13 extends Inactive {} public static final class P14 extends Inactive {}
    public static final class P15 extends Inactive {} public static final class P16 extends Inactive {}
    public static final class P17 extends Inactive {}

    private record Model(int count) {}
    private static final ClassSchema.Field<Model,Integer> COUNT = ClassSchema.field("count", ClassSchema.INTEGER, Model::count);
    private static final ClassSchema<Model> MODEL = new ClassSchema<>(List.of(COUNT), reader -> new Model(reader.get(COUNT)));
    private static final ComponentType<String> FUNCTIONAL = new ComponentType<>("Function", value -> { throw new AssertionError("Must not render"); });
    private static final ClassComponentType<Model,Model,Counter> CLASS = ClassComponentType.normal("Counter", MODEL, MODEL,
            value -> { throw new AssertionError("Must not construct a peer"); }, Set.of());
    private static final class Counter extends ClassComponent<Model,Model,Void> {
        Counter(Model props) { super(props, props); }
        @Override public View render() { throw new AssertionError("Must not render"); }
    }
    private static final class Extra implements View.Extension {
        private final String value;
        Extra(String value) { this.value = value; ViewConstruction.created(this); }
    }
    private static void copied(View copy, View original, boolean refReplaced) {
        Event last = EVENTS.getLast();
        check(last.copy() == copy && last.original() == original && last.refReplaced() == refReplaced);
    }
    private static void check(boolean condition) { if (!condition) throw new AssertionError("Contract assertion failed"); }
    private static <T extends Throwable> T expect(Class<T> expected, Runnable action) {
        try { action.run(); }
        catch (Throwable failure) {
            if (expected.isInstance(failure)) return expected.cast(failure);
            throw new AssertionError("Unexpected failure", failure);
        }
        throw new AssertionError("Expected " + expected.getName());
    }
}
