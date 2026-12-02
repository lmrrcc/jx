package jx.fixture.rsc.client;

import jx.FormData;
import jx.Promise;
import jx.Views;
import jx.fixture.rsc.FileProps;
import jx.fixture.rsc.FilePropsReferences;
import jx.react.React;
import org.teavm.jso.JSObject;

/** Real public sender boundary used by the malformed native adapter tests. */
final class FilePropsProbe {
    private FilePropsProbe() {}
    static int maximumFileSize() {
        return Math.toIntExact(React.file(new byte[FormData.File.MAX_READ_BYTES], "", "", 0).size());
    }
    static JSObject createdElement(JSObject reference, String mode) {
        FormData.File file = switch (mode) {
            case "binary" -> JavaFiles.create(false);
            case "empty" -> JavaFiles.create(true);
            case "max-time" -> React.file(new byte[0], "", "", 9_007_199_254_740_991L);
            case "above-time" -> React.file(new byte[0], "", "", 9_007_199_254_740_992L);
            case "below-time" -> React.file(new byte[0], "", "", -9_007_199_254_740_992L);
            case "min-long" -> React.file(new byte[0], "", "", Long.MIN_VALUE);
            case "large" -> React.file(new byte[FormData.File.MAX_READ_BYTES + 1], "", "", 0);
            case "name" -> React.file(new byte[0], "x".repeat(1025), "", 0);
            case "type" -> React.file(new byte[0], "", "x".repeat(257), 0);
            case "null-bytes" -> React.file(null, "", "", 0);
            case "null-name" -> React.file(new byte[0], null, "", 0);
            case "null-type" -> React.file(new byte[0], "", null, 0);
            default -> throw new IllegalArgumentException("Unknown fixture file mode");
        };
        return React.element(Views.component(FilePropsReferences.bindCONTRACT(reference), new FileProps("alpha", file)));
    }
    static JSObject element(JSObject reference, JSObject nativeFile, boolean foreign) {
        FormData.File file = foreign ? new FormData.File() {
            @Override public String name() { return "invented"; }
            @Override public String type() { return ""; }
            @Override public long size() { return 0; }
            @Override public long lastModified() { return 0; }
            @Override public Promise<byte[]> readBytes(int limit) {
                throw new AssertionError("The sender must not read an unbound handle");
            }
        } : React.file(nativeFile);
        return React.element(Views.component(FilePropsReferences.bindCONTRACT(reference), new FileProps("alpha", file)));
    }
}
