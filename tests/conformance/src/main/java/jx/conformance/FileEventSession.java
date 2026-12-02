package jx.conformance;

import java.util.List;
import java.util.function.Consumer;
import jx.Async;
import jx.FormData;

/** Per-mount file snapshots; delayed reads cannot publish after disposal or replacement. */
public final class FileEventSession {
    private List<FormData.File> files = List.of();
    private long generation;
    private boolean active;

    public void activate() { active = true; generation++; }
    public void dispose() { active = false; generation++; files = List.of(); }

    public String capture(String source, List<FormData.File> first, List<FormData.File> second) {
        boolean same = first.size() == second.size();
        for (int i = 0; i < first.size(); i++) same &= first.get(i) == second.get(i);
        boolean previous = !files.isEmpty() && !first.isEmpty() && files.getFirst() == first.getFirst();
        boolean immutable = false;
        if (!first.isEmpty()) {
            try { first.add(first.getFirst()); }
            catch (UnsupportedOperationException expected) { immutable = true; }
        }
        files = first;
        generation++;
        StringBuilder result = new StringBuilder(source + ":" + first.size() + ";same=" + same
                + ";previous=" + previous + ";immutable=" + immutable);
        for (FormData.File file : first) result.append('|').append(file.name()).append(':')
                .append(file.type()).append(':').append(file.size()).append(':').append(file.lastModified());
        return result.toString();
    }

    public void read(Consumer<String> publish) {
        List<FormData.File> captured = files;
        long owner = ++generation;
        Async.run(() -> {
            StringBuilder result = new StringBuilder();
            for (FormData.File file : captured) {
                if (!result.isEmpty()) result.append('|');
                result.append(file.name()).append('=');
                byte[] bytes = Async.await(file.readBytes(16));
                for (int i = 0; i < bytes.length; i++) {
                    if (i != 0) result.append(',');
                    result.append(Byte.toUnsignedInt(bytes[i]));
                }
            }
            return result.isEmpty() ? "empty" : result.toString();
        }).whenSettled(value -> { if (active && generation == owner) publish.accept(value); },
                failure -> { if (active && generation == owner) publish.accept("rejected:read"); });
    }
}
