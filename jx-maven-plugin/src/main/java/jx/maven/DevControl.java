package jx.maven;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/** Frontend half of the owned pipe. The normal compiler loop executes every command. */
final class DevControl implements AutoCloseable {
    private final BufferedReader input;
    private final InputStream rawInput;
    private final PrintStream output;
    private final ArrayBlockingQueue<DevSessionProtocol.Request> commands = new ArrayBlockingQueue<>(1);
    private final AtomicBoolean closed = new AtomicBoolean();
    private final AtomicLong outstanding = new AtomicLong();
    private final Thread reader;
    private volatile IOException failure;

    DevControl(InputStream input, PrintStream output, Thread owner) {
        rawInput = input;
        this.input = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8));
        this.output = output;
        reader = Thread.ofVirtual().name("jx-development-control").start(() -> {
            long previous = 0;
            try {
                for (String line; (line = DevProtocol.line(this.input)) != null;) {
                    if (line.length() > 4096) throw new IOException("Development control request exceeds limit");
                    var request = DevProtocol.JSON.fromJson(line, DevSessionProtocol.Request.class);
                    if (request == null || request.id() <= previous || !outstanding.compareAndSet(0, request.id()) || !commands.offer(request))
                        throw new IOException("Development control requests must be sequential");
                    previous = request.id();
                }
                if (!closed.get()) throw new EOFException("Development coordinator disconnected");
            } catch (IOException | RuntimeException invalid) {
                if (!closed.get()) {
                    failure = new IOException("Development control failed", invalid);
                    owner.interrupt();
                }
            }
        });
    }
    DevSessionProtocol.Request poll() throws IOException {
        if (failure != null) throw failure;
        return commands.poll();
    }
    void reply(DevSessionProtocol.Reply reply) throws IOException {
        if (reply.id() != 0 && !outstanding.compareAndSet(reply.id(), 0))
            throw new IOException("Development reply does not match the outstanding request");
        output.println(DevSessionProtocol.PREFIX + DevProtocol.JSON.toJson(reply));
        output.flush();
        if (output.checkError()) throw new IOException("Development coordinator output closed");
    }
    IOException failure() { return failure; }
    @Override public void close() throws IOException {
        if (!closed.compareAndSet(false, true)) return;
        reader.interrupt();
        // Close the owned pipe, not the synchronized BufferedReader whose read owns a monitor.
        rawInput.close();
        commands.clear();
    }
}
