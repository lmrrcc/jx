package jx;

import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ComponentCloneTest {
    private record Props(String label, View children, Ref<String> ref) {}
    private record Model(int count) {}
    private static final ClassSchema.Field<Model,Integer> COUNT = ClassSchema.field("count", ClassSchema.INTEGER, Model::count);
    private static final ClassSchema<Model> MODEL = new ClassSchema<>(List.of(COUNT), reader -> new Model(reader.get(COUNT)));

    @Test void functionalCopiesRetainTypeAndIdentityWithoutRenderingOrMutatingTheirSource() {
        var invoked = new AtomicInteger();
        var type = new ComponentType<Props>("Counter", props -> { fail("Copy must not render"); return null; });
        var originalProps = new Props("before", Views.fragment("child"), new Ref<>("ref"));
        var original = Views.componentView(type, originalProps, "stable");
        var copy = Views.cloneElement(original, props -> {
            invoked.incrementAndGet();
            assertSame(originalProps, props);
            return new Props("after", props.children(), props.ref());
        });
        assertNotSame(original, copy);
        assertSame(type, copy.component());
        assertSame(originalProps, original.props());
        assertEquals("before", original.props().label());
        assertEquals("after", copy.props().label());
        assertSame(originalProps.children(), copy.props().children());
        assertSame(originalProps.ref(), copy.props().ref());
        assertEquals("stable", copy.key());
        assertEquals(1, invoked.get());
        assertSame(originalProps, Views.cloneElement(original, null).props());
        assertEquals("new", Views.cloneElementWithKey(original, null, "new").key());
        assertEquals("stable", Views.cloneElementWithKey(original, null, null).key());
        assertNull(Views.cloneElement(original, ignored -> null).props());
    }

    @Test void updaterFailuresRemainOriginalAndDoNotChangeTheDescription() {
        var type = new ComponentType<String>("Value", props -> null);
        var original = Views.componentView(type, "before");
        var failure = new IllegalStateException("copy failed");
        assertSame(failure, assertThrows(IllegalStateException.class,
                () -> Views.cloneElement(original, props -> { throw failure; })));
        assertEquals("before", original.props());
        assertThrows(NullPointerException.class, () -> Views.cloneElement((View.ComponentView<String>) null, null));
    }

    @Test void classCopiesValidatePropsAndDistinguishRetainedAndRemovedRefsWithoutConstructingPeers() {
        var type = ClassComponentType.normal("Counter", MODEL, MODEL, value -> {
            fail("Copy must not construct a peer"); return new Counter(value);
        }, Set.of());
        var ref = new ClassRef<Counter>(value -> {
            if (value instanceof Counter counter) return counter;
            throw new IllegalArgumentException("Not a counter");
        });
        Counter mounted = new Counter(new Model(7));
        ref.attach(mounted);
        var original = Views.componentView(type, new Model(1), "stable", ref);
        var changed = Views.cloneElement(original, props -> new Model(props.count() + 1));
        assertEquals(2, changed.props().count());
        assertEquals(1, original.props().count());
        assertSame(type, changed.component());
        assertSame(ref, changed.ref());
        assertEquals("stable", changed.key());
        var removed = Views.cloneElement(changed, null, "replacement", null);
        assertNull(removed.ref());
        assertSame(mounted, ref.current(), "Copying metadata must not detach the live holder before a React commit");
        assertEquals("replacement", removed.key());
        assertSame(changed.props(), removed.props());
        assertThrows(NullPointerException.class, () -> Views.cloneElement(original, props -> null));
    }

    private static final class Counter extends ClassComponent<Model,Model,Void> {
        Counter(Model props) { super(props, new Model(props.count())); }
        @Override public View render() { return null; }
    }
}
