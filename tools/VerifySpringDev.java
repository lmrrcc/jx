import java.io.IOException;
import java.net.*;
import java.net.http.*;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** A generated application outside the checkout must start with one root jx:dev
 * command, serve browser/API traffic on Spring, and dispose every owned process. */
public final class VerifySpringDev {
    public static void main(String[] args) throws Exception {
        if (args.length > 1) throw new IllegalArgumentException("Usage: java tools/VerifySpringDev.java [candidate-maven-cache]");
        Path root = Path.of("").toRealPath();
        Path repository = Path.of(args.length == 0 ? ".cache/maven-repository" : args[0]).toRealPath();
        Path proof = Files.createTempDirectory("jx-spring-development-").toRealPath();
        if (proof.startsWith(root)) throw new IOException("Consumer must be outside the framework checkout");
        System.out.println("Spring development proof: " + proof);
        run(List.of(root.resolve("mvnw").toString(), "-B", "-ntp", "-Dmaven.repo.local=" + repository,
                "-l", proof.resolve("create.log").toString(), "dev.jx:jx-maven-plugin:0.1.0-SNAPSHOT:create",
                "-DgroupId=consumer.proof", "-DartifactId=sample-app", "-Dpackage=consumer.proof.app"),
                proof, Map.of(), (int) Verify.STALL_LIMIT.toSeconds());
        Path project = proof.resolve("sample-app");
        int port;
        try (var socket = new java.net.ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))) { port = socket.getLocalPort(); }
        var command = List.of(project.resolve("mvnw").toString(), "-B", "-ntp", "-Dmaven.repo.local=" + repository,
                "-Djx.port=" + port, "-Djx.buildTimeoutSeconds=900", "jx:dev");
        try (var occupied = new java.net.ServerSocket(port, 1, InetAddress.getByName("127.0.0.1"))) {
            Path failureLog = proof.resolve("occupied-port.log");
            Process rejected = new ProcessBuilder(command).directory(project.toFile())
                    .redirectErrorStream(true).redirectOutput(failureLog.toFile()).start();
            try {
                if (!rejected.waitFor(20, TimeUnit.SECONDS) || rejected.exitValue() == 0
                        || !Files.readString(failureLog).contains("Address already in use"))
                    throw new IOException("Occupied development port was not rejected before bootstrap");
                if (Files.exists(project.resolve("node_modules"))) throw new IOException("Port rejection started the build");
            } finally { stop(rejected); }
        }
        Path log = proof.resolve("development.log");
        Process development = new ProcessBuilder(command).directory(project.toFile())
                .redirectErrorStream(true).redirectOutput(log.toFile()).start();
        var owned = new HashSet<ProcessHandle>();
        try {
            ready(development, log, owned);
            run(List.of("node", root.resolve("node_modules/@playwright/test/cli.js").toString(), "test", "-c",
                    root.resolve("tests/spring-dev/playwright.config.js").toString()), root,
                    Map.of("JX_SPRING_DEV_URL", "http://127.0.0.1:" + port, "JX_SPRING_DEV_PROJECT", project.toString(),
                            "JX_SPRING_DEV_LOG", log.toString()), (int) Verify.STALL_LIMIT.toSeconds());
            owned.addAll(development.descendants().toList());
        } finally {
            owned.addAll(development.descendants().toList());
            development.destroy();
            try {
                if (!development.waitFor(10, TimeUnit.SECONDS)) throw new IOException("Coordinator did not stop within ten seconds");
                long cleanupDeadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
                while (owned.stream().anyMatch(ProcessHandle::isAlive) && System.nanoTime() < cleanupDeadline) Thread.sleep(50);
                if (owned.stream().anyMatch(ProcessHandle::isAlive)) throw new IOException("Coordinator left owned children running");
            } finally {
                if (development.isAlive()) development.destroyForcibly();
                owned.stream().filter(ProcessHandle::isAlive).forEach(ProcessHandle::destroyForcibly);
            }
        }
        long deadline = System.nanoTime() + Duration.ofSeconds(10).toNanos();
        while (owned.stream().anyMatch(ProcessHandle::isAlive) && System.nanoTime() < deadline) Thread.sleep(50);
        var leaked = owned.stream().filter(ProcessHandle::isAlive).map(ProcessHandle::pid).toList();
        if (!leaked.isEmpty()) throw new IOException("Development processes leaked: " + leaked);
        try (var socket = new java.net.ServerSocket()) { socket.bind(new InetSocketAddress("127.0.0.1", port)); }
        // Unexpected backend death must fail the coordinator and dispose its frontend.
        Path crashLog = proof.resolve("child-failure.log");
        Process crash = new ProcessBuilder(command).directory(project.toFile())
                .redirectErrorStream(true).redirectOutput(crashLog.toFile()).start();
        var crashOwned = new HashSet<ProcessHandle>();
        try {
            ready(crash, crashLog, crashOwned);
            try (var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build()) {
                var response = client.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/__jx_dev/backend"))
                        .timeout(Duration.ofSeconds(3)).GET().build(), HttpResponse.BodyHandlers.ofString());
                var match = java.util.regex.Pattern.compile("\\{\"protocol\":1,\"pid\":(\\d+)\\}").matcher(response.body());
                if (response.statusCode() != 200 || !match.matches()) throw new IOException("Missing backend process identity");
                long backendPid = Long.parseLong(match.group(1));
                var victim = crash.descendants().filter(p -> p.pid() == backendPid).findFirst().orElseThrow();
                crashOwned.addAll(crash.descendants().toList()); victim.destroyForcibly();
            }
            if (!crash.waitFor(15, TimeUnit.SECONDS) || crash.exitValue() == 0)
                throw new IOException("Backend death did not fail the development coordinator");
            long closeDeadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
            while (crashOwned.stream().anyMatch(ProcessHandle::isAlive) && System.nanoTime() < closeDeadline) Thread.sleep(50);
            if (crashOwned.stream().anyMatch(ProcessHandle::isAlive)) throw new IOException("Backend death leaked frontend processes");
        } finally { stop(crash); crashOwned.stream().filter(ProcessHandle::isAlive).forEach(ProcessHandle::destroyForcibly); }
        Files.createDirectories(root.resolve("target"));
        Files.writeString(root.resolve("target/spring-dev-proof.txt"), "Proof: " + proof
                + "\nCold generated root jx:dev: passed\nReal Spring origin, Java/CSS/text updates: passed"
                + "\nIndependent backend restart and failed-build recovery: passed\nCoordinated schema change: passed"
                + "\nStartup rollback, occupied port, child death and process cleanup: passed\nResolution: installed candidate Maven cache\n");
        System.out.println("PASS: generated one-command Spring development and owned process cleanup");
    }
    private static void ready(Process process, Path log, Set<ProcessHandle> owned) throws Exception {
        long deadline = System.nanoTime() + Verify.STALL_LIMIT.toNanos();
        while (System.nanoTime() < deadline) {
            owned.addAll(process.descendants().toList());
            if (!process.isAlive()) throw new IOException("Development startup failed; see " + log);
            if (Files.size(log) > 8_388_608) throw new IOException("Development startup log exceeds limit");
            if (Files.readString(log).contains("JX Spring development ready:")) return;
            Thread.sleep(100);
        }
        throw new IOException("Development startup exceeded five minutes; see " + log);
    }
    private static void run(List<String> command, Path cwd, Map<String, String> env, int timeout) throws Exception {
        var builder = new ProcessBuilder(command).directory(cwd.toFile()).inheritIO(); builder.environment().putAll(env);
        Process process = builder.start();
        try {
            if (!process.waitFor(timeout, TimeUnit.SECONDS)) throw new IOException("Development proof step timed out");
            if (process.exitValue() != 0) throw new IOException("Development proof failed: " + command.getFirst());
        } finally { stop(process); }
    }
    private static void stop(Process process) throws Exception {
        var children = process.descendants().toList();
        if (process.isAlive()) {
            process.destroy();
            if (!process.waitFor(8, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                if (!process.waitFor(3, TimeUnit.SECONDS)) throw new IOException("Owned process did not terminate");
            }
        }
        children.stream().filter(ProcessHandle::isAlive).forEach(ProcessHandle::destroyForcibly);
    }
}
