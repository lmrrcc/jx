package jx.development;

import com.google.gson.Gson;
import java.io.*;
import java.net.URI;
import java.net.http.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;
import static jx.development.PreviewProtocol.*;

/** Shared Java client for IDEs and language-server adapters. Construction only
 * reads a private descriptor; claim is explicit. Methods perform blocking IO
 * with a five-second deadline and must run off UI threads. One caller serializes
 * replace/status/release; close may run concurrently to abort an active request.
 * Owners poll status at least every 30 seconds to retain the preview lease.
 * No application files are written and no wrapper is launched by this client. */
public final class PreviewClient implements AutoCloseable {
    private static final Gson JSON = new Gson();
    private final Discovery descriptor;
    private final HttpClient http;
    private final AtomicReference<CompletableFuture<?>> active = new AtomicReference<>();
    private volatile boolean closed;
    private String owner = "";
    private long revision;

    public PreviewClient(Path module) throws IOException {
        Path root = module.toRealPath(), file = root.resolve(DISCOVERY);
        for (Path part = file; !part.equals(root); part = part.getParent())
            if (Files.isSymbolicLink(part)) throw new IOException("Development session path cannot traverse symbolic links");
        try { PrivateSessionFile.check(file); }
        catch (NoSuchFileException missing) {
            throw new IOException("Start a supported fast jx:dev session for this frontend module before attaching previews", missing);
        }
        try {
            descriptor = JSON.fromJson(Files.readString(file), Discovery.class);
            if (descriptor == null || !Path.of(URI.create(descriptor.moduleUri())).toRealPath().equals(root))
                throw new IOException("Development descriptor selects another module");
            if (ProcessHandle.of(descriptor.pid()).filter(ProcessHandle::isAlive).isEmpty())
                throw new IOException("Development descriptor is stale; start jx:dev again");
        } catch (RuntimeException invalid) { throw new IOException("Invalid development session descriptor", invalid); }
        http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).followRedirects(HttpClient.Redirect.NEVER).build();
    }
    /** Acquire the only unsaved-buffer editing lease. Conflicts are explicit. */
    public synchronized Status claim() throws IOException {
        if (!owner.isEmpty()) throw new IOException("This client already owns a preview");
        Status status = send(new Command(VERSION, Action.CLAIM, "", 0, List.of()));
        if (status.owner().isEmpty()) throw new IOException("Development service did not grant ownership");
        owner = status.owner(); revision = 0;
        return status;
    }
    /** Replace the complete unsaved set, including versions of unchanged open buffers.
     * A request is never retried: callers submit their next full snapshot after an error. */
    public synchronized Status replace(List<Buffer> buffers) throws IOException {
        owned();
        return send(new Command(VERSION, Action.REPLACE, owner, ++revision, buffers));
    }
    public synchronized Status status() throws IOException {
        owned(); return send(new Command(VERSION, Action.STATUS, owner, revision, List.of()));
    }
    /** Return the module to saved sources. Closing without release expires the lease. */
    public synchronized void release() throws IOException {
        if (owner.isEmpty()) return;
        try { send(new Command(VERSION, Action.RELEASE, owner, revision, List.of())); }
        finally { owner = ""; revision = 0; }
    }
    /** Most recently submitted revision, including a request whose transport failed. */
    public synchronized long revision() { return revision; }
    private void owned() throws IOException { if (owner.isEmpty()) throw new IOException("Claim unsaved preview before sending buffers"); }
    private Status send(Command command) throws IOException {
        if (closed) throw new IOException("Preview client is closed");
        byte[] body = JSON.toJson(command).getBytes(StandardCharsets.UTF_8);
        if (body.length > MAX_REQUEST_BYTES) throw new IOException("Encoded preview request exceeds eight MiB");
        var request = HttpRequest.newBuilder(URI.create(descriptor.endpoint())).timeout(Duration.ofSeconds(5))
                .header("Authorization", "Bearer " + descriptor.token()).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofByteArray(body)).build();
        var future = http.sendAsync(request, ignored -> new BoundedBody());
        if (!active.compareAndSet(null, future)) { future.cancel(true); throw new IOException("Only one preview request may be active"); }
        try {
            if (closed) { future.cancel(true); throw new IOException("Preview client closed during request"); }
            var response = future.get(5, TimeUnit.SECONDS);
            String json = new String(response.body(), StandardCharsets.UTF_8);
            if (response.statusCode() != 200) {
                Failure failure;
                try { failure = JSON.fromJson(json, Failure.class); } catch (RuntimeException invalid) { failure = null; }
                throw new IOException("Preview request failed (" + response.statusCode() + "): "
                        + (failure == null ? "invalid service response" : failure.code() + ": " + failure.message()));
            }
            Status status = JSON.fromJson(json, Status.class);
            if (status == null || !descriptor.session().equals(status.session()))
                throw new IOException("Development session changed; attach again");
            if (command.action() != Action.CLAIM && command.action() != Action.RELEASE && !owner.equals(status.owner()))
                throw new IOException("Preview owner changed");
            return status;
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt(); throw new IOException("Preview request interrupted", interrupted);
        } catch (ExecutionException | TimeoutException | RuntimeException failure) {
            throw new IOException("Preview request did not complete", failure);
        } finally { active.compareAndSet(future, null); if (!future.isDone()) future.cancel(true); }
    }
    @Override public void close() {
        closed = true;
        var future = active.getAndSet(null); if (future != null) future.cancel(true);
        http.shutdownNow();
    }
    private static final class BoundedBody implements HttpResponse.BodySubscriber<byte[]> {
        private final CompletableFuture<byte[]> completion = new CompletableFuture<>();
        private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        private Flow.Subscription subscription;
        @Override public CompletionStage<byte[]> getBody() { return completion; }
        @Override public void onSubscribe(Flow.Subscription value) { subscription = value; value.request(1); }
        @Override public void onNext(List<ByteBuffer> chunks) {
            long size = bytes.size();
            for (ByteBuffer chunk : chunks) size += chunk.remaining();
            if (size > MAX_RESPONSE_BYTES) {
                subscription.cancel(); completion.completeExceptionally(new IOException("Preview response exceeds limit")); return;
            }
            for (ByteBuffer chunk : chunks) { byte[] data = new byte[chunk.remaining()]; chunk.get(data); bytes.writeBytes(data); }
            subscription.request(1);
        }
        @Override public void onError(Throwable error) { completion.completeExceptionally(error); }
        @Override public void onComplete() { completion.complete(bytes.toByteArray()); }
    }
}
