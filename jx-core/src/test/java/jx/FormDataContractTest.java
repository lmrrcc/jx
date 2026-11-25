package jx;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class FormDataContractTest {
    private static final FormData.File FILE = new FormData.File() {
        public String name() { return "sample.bin"; }
        public String type() { return "application/octet-stream"; }
        public long size() { return 3; }
        public long lastModified() { return -1; }
        public Promise<byte[]> readBytes(int limit) { throw new UnsupportedOperationException("JVM contract fixture"); }
    };

    private record Snapshot(List<FormData.Entry> entries) implements FormData {
        Snapshot { entries = List.copyOf(entries); }
        public String get(String name) { return getValue(name) instanceof Text text ? text.value() : null; }
        public List<String> getAll(String name) {
            return getAllValues(name).stream().filter(Text.class::isInstance).map(Text.class::cast).map(Text::value).toList();
        }
        public boolean has(String name) { return getValue(name) != null; }
    }

    @Test void mixedEntriesPreserveDuplicatesOrderEmptyTextAndFirstFile() {
        FormData data = new Snapshot(List.of(new FormData.Entry("item", FILE),
            new FormData.Entry("other", new FormData.Text("")), new FormData.Entry("item", new FormData.Text("tail")),
            new FormData.Entry("item", FILE)));
        assertSame(FILE, data.getValue("item"));
        assertEquals(List.of(FILE, new FormData.Text("tail"), FILE), data.getAllValues("item"));
        assertEquals(List.of("item", "other", "item", "item"), data.entries().stream().map(FormData.Entry::name).toList());
        assertNull(data.get("item"));
        assertEquals(List.of("tail"), data.getAll("item"));
        assertTrue(data.has("item"));
        assertEquals("", data.get("other"));
        assertNull(data.getValue("absent"));
        assertEquals(List.of(), data.getAllValues("absent"));
        assertThrows(UnsupportedOperationException.class, () -> data.getAllValues("item").clear());
    }

    @Test void textAndEntryRejectNullButPermitEmptyStrings() {
        assertThrows(NullPointerException.class, () -> new FormData.Text(null));
        assertThrows(NullPointerException.class, () -> new FormData.Entry(null, FILE));
        assertThrows(NullPointerException.class, () -> new FormData.Entry("file", null));
        assertEquals(new FormData.Entry("", new FormData.Text("")), new FormData.Entry("", new FormData.Text("")));
        FormData data = new Snapshot(List.of());
        assertThrows(NullPointerException.class, () -> data.getValue(null));
        assertThrows(NullPointerException.class, () -> data.getAllValues(null));
    }

    @Test void legacyTextAdapterStillCompilesAndDoesNotPretendToEnumerateFiles() {
        FormData legacy = new FormData() {
            public String get(String name) { return "text"; }
            public List<String> getAll(String name) { return List.of("text"); }
            public boolean has(String name) { return true; }
        };
        assertEquals("text", legacy.get("field"));
        assertTrue(legacy.has("field"));
        assertThrows(UnsupportedOperationException.class, legacy::entries);
        assertThrows(UnsupportedOperationException.class, () -> legacy.getValue("field"));
        assertThrows(UnsupportedOperationException.class, () -> legacy.getAllValues("field"));
    }

    @Test void snapshotOwnsItsListAndRetainsTypedFileWithoutReadingIt() {
        var source = new ArrayList<>(List.of(new FormData.Entry("file", FILE)));
        FormData data = new Snapshot(source);
        source.clear();
        assertEquals(1, data.entries().size());
        assertSame(FILE, data.entries().getFirst().value());
        assertThrows(UnsupportedOperationException.class, () -> data.entries().clear());
        assertEquals(-1, FILE.lastModified());
    }
}
