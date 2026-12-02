package jx.fixture.rsc.client;

import jx.FormData;
import jx.react.React;

/** Ordinary Java application consumer: no native object, JavaScript or filesystem access. */
final class JavaFiles {
    private JavaFiles() {}
    static FormData.File create(boolean empty) {
        byte[] original = empty ? new byte[0] : new byte[] {0, -1, -128, 65};
        FormData.File file = React.file(original, empty ? "" : "\uD800report.bin",
                empty ? "text/\ninvalid" : "TEXT/PLAIN", empty ? -9_007_199_254_740_991L : -123L);
        if (original.length > 0) original[0] = 99;
        return file;
    }
}
