package jx.development;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Versioned editor/development-service values. All strings are non-null and lists
 * are immutable. Buffers replace a complete editor snapshot; they never save files.
 * Source positions are half-open UTF-16 offsets in the submitted text. */
public final class PreviewProtocol {
    public static final int VERSION = 1;
    public static final int MAX_BUFFERS = 64;
    public static final int MAX_TEXT = 1_048_576;
    public static final int MAX_REQUEST_BYTES = 8 * 1_048_576;
    public static final int MAX_RESPONSE_BYTES = 512 * 1024;
    public static final String DISCOVERY = "target/jx/editor-session.json";
    public enum Action { CLAIM, REPLACE, STATUS, RELEASE }
    public enum Phase { STARTING, READY, BUILDING, FAILED, PAUSED }

    /** A module-relative authored source and its native editor document version.
     * Empty text means an empty file, not deletion; omitted files use saved content. */
    public record Buffer(String path, long version, String text) {
        public Buffer {
            Objects.requireNonNull(path); Objects.requireNonNull(text);
            if (!sourcePath(path) || version < 0 || version > 9_007_199_254_740_991L || text.length() > MAX_TEXT)
                throw new IllegalArgumentException("Invalid or oversized preview buffer");
        }
    }
    /** Capability file written by the owned service, readable only by the current user.
     * The token is a credential; never log or send it to a browser. */
    public record Discovery(int protocol, String session, String moduleUri, String endpoint, String token, long pid) {
        public Discovery {
            if (protocol != VERSION || pid < 1) throw new IllegalArgumentException("Unsupported development session");
            secret(session); secret(token);
            URI module = URI.create(Objects.requireNonNull(moduleUri));
            if (!"file".equals(module.getScheme()) || module.getRawQuery() != null || module.getFragment() != null)
                throw new IllegalArgumentException("Development module must be a local file URI");
            URI uri = URI.create(Objects.requireNonNull(endpoint));
            if (!"http".equals(uri.getScheme()) || !"127.0.0.1".equals(uri.getHost()) || uri.getPort() < 1
                    || uri.getPort() > 65535 || !"/v1/preview".equals(uri.getRawPath()) || uri.getUserInfo() != null
                    || uri.getRawQuery() != null || uri.getFragment() != null)
                throw new IllegalArgumentException("Invalid local preview endpoint");
        }
        @Override public String toString() { return "Discovery[protocol=" + protocol + ", moduleUri=" + moduleUri + ", credentials=redacted]"; }
    }
    /** CLAIM has an empty owner and revision zero. Every other command carries the
     * returned owner capability. REPLACE revisions increase within that ownership. */
    public record Command(int protocol, Action action, String owner, long revision, List<Buffer> buffers) {
        public Command {
            Objects.requireNonNull(action); Objects.requireNonNull(owner); buffers = List.copyOf(buffers);
            if (protocol != VERSION || revision < 0 || buffers.size() > MAX_BUFFERS)
                throw new IllegalArgumentException("Invalid preview command");
            if (action == Action.CLAIM) { if (!owner.isEmpty() || revision != 0) throw new IllegalArgumentException("Invalid ownership claim"); }
            else secret(owner);
            if (action != Action.REPLACE && !buffers.isEmpty()) throw new IllegalArgumentException("Only REPLACE accepts buffers");
            if (action == Action.REPLACE && revision == 0) throw new IllegalArgumentException("Preview revisions start at one");
            var paths = new HashSet<String>();
            long bytes = 0;
            for (Buffer buffer : buffers) {
                if (!paths.add(buffer.path())) throw new IllegalArgumentException("Duplicate preview path");
                bytes += buffer.text().getBytes(StandardCharsets.UTF_8).length;
            }
            if (bytes > 4L * MAX_TEXT) throw new IllegalArgumentException("Preview snapshot exceeds four MiB of source");
        }
        @Override public String toString() { return "Command[action=" + action + ", revision=" + revision + ", buffers=" + buffers.size() + "]"; }
    }
    public record Problem(String path, int start, int end, String severity, String code, String message) {
        public Problem {
            Objects.requireNonNull(path); Objects.requireNonNull(code); Objects.requireNonNull(message);
            if (path.length() > 4096 || start < 0 || end < start || !Set.of("ERROR", "WARNING").contains(severity)
                    || code.length() > 256 || message.length() > 4096) throw new IllegalArgumentException("Invalid source diagnostic");
        }
    }
    /** A reply acknowledges acceptance separately from completed compilation.
     * Editors display problems only when owner and completedRevision still match their
     * current submitted snapshot. STATUS also renews the single-owner lease. */
    public record Status(int protocol, String session, String owner, long acceptedRevision, long completedRevision,
                         String sourceRevision, Phase phase, List<Problem> problems, String message) {
        public Status {
            if (protocol != VERSION || acceptedRevision < 0 || completedRevision < 0 || completedRevision > acceptedRevision)
                throw new IllegalArgumentException("Invalid preview status revision");
            secret(session); Objects.requireNonNull(owner); if (!owner.isEmpty()) secret(owner);
            Objects.requireNonNull(sourceRevision); Objects.requireNonNull(phase); Objects.requireNonNull(message);
            if (!sourceRevision.isEmpty() && !sourceRevision.matches("[a-f0-9]{64}") || message.length() > 4096)
                throw new IllegalArgumentException("Invalid preview status");
            problems = List.copyOf(problems);
            if (problems.size() > 100) throw new IllegalArgumentException("Too many preview diagnostics");
        }
        @Override public String toString() { return "Status[revision=" + acceptedRevision + ", completed=" + completedRevision + ", phase=" + phase + "]"; }
    }
    public record Failure(String code, String message) {
        public Failure { Objects.requireNonNull(code); Objects.requireNonNull(message); }
    }
    public static boolean sourcePath(String path) {
        if (path == null || path.length() > 4096 || path.chars().anyMatch(c -> c < 32 || "\\:*?\"<>|".indexOf(c) >= 0)
                || path.contains("//") || Arrays.stream(path.split("/", -1)).anyMatch(s -> s.isEmpty() || s.equals(".") || s.equals("..")))
            return false;
        return path.startsWith("src/main/jx/") && path.endsWith(".jx")
                || path.startsWith("src/main/java/") && path.endsWith(".java")
                || path.startsWith("src/main/web/") && path.endsWith(".css");
    }
    private static void secret(String value) {
        if (value == null || !value.matches("[a-f0-9]{64}")) throw new IllegalArgumentException("Invalid development capability");
    }
    private PreviewProtocol() {}
}
