package jx.fixture.rsc;

import java.util.List;
import java.util.Objects;
import jx.ClientReference;
import jx.NativeClientPropsContract;
import jx.NativeClientPropsContract.Child;
import jx.NativeClientPropsContract.FunctionSlot;
import jx.NativeClientPropsContract.FormSlot;
import jx.ServerFunction;
import jx.ServerFormAction;
import jx.View;
import jx.WireCodec;
import jx.fixture.rsc.NoteContracts.NoteState;
import jx.fixture.rsc.NoteContracts.PreviewInput;
import jx.fixture.rsc.NoteContracts.PreviewOutput;

/** Shared JAR contract: one data value plus explicitly typed native Flight slots. */
public record NativeNotesProps(String note, View children, ServerFunction<PreviewInput,PreviewOutput> preview,
        ServerFormAction<NoteState> save) {
    public static final String ID = "notes.native-client.v1", SCHEMA = "native-notes.v1";
    public static final Child<NativeNotesProps> CHILDREN = new Child<>("children", NativeNotesProps::children);
    public static final FunctionSlot<NativeNotesProps,PreviewInput,PreviewOutput> PREVIEW =
            new FunctionSlot<>("preview", NoteContracts.PREVIEW, NativeNotesProps::preview);
    public static final FormSlot<NativeNotesProps,NoteState> SAVE =
            new FormSlot<>("save", NoteContracts.SAVE, NativeNotesProps::save);
    @ClientReference(id = ID, module = "counter-client", exportName = "NativeNotes", propsSchema = SCHEMA)
    public static final NativeClientPropsContract<NativeNotesProps,String> CONTRACT = new NativeClientPropsContract<>(
            ID, SCHEMA, new WireCodec<>() {
                @Override public String schema() { return "native-note-id.v1"; }
                @Override public String encode(String value) { return note(value); }
                @Override public String decode(String value) { return note(value); }
            }, NativeNotesProps::note, List.of(CHILDREN, PREVIEW, SAVE),
            (note, fields) -> new NativeNotesProps(note, fields.get(CHILDREN), fields.get(PREVIEW), fields.get(SAVE)));
    public NativeNotesProps { note = note(note); Objects.requireNonNull(preview); Objects.requireNonNull(save); }
    private static String note(String value) {
        if (!"alice-note".equals(value) && !"bob-note".equals(value)) throw new IllegalArgumentException("Invalid native note props");
        return value;
    }
}
