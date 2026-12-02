package jx;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NativeFileSlotTest {
    private record Props(FormData.File file) {}
    @Test void byteLimitIsExplicitCanonicalAndPartOfTheNativeLayout() {
        var empty = new NativeClientPropsContract.FileSlot<>("file", 0, Props::file);
        assertEquals(new NativeClientPropsContract.Metadata("file", NativeClientPropsContract.Kind.FILE,
                "", "0", "native-file.v1"), empty.metadata());
        assertDoesNotThrow(() -> new NativeClientPropsContract.FileSlot<>("file", FormData.File.MAX_READ_BYTES, Props::file));
        assertThrows(IllegalArgumentException.class, () -> new NativeClientPropsContract.FileSlot<>("file", -1, Props::file));
        assertThrows(IllegalArgumentException.class, () -> new NativeClientPropsContract.FileSlot<>("file", FormData.File.MAX_READ_BYTES + 1, Props::file));
        for (String invalid : List.of("-1", "00", "8388609", "99999999", "1.0", " 1", ""))
            assertThrows(IllegalArgumentException.class, () -> new NativeClientPropsContract.Metadata(
                    "file", NativeClientPropsContract.Kind.FILE, "", invalid, "native-file.v1"));
        assertThrows(IllegalArgumentException.class, () -> new NativeClientPropsContract.Metadata(
                "file", NativeClientPropsContract.Kind.FILE, "authority", "4", "native-file.v1"));
    }

    @Test void equalLookingForeignFileSlotsFailBeforeReaderCalls() {
        var file = new NativeClientPropsContract.FileSlot<>("file", 4, Props::file);
        var foreign = new NativeClientPropsContract.FileSlot<>("file", 4, Props::file);
        var contract = new NativeClientPropsContract<>("file.test", "v1", new WireCodec<String>() {
            public String schema() { return "text.v1"; }
            public String encode(String value) { return value; }
            public String decode(String value) { return value; }
        }, (Props value) -> "label", List.of(file), (label, reader) -> new Props(reader.get(foreign)));
        var reader = new NativeClientPropsContract.Reader<Props>() {
            public View get(NativeClientPropsContract.Child<Props> field) { throw new AssertionError(); }
            public <I,O> ServerFunction<I,O> get(NativeClientPropsContract.FunctionSlot<Props,I,O> field) { throw new AssertionError(); }
            public <S> ServerFormAction<S> get(NativeClientPropsContract.FormSlot<Props,S> field) { throw new AssertionError(); }
            public FormData.File get(NativeClientPropsContract.FileSlot<Props> field) { throw new AssertionError("Must reject foreign field first"); }
        };
        assertThrows(IllegalArgumentException.class, () -> contract.decode("label", reader));
        assertEquals(0, contract.index(file));
    }
}
