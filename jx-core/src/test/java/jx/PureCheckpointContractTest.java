package jx;

import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PureCheckpointContractTest {
    record Value(int count) {}
    private static final ClassSchema.Field<Value,Integer> COUNT = ClassSchema.field("count", ClassSchema.INTEGER, Value::count);
    private static final ClassSchema<Value> SCHEMA = new ClassSchema<>(List.of(COUNT), reader -> new Value(reader.get(COUNT)));
    private static final StateCodec<Value> CODEC = new StateCodec<>() {
        public String schema() { return "pure:1"; }
        public String encode(Value value) { return Integer.toString(value.count()); }
        public Value decode(String payload) { return new Value(Integer.parseInt(payload)); }
    };
    static final class Peer extends PureComponent<Value,Value,Void> {
        Peer(Value props) { super(props, new Value(0)); }
        public View render() { return null; }
    }
    @Test void explicitPureCheckpointDoesNotInventAnUpdatePolicyOrExecuteTheFactory() {
        AtomicInteger factories = new AtomicInteger();
        var base = ClassComponentType.pure("Pure", SCHEMA, SCHEMA, (Value props) -> {
            factories.incrementAndGet(); return new Peer(props);
        }, Set.of());
        var configured = base.withStateCheckpoint("pure:1", CODEC);
        assertTrue(configured.pure());
        assertFalse(configured.lifecycle(ClassComponentType.Lifecycle.SHOULD_UPDATE));
        assertFalse(configured.hasContextShouldUpdate());
        assertSame(CODEC, configured.checkpoint().codec());
        assertSame(SCHEMA, configured.stateSchema());
        assertEquals(0, factories.get());
        assertNull(base.checkpoint());
    }

    @Test void anExplicitPurePolicyRemainsDeclaredInEitherCheckpointOrder() {
        Context<String> context = new Context<>("light");
        var base = ClassComponentType.pureWithContext("Pure", SCHEMA, SCHEMA, context,
                (Value props, java.util.function.Supplier<String> theme) -> new Peer(props), Set.of());
        var first = base.withStateCheckpoint("pure:1", CODEC)
                .withContextShouldUpdate(context, (peer, props, state, next) -> false);
        var last = base.withContextShouldUpdate(context, (peer, props, state, next) -> false)
                .withStateCheckpoint("pure:1", CODEC);
        for (var configured : List.of(first, last)) {
            assertTrue(configured.pure());
            assertTrue(configured.lifecycle(ClassComponentType.Lifecycle.SHOULD_UPDATE));
            assertTrue(configured.hasContextShouldUpdate());
            assertSame(context, configured.contextType());
            assertSame(CODEC, configured.checkpoint().codec());
        }
    }
}
