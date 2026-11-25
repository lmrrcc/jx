package jx.conformance;

import java.util.List;
import jx.Async;
import jx.FormData;
import jx.Promise;

/** Per-mount action gate; no global submission or file retention. */
public final class FileFormSession {
    private static final class Mount {
        boolean disposed;
        Promise.Resolver<Void> gate;
        FormData.File captured;
    }
    private Mount mount;
    public void activate() { mount = new Mount(); }
    public void dispose() {
        Mount old = mount;
        if (old == null || old.disposed) return;
        old.disposed = true;
        old.captured = null;
        if (old.gate != null) { var gate = old.gate; old.gate = null; gate.resolve(null); }
    }
    public void release() {
        Mount owner = mount;
        if (owner != null && owner.gate != null) { var gate = owner.gate; owner.gate = null; gate.resolve(null); }
    }
    public boolean sameFile(FormData data) { return mount != null && mount.captured == data.getValue("item"); }

    public Promise<String> submit(String previous, FormData data) {
        Mount owner = mount;
        if (owner == null || owner.disposed) return Promise.resolved(previous);
        if (owner.gate != null) throw new IllegalStateException("Concurrent file action");
        FormData.File first = file(data.getValue("item"));
        owner.captured = first;
        Bench.log("file snapshot " + describe(data));
        Bench.log("file queries " + data.get("item") + ":" + String.join(",", data.getAll("item"))
                + ":" + data.has("item") + ":" + data.has("absent") + ":" + (data.getValue("absent") == null));
        List<FormData.Value> values = data.getAllValues("item");
        Bench.log("file identity " + (first == values.getFirst() && first == data.entries().get(1).value()));
        Bench.log("file modified " + first.lastModified());
        Bench.log("file blank " + (data.getValue("blank") instanceof FormData.Text text && text.value().isEmpty())
                + ":" + data.getAllValues("blank").size());
        Promise<Void> gate = Promise.create(resolver -> owner.gate = resolver);
        return Async.run(() -> {
            Async.await(gate);
            if (owner.disposed) return previous;
            try {
                if (first.size() > FormData.File.MAX_READ_BYTES) {
                    Async.await(first.readBytes(FormData.File.MAX_READ_BYTES));
                    return "unexpected oversized read";
                }
                byte[] one = Async.await(first.readBytes(3));
                String original = bytes(one);
                if (one.length > 0) one[0] = 99;
                byte[] two = Async.await(first.readBytes(3));
                FormData.File second = file(values.get(1));
                byte[] secondBytes = Async.await(second.readBytes(2));
                byte[] empty = Async.await(file(data.getValue("empty")).readBytes(0));
                boolean limited;
                try { Async.await(first.readBytes(2)); limited = false; }
                catch (IllegalArgumentException expected) { limited = true; }
                boolean negative = false;
                boolean ceiling = false;
                try { first.readBytes(-1); } catch (IllegalArgumentException expected) { negative = true; }
                try { first.readBytes(FormData.File.MAX_READ_BYTES + 1); } catch (IllegalArgumentException expected) { ceiling = true; }
                return original + ";fresh=" + (one != two) + ";again=" + bytes(two)
                        + ";second=" + bytes(secondBytes) + ";empty=" + empty.length
                        + ";limited=" + limited + ";invalid=" + negative + "," + ceiling;
            } catch (IllegalArgumentException limited) {
                return "rejected:limit:size=" + first.size();
            } catch (RuntimeException failed) {
                return "rejected:read";
            } finally { owner.captured = null; }
        });
    }

    private static FormData.File file(FormData.Value value) {
        if (value instanceof FormData.File file) return file;
        throw new IllegalArgumentException("Expected submitted file");
    }
    private static String bytes(byte[] value) {
        StringBuilder result = new StringBuilder();
        for (byte item : value) { if (!result.isEmpty()) result.append(','); result.append(Byte.toUnsignedInt(item)); }
        return result.toString();
    }
    public static String describe(FormData data) {
        StringBuilder result = new StringBuilder();
        for (FormData.Entry entry : data.entries()) {
            if (!result.isEmpty()) result.append('|');
            result.append(entry.name()).append('=');
            switch (entry.value()) {
                case FormData.Text text -> result.append("text:").append(text.value());
                case FormData.File file -> result.append("file:").append(file.name()).append(':')
                        .append(file.type()).append(':').append(file.size());
            }
        }
        return result.toString();
    }
}
