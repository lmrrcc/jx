import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipFile;

/** Exercises the packaged create goal outside this checkout, including automatic
 * locked npm setup and an executable JAR in an otherwise empty directory.
 * Uses the installed candidate Maven cache; cold artifact distribution is a separate proof. */
public final class VerifyStarter {
    public static void main(String[] arguments) throws Exception {
        if (arguments.length > 1) throw new IllegalArgumentException("Usage: java tools/VerifyStarter.java [candidate-maven-cache]");
        Path root = Path.of("").toRealPath();
        Path repository = Path.of(arguments.length == 0 ? ".cache/maven-repository" : arguments[0]).toRealPath();
        Path proof = Files.createTempDirectory("jx-created-project-").toRealPath();
        if (proof.startsWith(root)) throw new IOException("Starter proof must be outside the checkout");
        System.out.println("Starter proof: " + proof);
        var create = List.of(root.resolve("mvnw").toString(), "-B", "-ntp", "-Dmaven.repo.local=" + repository,
                "-l", proof.resolve("create.log").toString(), "dev.jx:jx-maven-plugin:0.1.0-SNAPSHOT:create",
                "-DgroupId=consumer.proof", "-DartifactId=sample-app", "-Dpackage=consumer.proof.app");
        run(create, proof, Map.of(), Duration.ofMinutes(3), true);
        Path project = proof.resolve("sample-app");
        if (!Files.isRegularFile(project.resolve("pom.xml")) || Files.exists(project.resolve("node_modules"))
                || Files.exists(project.resolve("web/target"))) throw new IOException("Creation must only materialize source files");
        String original = Files.readString(project.resolve("pom.xml"));
        var reject = new ArrayList<>(create);
        reject.set(reject.indexOf(proof.resolve("create.log").toString()), proof.resolve("reject.log").toString());
        if (run(reject, proof, Map.of(), Duration.ofMinutes(3), false) == 0
                || !original.equals(Files.readString(project.resolve("pom.xml")))
                || !Files.readString(proof.resolve("reject.log")).contains("non-empty project destination"))
            throw new IOException("Non-empty destination was not rejected safely");
        run(List.of(project.resolve("mvnw").toString(), "-B", "-ntp", "-Dmaven.repo.local=" + repository,
                "-l", proof.resolve("build.log").toString(), "package"), project, Map.of(), Duration.ofMinutes(5), true);
        String build = Files.readString(proof.resolve("build.log"));
        if (!build.contains("Installing locked browser tools with npm ci") || !build.contains("BUILD SUCCESS"))
            throw new IOException("Root build did not provision locked browser tools");
        if (build.contains(root.resolve("examples").toString())) throw new IOException("Generated consumer referenced example sources");
        Path jar = project.resolve("server/target/sample-app-server-1.0.0-SNAPSHOT.jar");
        try (var archive = new ZipFile(jar.toFile())) {
            if (archive.getEntry("BOOT-INF/classes/consumer/proof/app/contract/GreetingApiSpring.class") == null)
                throw new IOException("Packaged app lacks its generated adapter");
            if (archive.stream().anyMatch(entry -> entry.getName().matches("BOOT-INF/lib/(teavm|jx-react|jx-browser|jx-core).*")))
                throw new IOException("Server package includes browser runtime dependencies");
        }
        Path run = Files.createDirectory(proof.resolve("run"));
        Files.copy(jar, run.resolve("application.jar"));
        Path serverLog = proof.resolve("server.log");
        Process server = new ProcessBuilder(java(), "-jar", "application.jar", "--server.port=0")
                .directory(run.toFile()).redirectErrorStream(true).redirectOutput(serverLog.toFile()).start();
        var descendants = new ArrayList<ProcessHandle>();
        try {
            String origin = ready(server, serverLog);
            descendants.addAll(server.descendants().toList());
            run(List.of("node", root.resolve("node_modules/@playwright/test/cli.js").toString(), "test", "-c",
                    root.resolve("tests/starter/playwright.config.js").toString()), root,
                    Map.of("JX_STARTER_URL", origin), Duration.ofMinutes(2), true);
        } finally {
            descendants.addAll(server.descendants().toList());
            stop(server);
            for (var child : descendants) if (child.isAlive()) throw new IOException("Starter process leaked: " + child.pid());
        }
        Files.createDirectories(root.resolve("target"));
        Files.writeString(root.resolve("target/starter-proof.txt"), "Proof: " + proof
                + "\nCreation without POM: passed\nAtomic nonempty rejection: passed\nAutomatic locked npm setup: passed"
                + "\nGenerated contract/browser/Spring build and HTTP tests: passed\nPackaged Chrome consumer: passed"
                + "\nOwned processes stopped: passed\nMaven resolution: installed candidate cache; cold distribution is separate\n");
        System.out.println("PASS: independent generated starter, real HTTP/browser consumer, packaged JAR and cleanup");
    }

    private static String ready(Process process, Path log) throws Exception {
        long deadline = System.nanoTime() + Duration.ofSeconds(30).toNanos();
        try (var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(1)).build()) {
            while (System.nanoTime() < deadline) {
                if (!process.isAlive()) throw new IOException("Starter exited before readiness: " + Files.readString(log));
                if (Files.size(log) > 1_048_576) throw new IOException("Starter startup log exceeds limit");
                var port = java.util.regex.Pattern.compile("Tomcat started on port (\\d+)").matcher(Files.readString(log));
                if (port.find()) {
                    String origin = "http://127.0.0.1:" + port.group(1);
                    try {
                        if (client.send(HttpRequest.newBuilder(URI.create(origin)).timeout(Duration.ofSeconds(1)).GET().build(),
                                HttpResponse.BodyHandlers.discarding()).statusCode() == 200) return origin;
                    } catch (IOException starting) { /* bounded readiness retry */ }
                }
                Thread.sleep(50);
            }
        }
        throw new IOException("Starter readiness exceeded 30 seconds");
    }
    private static String java() { return Path.of(System.getProperty("java.home"), "bin", "java").toString(); }
    private static int run(List<String> command, Path cwd, Map<String, String> environment, Duration timeout, boolean required) throws Exception {
        var builder = new ProcessBuilder(command).directory(cwd.toFile()).inheritIO();
        builder.environment().putAll(environment);
        Process process = builder.start();
        try {
            if (!process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS)) throw new IOException("Starter proof step timed out: " + command.getFirst());
            if (required && process.exitValue() != 0) throw new IOException("Starter proof failed with exit " + process.exitValue() + ": " + command.getFirst());
            return process.exitValue();
        } finally { stop(process); }
    }
    private static void stop(Process process) throws InterruptedException, IOException {
        if (!process.isAlive()) return;
        var children = process.descendants().toList();
        process.destroy(); children.forEach(ProcessHandle::destroy);
        if (!process.waitFor(5, TimeUnit.SECONDS)) {
            process.destroyForcibly();
            if (!process.waitFor(5, TimeUnit.SECONDS)) throw new IOException("Owned starter process did not terminate");
        }
        children.stream().filter(ProcessHandle::isAlive).forEach(ProcessHandle::destroyForcibly);
    }
}
