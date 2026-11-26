package jx.fixture.rsc.client;

import java.util.List;
import jx.fixture.rsc.CounterPropsReferences;
import jx.fixture.rsc.NativeNotesPropsReferences;
import jx.fixture.rsc.DeferredPropsReferences;
import jx.fixture.rsc.FilePropsReferences;
import jx.fixture.rsc.DatePropsReferences;
import jx.fixture.rsc.DateHandlePropsReferences;
import jx.fixture.rsc.BigIntegerPropsReferences;
import jx.fixture.rsc.BinaryPropsReferences;
import jx.fixture.rsc.BinaryKindsPropsReferences;
import jx.react.ReactClientReferences;
import org.teavm.jso.JSExport;
import org.teavm.jso.JSObject;

/** Java-only module entry. The shared JAR owns its props codec; Maven generates
 * the browser/normal-React SSR bootstrap around this native export. */
public final class ClientEntry {
    private ClientEntry() {}
    private static final JSObject MODULE = ReactClientReferences.module(List.of(
            CounterPropsReferences.exportCONTRACT(Counter.JX, Counter.Props::new),
            NativeNotesPropsReferences.exportCONTRACT(NativeNotes.JX, NativeNotes.Props::new),
            DeferredPropsReferences.exportCONTRACT(DeferredMessage.JX, DeferredMessage.Props::new),
            FilePropsReferences.exportCONTRACT(FileViewer.JX, FileViewer.Props::new),
            DatePropsReferences.exportCONTRACT(DateViewer.JX, DateViewer.Props::new),
            DateHandlePropsReferences.exportCONTRACT(DateHandles.JX, DateHandles.Props::new),
            BigIntegerPropsReferences.exportCONTRACT(BigIntegerViewer.JX, BigIntegerViewer.Props::new),
            BinaryPropsReferences.exportCONTRACT(BinaryViewer.JX, BinaryViewer.Props::new),
            BinaryKindsPropsReferences.exportCONTRACT(BinaryKindsViewer.JX, BinaryKindsViewer.Props::new)));
    public static void main(String[] arguments) {}
    @JSExport public static JSObject clientReferences() { return MODULE; }
    @JSExport public static JSObject nullableClientModule() { return ClientPropsProbe.module(); }
    @JSExport public static JSObject nullableClientElement(JSObject reference) { return ClientPropsProbe.element(reference); }
    @JSExport public static boolean originalClientPropsFailure(JSObject error) { return ClientPropsProbe.originalFailure(error); }
    @JSExport public static JSObject nativePropsProbeModule() { return NativePropsProbe.module(); }
    @JSExport public static int nativePropsDecoded() { return NativePropsProbe.decoded(); }
    @JSExport public static boolean originalNativePropsFailure(JSObject error) { return NativePropsProbe.originalFailure(error); }
    @JSExport public static JSObject nativePropsElement(JSObject reference, JSObject preview, JSObject save, String mode) {
        return NativePropsProbe.element(reference, preview, save, mode);
    }
    @JSExport public static JSObject filePropsElement(JSObject reference, JSObject file, boolean foreign) {
        return FilePropsProbe.element(reference, file, foreign);
    }
    @JSExport public static JSObject createdFileElement(JSObject reference, String mode) {
        return FilePropsProbe.createdElement(reference, mode);
    }
    @JSExport public static int maximumFileSize() { return FilePropsProbe.maximumFileSize(); }
    @JSExport public static JSObject datePropsElement(JSObject reference, String mode) {
        return DatePropsProbe.element(reference, mode);
    }
    @JSExport public static JSObject dateHandlesElement(JSObject reference, String mode) {
        return DateHandlesProbe.element(reference, mode);
    }
    @JSExport public static boolean sameNativeDate(JSObject source) { return DateHandlesProbe.sameNative(source); }
    @JSExport public static void mutateNativeDate(JSObject source, String mode) { DateHandlesProbe.mutateNative(source, mode); }
    @JSExport public static JSObject temporaryApplication() {
        return jx.react.React.element(jx.Views.component(TemporaryApp.JX,null));
    }
    @JSExport public static JSObject bigIntegerPropsElement(JSObject reference, String mode) {
        return BigIntegerPropsProbe.element(reference,mode);
    }
    @JSExport public static JSObject binaryPropsElement(JSObject reference) { return BinaryPropsProbe.element(reference); }
    @JSExport public static boolean sameNativeBinary(JSObject first, JSObject second) { return BinaryPropsProbe.same(first,second); }
    @JSExport public static int readNativeBinary(JSObject source, int index) { return BinaryPropsProbe.read(source,index); }
    @JSExport public static void writeNativeBinary(JSObject source, int index, int value) { BinaryPropsProbe.write(source,index,value); }
    @JSExport public static int copyNativeBinary(JSObject source, int maximum) { return BinaryPropsProbe.copyLength(source,maximum); }
    @JSExport public static int lengthNativeBinary(JSObject source) { return BinaryPropsProbe.length(source); }
    @JSExport public static int binaryFactory(String mode) { return BinaryPropsProbe.factory(mode); }
    @JSExport public static JSObject binaryIdentity(JSObject source) { return BinaryPropsProbe.identity(source); }
    @JSExport public static JSObject binaryKindsElement(JSObject reference) { return BinaryKindsProbe.element(reference); }
    @JSExport public static int binaryKindFactory(String kind,int length) { return BinaryKindsProbe.factory(kind,length); }
}
