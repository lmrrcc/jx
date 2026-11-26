package jx.fixture.rsc;

import java.util.Objects;
import jx.ServerFormAction;
import jx.ServerFunction;
import jx.WireCodec;
import jx.ServerReference;

/** One definition compiled into the browser, server and future SSR runtimes. */
public final class NoteContracts {
    private NoteContracts() {}
    public static final String PREVIEW_ID = "notes.preview.v1", SAVE_ID = "notes.save.v1";
    public static final String STATE_SCHEMA = "note-state.v1", INPUT_SCHEMA = "note-preview-input.v1", OUTPUT_SCHEMA = "note-preview-output.v1";
    public enum Status { READY, SAVED, INVALID, CONFLICT }
    public record NoteState(int version, String title, Status status) {
        public NoteState {
            if (version < 0 || version > 1_000_000) throw new IllegalArgumentException("Invalid note version");
            text(title); Objects.requireNonNull(status);
        }
    }
    public record PreviewInput(String title) { public PreviewInput { text(title); } }
    public record PreviewOutput(String title) { public PreviewOutput { text(title); } }
    public static final WireCodec<NoteState> STATE = new WireCodec<>() {
        @Override public String schema() { return STATE_SCHEMA; }
        @Override public String encode(NoteState value) {
            Objects.requireNonNull(value);
            return value.version() + "\n" + value.status().name() + "\n" + value.title();
        }
        @Override public NoteState decode(String payload) {
            Objects.requireNonNull(payload);
            int first = payload.indexOf('\n'), second = payload.indexOf('\n', first + 1);
            if (first < 1 || first > 7 || second <= first || second > first + 10 || payload.length() > 100)
                throw new IllegalArgumentException("Invalid note-state encoding");
            String version = payload.substring(0, first);
            if (!version.matches("0|[1-9][0-9]{0,6}")) throw new IllegalArgumentException("Invalid note version encoding");
            return new NoteState(Integer.parseInt(version), payload.substring(second + 1), Status.valueOf(payload.substring(first + 1, second)));
        }
    };
    public static final WireCodec<PreviewInput> PREVIEW_INPUT = new WireCodec<>() {
        @Override public String schema() { return INPUT_SCHEMA; }
        @Override public String encode(PreviewInput value) { return Objects.requireNonNull(value).title(); }
        @Override public PreviewInput decode(String value) { return new PreviewInput(value); }
    };
    public static final WireCodec<PreviewOutput> PREVIEW_OUTPUT = new WireCodec<>() {
        @Override public String schema() { return OUTPUT_SCHEMA; }
        @Override public String encode(PreviewOutput value) { return Objects.requireNonNull(value).title(); }
        @Override public PreviewOutput decode(String value) { return new PreviewOutput(value); }
    };
    @ServerReference(id = PREVIEW_ID, module = "notes-server", exportName = "preview", inputSchema = INPUT_SCHEMA, outputSchema = OUTPUT_SCHEMA)
    public static final ServerFunction.Contract<PreviewInput,PreviewOutput> PREVIEW =
            new ServerFunction.Contract<>(PREVIEW_ID, PREVIEW_INPUT, PREVIEW_OUTPUT);
    @ServerReference(id = SAVE_ID, module = "notes-server", exportName = "save", inputSchema = STATE_SCHEMA, outputSchema = STATE_SCHEMA)
    public static final ServerFormAction.Contract<NoteState> SAVE = new ServerFormAction.Contract<>(SAVE_ID, STATE);
    public static final NoteState INITIAL = new NoteState(0, "First note", Status.READY);
    private static void text(String value) {
        if (Objects.requireNonNull(value).length() > 80) throw new IllegalArgumentException("Note text exceeds 80 characters");
    }
}
