package jx;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ClassLiveDefaultsTest {
    private record Props(String label) {}
    private record Model(int count) {}
    private static final ClassSchema.Field<Props,String> LABEL = ClassSchema.field("label", ClassSchema.STRING.nullable(), Props::label);
    private static final ClassSchema<Props> PROPS = new ClassSchema<>(List.of(LABEL), r -> new Props(r.get(LABEL)));
    private static final ClassSchema.Field<Model,Integer> COUNT = ClassSchema.field("count", ClassSchema.INTEGER, Model::count);
    private static final ClassSchema<Model> MODEL = new ClassSchema<>(List.of(COUNT), r -> new Model(r.get(COUNT)));
    private static ClassProps<Props> defaults(String label) { return ClassProps.empty(PROPS).set(LABEL, label); }
    private static ClassComponentType<Props,Model,Counter> type(AtomicInteger constructed) {
        return ClassComponentType.normal("LiveDefaults", PROPS, MODEL, props -> {
            constructed.incrementAndGet(); return new Counter(props);
        }, Set.of());
    }
    @Test void updatesPreserveIdentityAndPublishCurrentMetadataBeforeJavaSnapshotChanges() {
        var constructed = new AtomicInteger();
        var type = type(constructed);
        var first = defaults("first");
        type.setDefaultProps(first);
        var assignments = new ArrayList<ClassProps<Props>>();
        var previous = new ArrayList<ClassProps<Props>>();
        type.bindDefaultsHost(value -> { assignments.add(value); previous.add(type.defaultProps()); });
        var second = defaults("second");
        type.setDefaultProps(second);
        type.setDefaultProps(null);
        assertEquals(java.util.Arrays.asList(first, second, null), assignments);
        assertEquals(List.of(first, first, second), previous);
        assertNull(type.defaultProps());
        assertEquals(0, constructed.get());
    }
    @Test void foreignSchemasAndFailedNativeAssignmentLeaveThePreviousSnapshotIntact() {
        var type = type(new AtomicInteger());
        var first = defaults("first");
        type.setDefaultProps(first);
        var attempts = new AtomicInteger();
        var failure = new IllegalStateException("native property locked");
        type.bindDefaultsHost(value -> {
            attempts.incrementAndGet();
            if (value != first) throw failure;
        });
        var foreign = new ClassSchema<>(List.of(LABEL), r -> new Props(r.get(LABEL)));
        assertThrows(IllegalArgumentException.class, () -> type.setDefaultProps(ClassProps.empty(foreign)));
        assertEquals(1, attempts.get());
        assertSame(failure, assertThrows(IllegalStateException.class, () -> type.setDefaultProps(defaults("second"))));
        assertSame(first, type.defaultProps());
        assertEquals(2, attempts.get());
    }
    @Test void aFailedInitialHostDoesNotOccupyTheBindingAndCannotConstructPeers() {
        var constructed = new AtomicInteger();
        var type = type(constructed);
        var first = defaults("first");
        type.setDefaultProps(first);
        var failure = new IllegalStateException("unavailable");
        assertSame(failure, assertThrows(IllegalStateException.class,
                () -> type.bindDefaultsHost(value -> { throw failure; })));
        var assignments = new ArrayList<ClassProps<Props>>();
        ClassComponentType.DefaultsHost<Props> host = assignments::add;
        type.bindDefaultsHost(host);
        type.bindDefaultsHost(host);
        assertEquals(List.of(first), assignments);
        assertThrows(IllegalStateException.class, () -> type.bindDefaultsHost(value -> fail("replacement called")));
        assertThrows(NullPointerException.class, () -> type.bindDefaultsHost(null));
        assertEquals(0, constructed.get());
    }
    @Test void descriptorModifiersCopyTheCurrentDefaultsWithoutSharingFutureMutationOrHosts() {
        var original = type(new AtomicInteger());
        var first = defaults("first");
        original.setDefaultProps(first);
        var assignments = new ArrayList<ClassProps<Props>>();
        original.bindDefaultsHost(assignments::add);
        var derived = original.withDerivedStateFromProps((p,s) -> null).withNullableState();
        assertSame(first, derived.defaultProps());
        var second = defaults("second");
        original.setDefaultProps(second);
        assertSame(first, derived.defaultProps());
        derived.setDefaultProps(null);
        assertSame(second, original.defaultProps());
        assertEquals(List.of(first, second), assignments);
        assertNull(original.withDefaultProps(null).defaultProps());
    }
    private static final class Counter extends ClassComponent<Props,Model,Void> {
        Counter(Props props) { super(props, new Model(0)); }
        @Override public View render() { return null; }
    }
}
