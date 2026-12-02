package jx.development;

import com.google.gson.Gson;
import com.sun.net.httpserver.*;
import java.io.*;
import java.net.*;
import java.nio.channels.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.LongSupplier;
import static jx.development.PreviewProtocol.*;

/** Authenticated loopback editor transport owned by one running frontend.
 * HTTP threads only accept immutable snapshots; the caller's compiler thread
 * owns compilation/publication. One owner lease lasts 30 seconds and STATUS renews
 * it. Closing or expiring a lease returns compilation to saved files. */
public final class PreviewSession implements AutoCloseable {
    private static final Gson JSON = new Gson();
    private static final long LEASE_NANOS = TimeUnit.SECONDS.toNanos(30);
    /** Snapshot identity includes the ownership capability and its monotone revision.
     * Treat owner as a credential; it must never enter browser payloads or logs. */
    public record Snapshot(String owner, long revision, List<Buffer> buffers) {
        public Snapshot { buffers = List.copyOf(buffers); }
        @Override public String toString() { return "PreviewSnapshot[revision=" + revision + ", buffers=" + buffers.size() + "]"; }
    }
    private final Path module;
    private final Path discoveryFile;
    private final String token = random();
    private final String session = random();
    private final HttpServer server;
    private final ExecutorService requests = new ThreadPoolExecutor(4, 4, 0, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(8), Thread.ofPlatform().daemon().name("jx-preview-http-", 0).factory(), new ThreadPoolExecutor.AbortPolicy());
    private final ScheduledThreadPoolExecutor deadlines = new ScheduledThreadPoolExecutor(1, Thread.ofPlatform().daemon().name("jx-preview-deadlines").factory());
    private final Set<HttpExchange> active = ConcurrentHashMap.newKeySet();
    private final AtomicBoolean closed = new AtomicBoolean();
    private final FileChannel lockChannel;
    private final FileLock fileLock;
    private final LongSupplier clock;
    private Snapshot snapshot = new Snapshot("", 0, List.of());
    private long touched;
    private long completed;
    private String sourceRevision = "";
    private Phase phase = Phase.STARTING;
    private List<Problem> problems = List.of();
    private String message = "";

    public PreviewSession(Path module) throws IOException { this(module, System::nanoTime); }
    PreviewSession(Path module, LongSupplier clock) throws IOException {
        this.module = module.toRealPath(); this.clock = clock;
        discoveryFile = this.module.resolve(DISCOVERY);
        Path directory = discoveryFile.getParent();
        for (Path part = directory; !part.equals(this.module); part = part.getParent())
            if (Files.isSymbolicLink(part)) throw new IOException("Development metadata directory cannot be a symlink");
        Files.createDirectories(directory);
        lockChannel = FileChannel.open(directory.resolve("editor-session.lock"), StandardOpenOption.CREATE, StandardOpenOption.WRITE, LinkOption.NOFOLLOW_LINKS);
        try {
            FileLock acquired;
            try { acquired = lockChannel.tryLock(); } catch (OverlappingFileLockException owned) { acquired = null; }
            if (acquired == null) throw new IOException("A development service already owns this module");
            fileLock = acquired;
        } catch (IOException failure) { lockChannel.close(); throw failure; }
        HttpServer candidate = null;
        try {
            candidate = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 16);
            server = candidate; server.setExecutor(requests); deadlines.setRemoveOnCancelPolicy(true);
            server.createContext("/v1/preview", this::handle);
            server.start();
            var descriptor = new Discovery(VERSION, session, this.module.toUri().toString(),
                    "http://127.0.0.1:" + server.getAddress().getPort() + "/v1/preview", token, ProcessHandle.current().pid());
            Path temporary = PrivateSessionFile.create(directory, ".editor-session-");
            try {
                Files.writeString(temporary, JSON.toJson(descriptor));
                Files.move(temporary, discoveryFile, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } finally { Files.deleteIfExists(temporary); }
        } catch (IOException | RuntimeException failure) {
            if (candidate != null) candidate.stop(0);
            requests.shutdownNow(); deadlines.shutdownNow(); fileLock.release(); lockChannel.close();
            throw failure;
        }
    }
    /** Read on the compiler thread; an expired lease is discarded before returning. */
    public synchronized Snapshot snapshot() { expire(); return snapshot; }
    public synchronized boolean current(Snapshot expected) { expire(); return snapshot.equals(expected); }
    /** Record diagnostics only if the compiler result still belongs to the current
     * editor snapshot. The caller separately compares the saved-source fingerprint.
     * At most 100 diagnostics fitting the bounded response are retained. */
    public synchronized void completed(Snapshot expected, String revision, boolean success, List<Problem> diagnostics, String detail) {
        if (!current(expected)) return;
        var bounded = new ArrayList<Problem>();
        int bytes = 0;
        for (Problem problem : diagnostics) {
            bytes += JSON.toJson(problem).getBytes(StandardCharsets.UTF_8).length + 1;
            if (bounded.size() == 100 || bytes > MAX_RESPONSE_BYTES - 32 * 1024) break;
            bounded.add(problem);
        }
        var status = new Status(VERSION, session, expected.owner(), expected.revision(), expected.revision(),
                revision, success ? Phase.READY : Phase.FAILED, bounded, detail);
        sourceRevision = status.sourceRevision(); completed = status.completedRevision();
        problems = status.problems(); message = status.message(); phase = status.phase();
    }
    public synchronized void phase(Phase value) { phase = Objects.requireNonNull(value); }
    private synchronized Status command(Command command) throws IOException {
        expire();
        if (closed.get()) throw new Rejected("CLOSED", "Development service stopped", 503);
        if (command.action() == Action.CLAIM) {
            if (phase == Phase.STARTING) throw new Rejected("STARTING", "Wait for the development compiler to become ready", 409);
            if (!snapshot.owner().isEmpty()) throw new Rejected("OWNED", "Another editor owns unsaved preview; stop it before attaching", 409);
            snapshot = new Snapshot(random(), 0, List.of()); completed = 0; problems = List.of();
            phase = Phase.BUILDING; message = "";
        } else if (!same(command.owner(), snapshot.owner())) throw new Rejected("OWNER", "Preview ownership expired or belongs to another editor", 409);
        if (command.action() == Action.REPLACE) {
            if (command.revision() <= snapshot.revision()) throw new Rejected("STALE", "Preview revision must increase", 409);
            Map<String, Buffer> previous = new HashMap<>();
            snapshot.buffers().forEach(b -> previous.put(b.path(), b));
            for (Buffer buffer : command.buffers()) {
                validatePath(buffer.path());
                Buffer before = previous.get(buffer.path());
                if (before != null && (buffer.version() < before.version()
                        || buffer.version() == before.version() && !buffer.text().equals(before.text())))
                    throw new Rejected("STALE", "Document versions cannot move backwards or change text at the same version", 409);
            }
            snapshot = new Snapshot(snapshot.owner(), command.revision(), command.buffers());
            phase = Phase.BUILDING; problems = List.of(); message = "";
        } else if (command.action() == Action.RELEASE) {
            snapshot = new Snapshot("", 0, List.of()); completed = 0; problems = List.of(); phase = Phase.BUILDING;
        }
        touched = clock.getAsLong();
        return new Status(VERSION, session, snapshot.owner(), snapshot.revision(), completed, sourceRevision, phase, problems, message);
    }
    private void expire() {
        if (!snapshot.owner().isEmpty() && clock.getAsLong() - touched > LEASE_NANOS) {
            snapshot = new Snapshot("", 0, List.of()); completed = 0; problems = List.of(); phase = Phase.BUILDING; message = "";
        }
    }
    private void validatePath(String relative) throws IOException {
        Path target = module.resolve(relative).normalize();
        if (!target.startsWith(module)) throw new Rejected("PATH", "Preview path escapes module", 400);
        for (Path part = target; !part.equals(module); part = part.getParent())
            if (Files.isSymbolicLink(part)) throw new Rejected("PATH", "Preview buffers cannot traverse symbolic links", 400);
    }
    private void handle(HttpExchange exchange) throws IOException {
        active.add(exchange);
        ScheduledFuture<?> deadline;
        try { deadline = deadlines.schedule(exchange::close, 10, TimeUnit.SECONDS); }
        catch (RejectedExecutionException closing) { active.remove(exchange); exchange.close(); return; }
        try (exchange) {
            if (closed.get()) { respond(exchange, 503, new Failure("CLOSED", "Development service stopped")); return; }
            if (!exchange.getRemoteAddress().getAddress().isLoopbackAddress()
                    || !("127.0.0.1:" + server.getAddress().getPort()).equals(exchange.getRequestHeaders().getFirst("Host"))
                    || exchange.getRequestHeaders().containsKey("Origin")) {
                respond(exchange, 403, new Failure("ORIGIN", "Editor endpoint accepts only local non-browser clients")); return;
            }
            if (!same("Bearer " + token, exchange.getRequestHeaders().getFirst("Authorization"))) {
                respond(exchange, 401, new Failure("AUTH", "Invalid development credential")); return;
            }
            if (!"POST".equals(exchange.getRequestMethod()) || !"/v1/preview".equals(exchange.getRequestURI().toString())) {
                respond(exchange, 405, new Failure("METHOD", "Use POST /v1/preview")); return;
            }
            byte[] bytes = exchange.getRequestBody().readNBytes(MAX_REQUEST_BYTES + 1);
            if (bytes.length > MAX_REQUEST_BYTES) { respond(exchange, 413, new Failure("SIZE", "Preview request exceeds eight MiB")); return; }
            try {
                var command = JSON.fromJson(new String(bytes, StandardCharsets.UTF_8), Command.class);
                if (command == null) throw new IllegalArgumentException("Missing command");
                respond(exchange, 200, command(command));
            } catch (Rejected rejected) { respond(exchange, rejected.status, new Failure(rejected.code, rejected.getMessage())); }
            catch (RuntimeException invalid) { respond(exchange, 400, new Failure("INVALID", "Invalid preview command")); }
        } finally { active.remove(exchange); deadline.cancel(false); }
    }
    private static void respond(HttpExchange exchange, int status, Object value) throws IOException {
        byte[] body = JSON.toJson(value).getBytes(StandardCharsets.UTF_8);
        if (body.length > MAX_RESPONSE_BYTES) throw new IOException("Development response exceeds limit");
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        exchange.sendResponseHeaders(status, body.length); exchange.getResponseBody().write(body);
    }
    private static boolean same(String first, String second) {
        return first != null && second != null && MessageDigest.isEqual(first.getBytes(StandardCharsets.UTF_8), second.getBytes(StandardCharsets.UTF_8));
    }
    private static String random() { byte[] bytes = new byte[32]; new SecureRandom().nextBytes(bytes); return HexFormat.of().formatHex(bytes); }
    private static final class Rejected extends IOException {
        final String code; final int status;
        Rejected(String code, String message, int status) { super(message); this.code = code; this.status = status; }
    }
    @Override public void close() throws IOException {
        if (!closed.compareAndSet(false, true)) return;
        server.stop(0); active.forEach(HttpExchange::close); requests.shutdownNow(); deadlines.shutdownNow();
        try {
            if (Files.isRegularFile(discoveryFile, LinkOption.NOFOLLOW_LINKS) && Files.size(discoveryFile) <= 8192) {
                Discovery current = null;
                try { current = JSON.fromJson(Files.readString(discoveryFile), Discovery.class); }
                catch (RuntimeException invalid) { /* A descriptor replaced externally is no longer ours. */ }
                if (current != null && session.equals(current.session())) Files.deleteIfExists(discoveryFile);
            }
        }
        finally { fileLock.release(); lockChannel.close(); }
    }
}
