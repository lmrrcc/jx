import java.io.IOException;
import java.net.*;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipFile;

/** Three consumer operations (create, dev, verify) against a frozen candidate
 * mirror and initially empty Maven/npm caches, followed by an offline repeat and standalone Java.
 * The publisher seed may be warm. Toolchain and browser are declared prerequisites.
 * This is a candidate distribution rehearsal, not a claim of Maven Central publication. */
public final class VerifyFreshStarter {
    private static final String VERSION = "0.1.0-SNAPSHOT";
    private static final List<String> MODULES = List.of("jx-core", "jx-http", "jx-react", "jx-browser", "jx-router",
            "jx-compiler", "jx-development", "jx-maven-plugin", "jx-spring-boot-starter", "jx-bom");

    public static void main(String[] args) throws Exception {
        if (args.length == 1 && args[0].equals("--self-test")) { VerifyArtifactConsumer.verifyInventoryContracts(); return; }
        if (args.length > 1) throw new IllegalArgumentException("Usage: java tools/VerifyFreshStarter.java [publisher-maven-repository]");
        Path root = Path.of("").toRealPath();
        Path seed = Path.of(args.length == 0 ? ".cache/maven-repository" : args[0]).toRealPath();
        Path proof = Files.createTempDirectory("jx-fresh-starter-").toRealPath();
        if (proof.startsWith(root)) throw new IOException("Fresh consumer must be outside the checkout");
        Path receipt = proof.resolve("receipt.txt");
        Files.writeString(receipt, "Proof: " + proof + "\nStatus: preparing\n");
        System.out.println("Fresh starter proof: " + proof);
        var timings = new LinkedHashMap<String, Long>();
        try {
            VerifyArtifactConsumer.run(List.of(root.resolve("mvnw").toString(), "-B", "-ntp", "-N",
                    "-Dmaven.repo.local=" + seed, "-l", proof.resolve("publisher.log").toString(),
                    "org.apache.maven.plugins:maven-clean-plugin:help"), root, Map.of(), Duration.ofMinutes(3), true);
            Path repository = proof.resolve("repository");
            var inventory = VerifyArtifactConsumer.stageRepository(root, seed, repository, MODULES, Set.of("jx-bom"));
            Files.writeString(proof.resolve("repository-sha256.tsv"), VerifyArtifactConsumer.manifest(inventory));
            Files.writeString(proof.resolve("settings.xml"), VerifyArtifactConsumer.settings(repository));
            Files.writeString(proof.resolve("global-settings.xml"), "<settings/>\n");
            Files.writeString(proof.resolve("npm-user.rc"), ""); Files.writeString(proof.resolve("npm-global.rc"), "");
            Path bootstrap = Files.createDirectory(proof.resolve("bootstrap"));
            Files.createDirectories(bootstrap.resolve(".mvn/wrapper"));
            for (String file : List.of("mvnw", "mvnw.cmd", ".mvn/wrapper/maven-wrapper.properties"))
                Files.copy(root.resolve("examples/fullstack-starter").resolve(file), bootstrap.resolve(file));
            if (!bootstrap.resolve("mvnw").toFile().setExecutable(true)) throw new IOException("Cannot prepare bootstrap wrapper");
            if (Files.exists(proof.resolve("maven-local")) || Files.exists(proof.resolve("npm-cache")))
                throw new IOException("Consumer caches must initially be absent");
            long started = System.nanoTime();
            run(proof, bootstrap, "create.log", false, "dev.jx:jx-maven-plugin:" + VERSION + ":create",
                    "-DgroupId=consumer.proof", "-DartifactId=sample-app", "-Dpackage=consumer.proof.app",
                    "-Djx.directory=" + proof.resolve("sample-app"));
            timings.put("create-from-empty-maven-cache", millis(started));
            Path project = proof.resolve("sample-app");
            if (!Files.isRegularFile(project.resolve("pom.xml")) || Files.exists(project.resolve("node_modules"))
                    || Files.exists(project.resolve("web/target"))) throw new IOException("Create must produce only authored source");
            var authored = sources(project);
            VerifyArtifactConsumer.verifyResolution(proof.resolve("maven-local"), repository, inventory, Map.of());
            development(root, proof, project, true, timings);
            // Only this owned generated fixture is restored after the full edit/recovery journey.
            for (var entry : authored.entrySet()) Files.write(project.resolve(entry.getKey()), entry.getValue());
            development(root, proof, project, false, timings);
            var localBuilds = installedApplication(proof, project);
            started = System.nanoTime();
            run(proof, project, "file-verify.log", false, "clean", "verify");
            timings.put("candidate-clean-verify", millis(started));
            var resolved = VerifyArtifactConsumer.verifyResolution(proof.resolve("maven-local"), repository, inventory, localBuilds);
            Files.writeString(proof.resolve("resolved-sha256.tsv"), VerifyArtifactConsumer.manifest(resolved));
            Files.writeString(proof.resolve("application-sha256.tsv"), VerifyArtifactConsumer.manifest(localBuilds.values().stream()
                    .sorted(Comparator.comparing(value -> value.path().toString())).toList()));
            started = System.nanoTime();
            run(proof, project, "offline-verify.log", true, "clean", "verify");
            timings.put("offline-clean-verify", millis(started));
            VerifyArtifactConsumer.verifyResolution(proof.resolve("maven-local"), repository, inventory, localBuilds);
            VerifyArtifactConsumer.verifyRepository(repository, inventory);
            Path jar = project.resolve("server/target/sample-app-server-1.0.0-SNAPSHOT.jar");
            try (var archive = new ZipFile(jar.toFile())) {
                if (archive.getEntry("BOOT-INF/classes/consumer/proof/app/contract/GreetingApiSpring.class") == null)
                    throw new IOException("Generated server adapter is absent from the JAR");
                if (archive.stream().anyMatch(entry -> entry.getName().matches("BOOT-INF/lib/(teavm|jx-react|jx-browser|jx-core|jx-development).*")))
                    throw new IOException("Standalone server includes browser or development dependencies");
            }
            Path launch = Files.createDirectory(proof.resolve("standalone"));
            Files.copy(jar, launch.resolve("application.jar"));
            Path log = proof.resolve("standalone.log");
            var builder = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin/java").toString(),
                    "-jar", "application.jar", "--server.port=0").directory(launch.toFile())
                    .redirectErrorStream(true).redirectOutput(log.toFile());
            builder.environment().clear();
            builder.environment().put("PATH", Path.of(System.getProperty("java.home"), "bin").toString());
            started = System.nanoTime();
            Process server = builder.start();
            try {
                String origin = VerifyStarter.ready(server, log);
                timings.put("standalone-java-ready", millis(started));
                VerifyArtifactConsumer.run(List.of("node", root.resolve("node_modules/@playwright/test/cli.js").toString(),
                        "test", "-c", root.resolve("tests/starter/playwright.config.js").toString()), root,
                        Map.of("JX_STARTER_URL", origin), Duration.ofMinutes(2), true);
            } finally { stop(server); }
            for (String logName : List.of("create.log", "development-cold.log", "development-warm.log", "file-verify.log", "offline-verify.log", "standalone.log"))
                if (VerifyArtifactConsumer.readBounded(proof.resolve(logName)).contains(root + "/"))
                    throw new IOException("Consumer execution referenced the framework checkout: " + logName);
            String timingText = "stage\tmilliseconds\n";
            for (var entry : timings.entrySet()) timingText += entry.getKey() + "\t" + entry.getValue() + "\n";
            Files.writeString(proof.resolve("timings.tsv"), timingText);
            Files.writeString(receipt, "Proof: " + proof + "\nStatus: passed\n"
                    + "Consumer: POM-free create, root jx:dev, clean verify; additional offline repeat and standalone java -jar\n"
                    + "Maven: initially empty cache; strict file-only mirror; " + resolved.size() + " resolved JAR/POMs verified\n"
                    + "Application: " + localBuilds.size() + " locally built artifacts verified separately\n"
                    + "npm: initially empty cache; automatic locked npm ci from the public registry\n"
                    + "Browser: real API, validation/retry, hot edits, isolated backend restarts, saved/unsaved contract recovery, packaged JAR\n"
                    + "Lifecycle: cold/warm startup, owned descendants stopped, development port released\n"
                    + "Toolchain: Java " + System.getProperty("java.version") + "; " + System.getProperty("os.name") + " " + System.getProperty("os.arch") + "\n"
                    + "Limits: candidate file repository; toolchain provisioned; no public Maven publication claim\n");
            System.out.println("PASS: fresh generated consumer; " + receipt);
        } finally { reports(root, proof); }
    }

    private static void development(Path root, Path proof, Path project, boolean cold, Map<String, Long> timings) throws Exception {
        int port;
        try (var socket = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))) { port = socket.getLocalPort(); }
        String label = cold ? "cold" : "warm";
        Path log = proof.resolve("development-" + label + ".log");
        var command = maven(proof, project, false);
        command.addAll(List.of("-Djx.port=" + port, "-Djx.buildTimeoutSeconds=240", "jx:dev"));
        var builder = new ProcessBuilder(command).directory(project.toFile()).redirectErrorStream(true).redirectOutput(log.toFile());
        isolate(builder, npm(proof));
        long started = System.nanoTime();
        Process process = builder.start();
        var owned = new HashSet<ProcessHandle>();
        try {
            long deadline = started + Duration.ofMinutes(6).toNanos();
            while (true) {
                owned.addAll(process.descendants().toList());
                if (!process.isAlive()) throw new IOException("Fresh development startup failed: " + log);
                String output = VerifyArtifactConsumer.readBounded(log);
                if (output.contains("JX Spring development ready:")) break;
                if (System.nanoTime() > deadline) throw new IOException("Fresh development startup exceeded six minutes");
                Thread.sleep(100);
            }
            timings.put(label + "-development-ready", millis(started));
            if (cold) {
                if (!VerifyArtifactConsumer.readBounded(log).contains("Installing locked browser tools with npm ci")
                        || !Files.isDirectory(proof.resolve("npm-cache"))) throw new IOException("Cold startup did not provision its own locked tools");
                VerifyArtifactConsumer.run(List.of("node", root.resolve("node_modules/@playwright/test/cli.js").toString(),
                        "test", "-c", root.resolve("tests/spring-dev/playwright.config.js").toString()), root,
                        Map.of("JX_SPRING_DEV_URL", "http://127.0.0.1:" + port, "JX_SPRING_DEV_PROJECT", project.toString(),
                                "JX_SPRING_DEV_LOG", log.toString()), Duration.ofMinutes(7), true);
            } else if (VerifyArtifactConsumer.readBounded(log).contains("Installing locked browser tools with npm ci"))
                throw new IOException("Warm startup unexpectedly reinstalled unchanged npm tools");
        } finally {
            owned.addAll(process.descendants().toList());
            try {
                process.destroy();
                if (!process.waitFor(10, TimeUnit.SECONDS)) throw new IOException("Development coordinator did not stop");
                long deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
                while (owned.stream().anyMatch(ProcessHandle::isAlive) && System.nanoTime() < deadline) Thread.sleep(50);
                if (owned.stream().anyMatch(ProcessHandle::isAlive)) throw new IOException("Development leaked owned descendants");
            } finally { if (process.isAlive()) process.destroyForcibly(); owned.stream().filter(ProcessHandle::isAlive).forEach(ProcessHandle::destroyForcibly); }
        }
        try (var socket = new ServerSocket()) { socket.bind(new InetSocketAddress("127.0.0.1", port)); }
    }

    private static ArrayList<String> maven(Path proof, Path directory, boolean offline) {
        var command = new ArrayList<String>();
        if (System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win")) command.addAll(List.of("cmd.exe", "/d", "/c", directory.resolve("mvnw.cmd").toString()));
        else command.add(directory.resolve("mvnw").toString());
        command.addAll(List.of("-B", "-ntp", "-C", "-s", proof.resolve("settings.xml").toString(),
                "-gs", proof.resolve("global-settings.xml").toString(), "-Dmaven.repo.local=" + proof.resolve("maven-local")));
        if (offline) command.add("-o");
        return command;
    }
    private static void run(Path proof, Path project, String log, boolean offline, String... goals) throws Exception {
        var command = maven(proof, project, offline); command.addAll(List.of("-l", proof.resolve(log).toString())); command.addAll(List.of(goals));
        VerifyArtifactConsumer.run(command, project, npm(proof), Duration.ofMinutes(6), true);
    }
    private static Map<String, String> npm(Path proof) {
        return Map.of("npm_config_cache", proof.resolve("npm-cache").toString(), "npm_config_registry", "https://registry.npmjs.org",
                "npm_config_userconfig", proof.resolve("npm-user.rc").toString(), "npm_config_globalconfig", proof.resolve("npm-global.rc").toString());
    }
    private static void isolate(ProcessBuilder builder, Map<String, String> environment) {
        for (String key : new ArrayList<>(builder.environment().keySet()))
            if (key.startsWith("MAVEN_") || key.equals("M2_HOME") || key.equals("CLASSPATH") || key.equals("JAVA_TOOL_OPTIONS")
                    || key.equals("JDK_JAVA_OPTIONS") || key.equals("_JAVA_OPTIONS") || key.equals("NODE_OPTIONS") || key.equals("NODE_PATH")
                    || key.toLowerCase(Locale.ROOT).startsWith("npm_config_")) builder.environment().remove(key);
        builder.environment().putAll(environment);
    }
    private static Map<Path, byte[]> sources(Path project) throws IOException {
        var result = new LinkedHashMap<Path, byte[]>(); long bytes = 0;
        try (var files = Files.walk(project)) {
            for (var path : files.filter(Files::isRegularFile).toList()) {
                if (Files.isSymbolicLink(path) || result.size() >= 1000 || (bytes += Files.size(path)) > 16 * 1024 * 1024)
                    throw new IOException("Generated authored sources exceed proof limits");
                result.put(project.relativize(path), Files.readAllBytes(path));
            }
        }
        return result;
    }
    private static Map<Path, VerifyArtifactConsumer.Artifact> installedApplication(Path proof, Path project) throws Exception {
        var owned = new LinkedHashMap<Path, VerifyArtifactConsumer.Artifact>();
        for (String module : List.of("", "contract", "web", "server")) {
            String artifact = "sample-app" + (module.isEmpty() ? "" : "-" + module);
            String prefix = "consumer/proof/" + artifact + "/1.0.0-SNAPSHOT/" + artifact + "-1.0.0-SNAPSHOT";
            var files = new LinkedHashMap<Path, Path>();
            files.put(Path.of(prefix + ".pom"), project.resolve(module).resolve("pom.xml"));
            if (!module.isEmpty()) files.put(Path.of(prefix + ".jar"), project.resolve(module + "/target/" + artifact + "-1.0.0-SNAPSHOT.jar"));
            if (module.equals("web")) files.put(Path.of(prefix + "-web.jar"), project.resolve("web/target/" + artifact + "-1.0.0-SNAPSHOT-web.jar"));
            for (var file : files.entrySet()) {
                Path cached = proof.resolve("maven-local").resolve(file.getKey());
                if (!Files.isRegularFile(cached) || Files.size(cached) > 128L * 1024 * 1024)
                    throw new IOException("Missing or oversized installed application artifact: " + cached);
                VerifyArtifactConsumer.verifyLocalOrigin(cached);
                if (cached.toString().endsWith(".pom")) {
                    if (Files.mismatch(cached, file.getValue()) != -1)
                        throw new IOException("Installed application POM differs from its authored source: " + cached);
                } else if (cached.toString().endsWith("-web.jar")) {
                    Path server = proof.resolve("maven-local/consumer/proof/sample-app-server/1.0.0-SNAPSHOT/sample-app-server-1.0.0-SNAPSHOT.jar");
                    if (!Arrays.equals(Files.readAllBytes(cached), zipEntry(server, "BOOT-INF/lib/" + cached.getFileName(), 32 * 1024 * 1024)))
                        throw new IOException("Installed web assets differ from the production server's copy");
                } else if (!Arrays.equals(Files.readAllBytes(project.resolve(module).resolve("pom.xml")),
                        zipEntry(cached, "META-INF/maven/consumer.proof/" + artifact + "/pom.xml", 1024 * 1024)))
                    throw new IOException("Installed application JAR does not contain its authored project metadata: " + cached);
                // Frontend startup packages a hot-enabled JAR after the root installed
                // its production JAR. Current target bytes are not that install receipt.
                owned.put(file.getKey(), new VerifyArtifactConsumer.Artifact(file.getKey(), Files.size(cached), VerifyArtifactConsumer.digest(cached, "SHA-256")));
            }
        }
        return Map.copyOf(owned);
    }
    private static byte[] zipEntry(Path archive, String name, int limit) throws IOException {
        try (var zip = new ZipFile(archive.toFile())) {
            var entry = zip.getEntry(name);
            if (entry == null || entry.getSize() > limit) throw new IOException("Missing or oversized application archive entry: " + name);
            try (var input = zip.getInputStream(entry)) {
                byte[] bytes = input.readNBytes(limit + 1);
                if (bytes.length > limit) throw new IOException("Application archive entry exceeds limit: " + name);
                return bytes;
            }
        }
    }
    private static long millis(long started) { return (System.nanoTime() - started) / 1_000_000; }
    private static void stop(Process process) throws Exception {
        var children = process.descendants().toList(); process.destroy();
        try {
            if (!process.waitFor(8, TimeUnit.SECONDS)) throw new IOException("Standalone process did not stop");
            if (children.stream().anyMatch(ProcessHandle::isAlive)) throw new IOException("Standalone process leaked descendants");
        } finally { if (process.isAlive()) process.destroyForcibly(); children.stream().filter(ProcessHandle::isAlive).forEach(ProcessHandle::destroyForcibly); }
    }
    private static void reports(Path root, Path proof) throws IOException {
        Path output = root.resolve("target/fresh-starter-reports").resolve(proof.getFileName()); Files.createDirectories(output);
        for (String name : List.of("receipt.txt", "timings.tsv", "repository-sha256.tsv", "resolved-sha256.tsv", "application-sha256.tsv",
                "publisher.log", "create.log", "development-cold.log", "development-warm.log", "file-verify.log", "offline-verify.log", "standalone.log")) {
            Path source = proof.resolve(name);
            if (Files.isRegularFile(source)) {
                if (Files.size(source) > 16 * 1024 * 1024) throw new IOException("Fresh proof report exceeds limit");
                Files.copy(source, output.resolve(name), StandardCopyOption.REPLACE_EXISTING);
            }
        }
        Files.copy(proof.resolve("receipt.txt"), root.resolve("target/fresh-starter-proof.txt"), StandardCopyOption.REPLACE_EXISTING);
    }
}
