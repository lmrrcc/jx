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
