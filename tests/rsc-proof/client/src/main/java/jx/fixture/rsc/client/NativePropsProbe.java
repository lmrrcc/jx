package jx.fixture.rsc.client;

import java.util.List;
import jx.*;
import jx.fixture.rsc.NativeNotesProps;
import jx.fixture.rsc.NativeNotesPropsReferences;
import jx.fixture.rsc.NoteContracts;
import jx.react.React;
import jx.react.ReactClientReferences;
import jx.react.ReactServerFunctions;
import org.teavm.jso.JSExceptions;
import org.teavm.jso.JSObject;

/** Fixture-only malformed adapter and native error identity probes. */
final class NativePropsProbe {
    private NativePropsProbe() {}
    private record Props(String text, View children) {}
    private static final RuntimeException FAILURE = new IllegalStateException("original native props codec failure");
    private static int decoded;
    private static final NativeClientPropsContract.Child<Props> CHILD = new NativeClientPropsContract.Child<>("children", Props::children);
    private static final NativeClientPropsContract<Props,String> CONTRACT = new NativeClientPropsContract<>(
            "probe.native", "native-probe.v1", new WireCodec<>() {
                @Override public String schema() { return "native-probe-data.v1"; }
                @Override public String encode(String value) { return value; }
                @Override public String decode(String value) { decoded++; if (value.equals("throw")) throw FAILURE; return value; }
            }, Props::text, List.of(CHILD), (text, reader) -> new Props(text, reader.get(CHILD)));
    private static final ComponentType<Props> COMPONENT = new ComponentType<>("NativePropsProbe",
            props -> props.text().equals("deferred:")
                    ? Views.component(NativeChildBoundary.JX, new NativeChildBoundary.Props(props.children()))
                    : Views.element("output", Attributes.create(), props.text(), props.children()));
    private static final JSObject MODULE = ReactClientReferences.module(List.of(
            ReactClientReferences.export(CONTRACT, COMPONENT, value -> value)));
    static JSObject module() { return MODULE; }
    static int decoded() { return decoded; }
    static boolean originalFailure(JSObject value) { return JSExceptions.getJavaException(value) == FAILURE; }
    static JSObject element(JSObject reference, JSObject preview, JSObject save, String mode) {
        var previewHandle = ReactServerFunctions.bind(NoteContracts.PREVIEW, preview);
        var saveHandle = ReactServerFunctions.bindForm(NoteContracts.SAVE, save);
        if (mode.equals("unbound-function")) previewHandle = new ServerFunction<>(NoteContracts.PREVIEW, ignored -> { throw new AssertionError("Must not invoke"); });
        if (mode.equals("foreign-contract")) previewHandle = ReactServerFunctions.bind(new ServerFunction.Contract<>(
                NoteContracts.PREVIEW.id(), NoteContracts.PREVIEW.input(), NoteContracts.PREVIEW.output()), preview);
        if (mode.equals("unbound-form")) saveHandle = new ServerFormAction<>(NoteContracts.SAVE, (previous, fields) -> { throw new AssertionError("Must not invoke"); });
        View children = mode.equals("null-child") ? null : Views.childrenValue((Object) new Object[] {
                Views.element("i", Attributes.create().attr("key", "part"), "first"), null, List.of("tail")});
        return React.element(Views.component(NativeNotesPropsReferences.bindCONTRACT(reference),
                new NativeNotesProps("alice-note", children, previewHandle, saveHandle)));
    }
}
