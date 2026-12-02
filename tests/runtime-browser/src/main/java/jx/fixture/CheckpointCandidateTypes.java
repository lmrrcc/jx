package jx.fixture;

import java.util.List;
import java.util.Set;
import jx.*;
import org.teavm.jso.JSBody;

/** Pure declarations: no application startup, DOM access, constructor calls or hot runtime setup. */
final class CheckpointCandidateTypes {
    private CheckpointCandidateTypes() {}
    record Props() {}
    record Model(Presence<String> value) {}
    static final ClassSchema<Props> PROPS = new ClassSchema<>(List.of(), reader -> new Props());
    static final ClassSchema.Field<Model,String> VALUE = ClassSchema.optionalField("value", ClassSchema.STRING.nullable(), Model::value);
    static final ClassSchema<Model> MODEL = new ClassSchema<>(List.of(VALUE), reader -> new Model(reader.find(VALUE)));
    private static final String MODE = mode();
    static final StateCodec<Model> CODEC = new StateCodec<>() {
        public String schema() { return "candidate-presence:1"; }
        public String encode(Model state) {
            if (state == null) return "null";
            return switch (state.value()) {
                case Presence.Absent<String> ignored -> "absent";
                case Presence.Undefined<String> ignored -> "undefined";
                case Presence.Present<String> value -> value.value() == null ? "present-null" : "value:" + value.value();
            };
        }
        public Model decode(String payload) {
            if (MODE.equals("throw")) throw new IllegalArgumentException("Candidate decoder rejected payload");
            if (MODE.equals("invalid")) return new Model(null);
            return switch (payload) {
                case "null" -> null;
                case "absent" -> new Model(Presence.absent());
                case "undefined" -> new Model(Presence.undefined());
                case "present-null" -> new Model(Presence.present(null));
                default -> {
                    if (!payload.startsWith("value:") || payload.length() > 128)
                        throw new IllegalArgumentException("Malformed candidate checkpoint");
                    yield new Model(Presence.present(payload.substring(6)));
                }
            };
        }
    };
    static final class Peer extends ClassComponent<Props,Model,Void> {
        Peer(Props props) { super(props, initial()); }
        @Override public View render() {
            return Views.element("section", Attributes.create(),
                Views.element("output", Attributes.create().attr("id", "candidate-state"), CODEC.encode(state())),
                Views.element("button", Attributes.create().attr("id", "candidate-edit").on("onClick", event ->
                    setState((previous, props) -> MODEL.patch().set(VALUE, Integer.toString(number(previous) + 1)))), "Increment"),
                Views.element("button", Attributes.create().attr("id", "candidate-empty").on("onClick", event -> setState(MODEL.patch())), "Empty"),
                Views.element("button", Attributes.create().attr("id", "candidate-undefined").on("onClick", event -> setState(MODEL.patch().undefined(VALUE))), "Undefined"),
                Views.element("button", Attributes.create().attr("id", "candidate-null").on("onClick", event -> setState(MODEL.patch().set(VALUE, null))), "Null"));
        }
    }
    static final ClassComponentType<Props,Model,Peer> TYPE = ClassComponentType.normal(
        "candidate.Peer", PROPS, MODEL, Peer::new, Set.of()).withNullableState().withStateCheckpoint("candidate:1", CODEC);
    static final ClassCheckpointRegistry REGISTRY = new ClassCheckpointRegistry(List.of(TYPE));
    private static int number(Model value) {
        if (value == null || !(value.value() instanceof Presence.Present<String> present) || present.value() == null) return 0;
        return Integer.parseInt(present.value());
    }
    private static Model initial() { return differentInitial() ? new Model(Presence.present("41")) : null; }
    @JSBody(script = "return globalThis.candidateDecoderMode || 'valid';") private static native String mode();
    @JSBody(script = "return !!globalThis.candidateDifferentInitial;") private static native boolean differentInitial();
}
