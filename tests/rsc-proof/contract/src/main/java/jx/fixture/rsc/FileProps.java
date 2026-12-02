package jx.fixture.rsc;

import java.util.List;
import java.util.Objects;
import jx.ClientReference;
import jx.FormData;
import jx.NativeClientPropsContract;
import jx.NativeClientPropsContract.FileSlot;
import jx.WireCodec;

/** One shared native file schema, independently compiled for server and browser. */
public record FileProps(String label, FormData.File attachment) {
    public static final FileSlot<FileProps> ATTACHMENT = new FileSlot<>("attachment", 32, FileProps::attachment);
    @ClientReference(id = "file.client.v1", module = "counter-client", exportName = "FileViewer", propsSchema = "file-props.v1")
    public static final NativeClientPropsContract<FileProps,String> CONTRACT = new NativeClientPropsContract<>(
            "file.client.v1", "file-props.v1", new WireCodec<>() {
                public String schema() { return "file-label.v1"; }
                public String encode(String value) { return label(value); }
                public String decode(String value) { return label(value); }
            }, FileProps::label, List.of(ATTACHMENT), (label, fields) -> new FileProps(label, fields.get(ATTACHMENT)));
    public FileProps { label = label(label); Objects.requireNonNull(attachment); }
    private static String label(String value) {
        if (!Objects.requireNonNull(value).matches("[a-z]{1,32}")) throw new IllegalArgumentException("Invalid file label");
        return value;
    }
}
