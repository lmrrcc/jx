package jx.maven;

import java.io.IOException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/** Owns only processes started by one development session, including startup races. */
final class DevelopmentProcesses implements AutoCloseable {
    private final Set<Process> processes = ConcurrentHashMap.newKeySet();
    private final AtomicBoolean closed = new AtomicBoolean();
    Process start(ProcessBuilder builder) throws IOException {
        if (closed.get()) throw new IOException("Development session is closed");
        Process process = builder.start();
        processes.add(process);
        if (closed.get()) { stop(process); throw new IOException("Development session closed during process startup"); }
        return process;
    }
    void stop(Process process) {
        if (process == null) return;
        var children = process.descendants().toList();
        boolean interrupted = Thread.interrupted();
        try {
            process.destroy();
            if (!process.waitFor(3, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                if (!process.waitFor(3, TimeUnit.SECONDS)) throw new IllegalStateException("Owned process did not terminate: " + process.pid());
            }
        } catch (InterruptedException cancellation) { process.destroyForcibly(); interrupted = true; }
        finally {
            children.reversed().stream().filter(ProcessHandle::isAlive).forEach(ProcessHandle::destroy);
            children.reversed().stream().filter(ProcessHandle::isAlive).forEach(ProcessHandle::destroyForcibly);
            processes.remove(process);
            if (interrupted) Thread.currentThread().interrupt();
        }
    }
    void completed(Process process) { processes.remove(process); }
    @Override public void close() {
        if (!closed.compareAndSet(false, true)) return;
        processes.forEach(this::stop);
    }
}
