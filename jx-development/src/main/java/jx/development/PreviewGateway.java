package jx.development;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.*;
import static jx.development.PreviewProtocol.*;

/** Bounded asynchronous adapter shared by editor integrations. A UI action must
 * explicitly CLAIM a running module before REPLACE or STATUS. It never starts
 * Maven or writes sources. Calls are serialized on an owned worker; at most four
 * modules and eight queued calls are retained. Call STATUS within 30 seconds to
 * renew ownership. RELEASE restores saved sources; close cancels transport and
 * lets any remaining leases expire. No credentials leave this adapter. */
public final class PreviewGateway implements AutoCloseable {
    public record Request(String moduleUri, Action action, List<Buffer> buffers) {
        public Request {
            Objects.requireNonNull(moduleUri); Objects.requireNonNull(action);
            URI uri = URI.create(moduleUri);
            if (!"file".equals(uri.getScheme()) || uri.getQuery() != null || uri.getFragment() != null)
                throw new IllegalArgumentException("Preview requires a module file URI");
            buffers = List.copyOf(buffers);
            if (buffers.size() > MAX_BUFFERS || action != Action.REPLACE && !buffers.isEmpty())
                throw new IllegalArgumentException("Invalid preview buffer set");
            var paths = new HashSet<String>();
            long bytes = 0;
            for (Buffer buffer : buffers) {
                if (!paths.add(buffer.path())) throw new IllegalArgumentException("Duplicate preview path");
                bytes += buffer.text().getBytes(java.nio.charset.StandardCharsets.UTF_8).length;
            }
            if (bytes > 4L * MAX_TEXT) throw new IllegalArgumentException("Preview snapshot exceeds four MiB of source");
        }
        @Override public String toString() { return "EditorPreviewRequest[action=" + action + ", buffers=" + buffers.size() + "]"; }
    }
    /** UTF-16 diagnostics are valid only for the completed revision. The editor
     * must additionally compare the submitted document versions before display. */
    public record Result(long acceptedRevision, long completedRevision, String sourceRevision,
                         Phase phase, List<Problem> problems, String message) {
        public Result { problems = List.copyOf(problems); }
        static Result of(Status status) {
            return new Result(status.acceptedRevision(), status.completedRevision(), status.sourceRevision(),
                    status.phase(), status.problems(), status.message());
        }
    }
    private final ThreadPoolExecutor worker = new ThreadPoolExecutor(1, 1, 0, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(8), Thread.ofPlatform().daemon().name("jx-editor-preview").factory(),
            new ThreadPoolExecutor.AbortPolicy());
    private final Map<Path, PreviewClient> clients = new LinkedHashMap<>();
    private final Set<CompletableFuture<Result>> pending = new HashSet<>();
    private boolean closed;

    public CompletableFuture<Result> request(Request request) {
        Objects.requireNonNull(request);
        var result = new CompletableFuture<Result>();
        synchronized (this) {
            if (closed) return CompletableFuture.failedFuture(new IOException("Editor preview adapter is closed"));
            pending.add(result);
            try {
                worker.execute(() -> {
                    try {
                        if (!result.isCancelled()) result.complete(apply(request));
                    } catch (IOException | RuntimeException failure) { result.completeExceptionally(failure); }
                    finally { synchronized (this) { pending.remove(result); } }
                });
            } catch (RejectedExecutionException busy) {
                pending.remove(result); result.completeExceptionally(new IOException("Editor preview queue is full"));
            }
        }
        return result;
    }
    private Result apply(Request request) throws IOException {
        Path module = Path.of(URI.create(request.moduleUri())).toRealPath();
        PreviewClient client;
        synchronized (this) {
            if (closed) throw new IOException("Editor preview adapter is closed");
            client = clients.get(module);
            if (request.action() == Action.CLAIM) {
                if (client != null) throw new IOException("This editor already previews this module");
                if (clients.size() >= 4) throw new IOException("Stop a preview before attaching more than four modules");
                client = new PreviewClient(module);
                clients.put(module, client);
            } else if (client == null) throw new IOException("Start unsaved preview for this module first");
        }
        try {
            return switch (request.action()) {
                case CLAIM -> Result.of(client.claim());
                case REPLACE -> Result.of(client.replace(request.buffers()));
                case STATUS -> Result.of(client.status());
                case RELEASE -> {
                    client.release();
                    yield new Result(0, 0, "", Phase.BUILDING, List.of(), "Saved sources restored");
                }
            };
        } catch (IOException | RuntimeException failure) {
            if (request.action() == Action.CLAIM) remove(module, client);
            throw failure;
        } finally {
            if (request.action() == Action.RELEASE) remove(module, client);
        }
    }
    private synchronized void remove(Path module, PreviewClient client) {
        clients.remove(module, client); client.close();
    }
    @Override public synchronized void close() {
        if (closed) return;
        closed = true;
        clients.values().forEach(PreviewClient::close); clients.clear();
        pending.forEach(future -> future.cancel(false)); pending.clear();
        worker.shutdownNow();
    }
}
