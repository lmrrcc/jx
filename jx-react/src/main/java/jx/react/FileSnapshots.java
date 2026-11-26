package jx.react;

import java.util.ArrayList;
import java.util.List;
import jx.FormData;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;

/** Copies native FileList membership while keeping the shared generation-owned file handles. */
final class FileSnapshots {
    private FileSnapshots() {}

    static List<FormData.File> capture(JSObject files, int maxFiles) {
        if (maxFiles < 0) throw new IllegalArgumentException("File count limit must be nonnegative");
        if (files == null) return List.of();
        int count = count(files);
        if (count > maxFiles) throw new IllegalArgumentException("File count exceeds the requested limit");
        List<FormData.File> result = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            if (!(BrowserFiles.value(item(files, index)) instanceof FormData.File file))
                throw new IllegalStateException("Native FileList returned a non-file entry");
            result.add(file);
        }
        return List.copyOf(result);
    }

    // Intrinsic access checks the native brand, including cross-realm FileLists; arbitrary
    // array-like objects and their item/length overrides are not accepted as browser files.
    @JSBody(params = "files", script = """
        var size = Object.getOwnPropertyDescriptor(FileList.prototype, 'length').get.call(files);
        if (!Number.isSafeInteger(size) || size < 0 || size > 2147483647)
            throw new RangeError('Invalid native FileList length');
        return size;
        """) private static native int count(JSObject files);
    @JSBody(params = {"files", "index"}, script = "return FileList.prototype.item.call(files, index);")
    private static native JSObject item(JSObject files, int index);
}
