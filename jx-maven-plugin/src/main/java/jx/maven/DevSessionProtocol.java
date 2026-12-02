package jx.maven;

import java.util.Objects;

/** Private parent/child control over owned process pipes, never a browser endpoint.
 * One request is outstanding and at most one prepared frontend generation exists. */
final class DevSessionProtocol {
    static final int VERSION = 1;
    static final String PREFIX = "JX_SESSION ";
    enum Action { PAUSE, PREPARE, COMMIT, RESUME, SNAPSHOT }
    enum Phase { READY, PAUSED, PREPARED, COMMITTED, RESUMED, SNAPSHOT, ERROR }
    record Request(int protocol, long id, Action action) {
        Request {
            if (protocol != VERSION || id < 1) throw new IllegalArgumentException("Invalid development control version/id");
            Objects.requireNonNull(action);
        }
    }
    record Reply(int protocol, long id, Phase phase, String revision, String message, int port, long generation) {
        Reply {
            if (protocol != VERSION || id < 0 || port < 0 || port > 65535 || generation < 0)
                throw new IllegalArgumentException("Invalid development reply");
            Objects.requireNonNull(phase); Objects.requireNonNull(revision); Objects.requireNonNull(message);
            if (!revision.isEmpty() && !revision.matches("[a-f0-9]{64}") || message.length() > 4096)
                throw new IllegalArgumentException("Invalid development reply payload");
            if ((phase == Phase.READY) != (id == 0)) throw new IllegalArgumentException("Invalid development handshake id");
        }
    }
    private DevSessionProtocol() {}
}
