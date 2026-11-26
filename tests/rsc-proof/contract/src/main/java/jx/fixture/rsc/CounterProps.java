package jx.fixture.rsc;

/** One definition compiled separately into each runtime; only its native fields cross Flight. */
public record CounterProps(int initial, String label) {
    public static final String ID = "counter.client.v1", SCHEMA = "counter-props-v1";
    @jx.ClientReference(id = ID, module = "counter-client", exportName = "Counter", propsSchema = SCHEMA)
    public static final jx.ClientPropsContract<CounterProps> CONTRACT = new jx.ClientPropsContract<>(ID, new jx.WireCodec<>() {
        @Override public String schema() { return SCHEMA; }
        @Override public String encode(CounterProps props) { return props.initial() + "\n" + props.label(); }
        @Override public CounterProps decode(String payload) {
            if (!payload.matches("(0|[1-9][0-9]{0,2})\\n[a-z]{1,32}")) throw new IllegalArgumentException("Invalid counter wire props");
            int separator = payload.indexOf('\n');
            return new CounterProps(Integer.parseInt(payload.substring(0, separator)), payload.substring(separator + 1));
        }
    });
    public CounterProps {
        if (initial < 0 || initial > 100 || label == null || !label.matches("[a-z]{1,32}")) {
            throw new IllegalArgumentException("Invalid counter props");
        }
    }
}
