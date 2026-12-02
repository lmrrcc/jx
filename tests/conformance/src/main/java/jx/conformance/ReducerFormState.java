package jx.conformance;

/** Immutable form snapshots; submit observes the reducer's current fields. */
public record ReducerFormState(String name, boolean alerts, String size, String color,
        String notes, int submissions, String receipt) {
    public sealed interface Action permits Name, Alerts, Size, Color, Notes, Submit, Reset {}
    public record Name(String value) implements Action {}
    public record Alerts(boolean value) implements Action {}
    public record Size(String value) implements Action {}
    public record Color(String value) implements Action {}
    public record Notes(String value) implements Action {}
    public record Submit(String policy) implements Action {}
    public record Reset() implements Action {}

    public static ReducerFormState initial() {
        return new ReducerFormState("Ada", false, "small", "red", "initial", 0, "none");
    }

    public static ReducerFormState reduce(ReducerFormState state, Action action) {
        return switch (action) {
            case Name change -> state.fields(change.value(), state.alerts(), state.size(), state.color(), state.notes());
            case Alerts change -> state.fields(state.name(), change.value(), state.size(), state.color(), state.notes());
            case Size change -> state.fields(state.name(), state.alerts(), change.value(), state.color(), state.notes());
            case Color change -> state.fields(state.name(), state.alerts(), state.size(), change.value(), state.notes());
            case Notes change -> state.fields(state.name(), state.alerts(), state.size(), state.color(), change.value());
            case Reset ignored -> state.fields("Ada", false, "small", "red", "initial");
            case Submit submit -> new ReducerFormState(state.name(), state.alerts(), state.size(), state.color(),
                    state.notes(), state.submissions() + 1, submit.policy() + "|" + state.quote() + "|" + state.notes());
        };
    }

    private ReducerFormState fields(String name, boolean alerts, String size, String color, String notes) {
        return new ReducerFormState(name, alerts, size, color, notes, submissions, receipt);
    }

    public String quote() {
        return name + "|" + (alerts ? "yes" : "no") + "|" + size + "|" + color;
    }
}
