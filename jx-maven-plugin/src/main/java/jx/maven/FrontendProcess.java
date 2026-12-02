package jx.maven;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.apache.maven.plugin.logging.Log;

/** Parent endpoint for a single frontend process. Bounded replies, monotone ids and explicit deadlines. */
final class FrontendProcess implements AutoCloseable {
    private final Process process;
    private final DevelopmentProcesses processes;
    private final BufferedWriter input;
    private final ArrayBlockingQueue<DevSessionProtocol.Reply> replies = new ArrayBlockingQueue<>(1);
    private final Thread reader;
    private volatile IOException failure;
    private long nextId;
    private final int timeout;
    private final int port;
    FrontendProcess(ProcessBuilder builder, DevelopmentProcesses processes, Log log, int timeout) throws Exception {
        this.processes = processes; this.timeout = timeout;
        process = processes.start(builder.redirectErrorStream(true));
        input = process.outputWriter(StandardCharsets.UTF_8);
        reader = Thread.ofVirtual().name("jx-frontend-output").start(() -> {
            try (var output = process.inputReader(StandardCharsets.UTF_8)) {
                for (String line; (line = DevProtocol.line(output)) != null;) {
                    if (line.startsWith(DevSessionProtocol.PREFIX)) {
                        var reply = DevProtocol.JSON.fromJson(line.substring(DevSessionProtocol.PREFIX.length()), DevSessionProtocol.Reply.class);
                        if (reply == null || !replies.offer(reply)) throw new IOException("Unsolicited frontend control reply");
                    } else log.info("[web] " + line);
                }
                failure = new EOFException("Frontend process exited");
            } catch (IOException | RuntimeException invalid) { failure = new IOException("Frontend control failed", invalid); }
        });
        try {
            var ready = await(0);
            if (ready.phase() != DevSessionProtocol.Phase.READY || ready.port() < 1) throw new IOException("Frontend failed readiness");
            port = ready.port();
        } catch (Exception startup) { close(); throw startup; }
    }
    int port() { return port; }
    void check() throws IOException {
        if (failure != null) throw failure;
        if (!process.isAlive()) throw new IOException("Frontend process is no longer running");
    }
    DevSessionProtocol.Reply request(DevSessionProtocol.Action action) throws Exception {
        check();
        long id = ++nextId;
        input.write(DevProtocol.JSON.toJson(new DevSessionProtocol.Request(DevSessionProtocol.VERSION, id, action)));
        input.newLine(); input.flush();
        var reply = await(id);
        if (reply.phase() == DevSessionProtocol.Phase.ERROR) throw new IOException(reply.message());
        var expected = switch (action) {
            case PAUSE -> DevSessionProtocol.Phase.PAUSED;
            case PREPARE -> DevSessionProtocol.Phase.PREPARED;
            case COMMIT -> DevSessionProtocol.Phase.COMMITTED;
            case RESUME -> DevSessionProtocol.Phase.RESUMED;
            case SNAPSHOT -> DevSessionProtocol.Phase.SNAPSHOT;
        };
        if (reply.phase() != expected) throw new IOException("Unexpected frontend phase " + reply.phase());
        return reply;
    }
    private DevSessionProtocol.Reply await(long id) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(timeout);
        while (System.nanoTime() < deadline) {
            var reply = replies.poll(50, TimeUnit.MILLISECONDS);
            if (reply != null) {
                if (reply.id() != id) throw new IOException("Frontend control revision mismatch");
                return reply;
            }
            check();
        }
        throw new IOException("Frontend command timed out after " + timeout + " seconds");
    }
    @Override public void close() {
        try { input.close(); } catch (IOException ignored) { }
        processes.stop(process);
        reader.interrupt();
    }
}
