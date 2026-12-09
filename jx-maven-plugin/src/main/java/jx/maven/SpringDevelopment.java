package jx.maven;

import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.logging.Log;
import org.apache.maven.project.MavenProject;

/** One root reactor session. Spring owns the browser origin; only contract changes
 * replace both compiled halves. At most one build and one prepared frontend exist. */
final class SpringDevelopment {
    private final MavenProject project;
    private final MavenProject web;
    private final MavenProject server;
    private final MavenProject contract;
    private final Path root;
    private final Path wrapper;
    private final int port;
    private final int timeout;
    private final Log log;
    private final DevelopmentMaven invocation;
    private final DevelopmentProcesses processes = new DevelopmentProcesses();
    private FrontendProcess frontend;
    private Process backend;
    private Path currentJar;
    private Path session;
    private int generation;

    SpringDevelopment(MavenProject project, List<MavenProject> reactor,
                      int port, int timeout, File executable, DevelopmentMaven invocation, Log log) throws MojoExecutionException {
        this.project = project; this.port = port; this.timeout = timeout; this.log = log;
        this.invocation = invocation;
        try {
            root = project.getBasedir().toPath().toRealPath();
            if (port < 1 || port > 65535) throw new IOException("The Spring development port must be between 1 and 65535");
            if (timeout < 10 || timeout > 1800) throw new IOException("jx.buildTimeoutSeconds must be between 10 and 1800");
            web = module(project, reactor, root, "jx.webModule");
            server = module(project, reactor, root, "jx.serverModule");
            contract = module(project, reactor, root, "jx.contractModule");
            if (Set.of(web, server, contract).size() != 3) throw new IOException("Development modules must be distinct");
            if (!"jar".equals(web.getPackaging()) || !"jar".equals(server.getPackaging()) || !"jar".equals(contract.getPackaging()))
                throw new IOException("Development contract, web and server modules must package JARs");
            wrapper = executable == null ? DevMojo.findWrapper(root) : executable.toPath().toRealPath();
        } catch (IOException | IllegalArgumentException invalid) { throw new MojoExecutionException("Cannot configure Spring development", invalid); }
    }
    static MavenProject module(MavenProject root, List<MavenProject> reactor, Path directory, String property) throws IOException {
        directory = directory.toRealPath();
        String name = root.getProperties().getProperty(property);
        if (name == null || name.isBlank() || Path.of(name).isAbsolute()) throw new IOException("Set " + property + " to a reactor module path");
        Path selected = directory.resolve(name).normalize();
        if (!selected.startsWith(directory) || selected.equals(directory) || !selected.toRealPath().startsWith(directory))
            throw new IOException("Development module must be inside the reactor: " + name);
        for (MavenProject candidate : reactor)
            if (candidate.getBasedir().toPath().toRealPath().equals(selected.toRealPath())) return candidate;
        throw new IOException(property + " does not select a loaded reactor module: " + name);
    }

    void run() throws MojoExecutionException {
        Thread owner = Thread.currentThread();
        Thread shutdown = new Thread(() -> { owner.interrupt(); processes.close(); }, "jx-spring-development-shutdown");
        Runtime.getRuntime().addShutdownHook(shutdown);
        try {
            // Fail before an expensive bootstrap; the actual bind remains authoritative.
            try (var probe = new ServerSocket()) { probe.setReuseAddress(true); probe.bind(new InetSocketAddress("127.0.0.1", port)); }
            var configuration = configuration();
            var initialConfiguration = DevelopmentSnapshot.read(configuration);
            List<Path> contractSources = List.of(contract.getBasedir().toPath().resolve("src"));
            List<Path> serverSources = List.of(server.getBasedir().toPath().resolve("src"));
            List<Path> allSources = List.of(contractSources.getFirst(), serverSources.getFirst(), web.getBasedir().toPath().resolve("src"));
            var bootSources = DevelopmentSnapshot.read(allSources);
            Files.createDirectories(Path.of(project.getBuild().getDirectory(), "jx"));
            session = Files.createTempDirectory(Path.of(project.getBuild().getDirectory(), "jx"), "spring-session-");
            if (!build(project, "install")) throw new IOException("Initial reactor build failed; fix the project and restart jx:dev");
            frontend = new FrontendProcess(new ProcessBuilder(frontendCommand()).directory(root.toFile()), processes, log, timeout);
            currentJar = candidate();
            backend = launch(currentJar, () -> false);
            log.info("JX Spring development ready: http://127.0.0.1:" + port
                    + " backendPid=" + backend.pid() + " (Ctrl+C stops frontend, backend and builds)");
            var acceptedContract = DevelopmentSnapshot.read(contractSources);
            var acceptedServer = DevelopmentSnapshot.read(serverSources);
            // A source change during cold build is handled through the coordinated path below.
            boolean coordinationPending = !bootSources.equals(DevelopmentSnapshot.read(allSources));
            String attemptedFrontend = "";
            DevelopmentSnapshot attempted = coordinationPending ? new DevelopmentSnapshot(Map.of()) : DevelopmentSnapshot.read(allSources);
            DevelopmentSnapshot observed = DevelopmentSnapshot.read(allSources);
            long changed = System.nanoTime();
            while (!Thread.currentThread().isInterrupted()) {
                Thread.sleep(50);
                frontend.check();
                if (!backend.isAlive()) throw new IOException("Spring process exited with code " + backend.exitValue());
                if (!initialConfiguration.equals(DevelopmentSnapshot.read(configuration)))
                    throw new IOException("Project configuration changed; restart jx:dev to resolve the Maven model and tools");
                DevelopmentSnapshot now;
                try { now = DevelopmentSnapshot.read(allSources); }
                catch (NoSuchFileException saving) { continue; }
                if (!now.equals(observed)) { observed = now; changed = System.nanoTime(); }
                String currentFrontend = coordinationPending ? frontend.request(DevSessionProtocol.Action.SNAPSHOT).revision() : "";
                if (observed.equals(attempted) && currentFrontend.equals(attemptedFrontend)
                        || System.nanoTime() - changed < 100_000_000L) continue;
                var nextContract = DevelopmentSnapshot.read(contractSources);
                var nextServer = DevelopmentSnapshot.read(serverSources);
                boolean coordinated = coordinationPending || !nextContract.equals(acceptedContract);
                attempted = observed;
                attemptedFrontend = currentFrontend;
                if (!coordinated && nextServer.equals(acceptedServer)) continue;
                long started = System.nanoTime();
                try {
                    if (coordinated) {
                        coordinationPending = true;
                        frontend.request(DevSessionProtocol.Action.PAUSE);
                        attemptedFrontend = frontend.request(DevSessionProtocol.Action.SNAPSHOT).revision();
                    }
                    if (!build(coordinated ? project : server, coordinated ? "install" : "package")) {
                        log.error("Development build failed; previous browser and backend remain available. Save a fix to retry.");
                        continue;
                    }
                    if (!observed.equals(DevelopmentSnapshot.read(allSources))) {
                        log.info("Discarded superseded development build"); continue;
                    }
                    if (coordinated) frontend.request(DevSessionProtocol.Action.PREPARE);
                    if (!observed.equals(DevelopmentSnapshot.read(allSources))) {
                        log.info("Discarded superseded prepared contract generation"); continue;
                    }
                    Path nextJar = candidate();
                    Path previousJar = currentJar;
                    processes.stop(backend);
                    try {
                        var building = observed;
                        Superseded superseded = () -> !building.equals(DevelopmentSnapshot.read(allSources));
                        backend = launch(nextJar, superseded);
                        if (superseded.check())
                            throw new IOException("Source revision changed during backend startup; retry latest sources");
                        if (coordinated) frontend.request(DevSessionProtocol.Action.COMMIT);
                        currentJar = nextJar;
                    } catch (Exception failedStartup) {
                        processes.stop(backend);
                        Files.deleteIfExists(nextJar);
                        backend = launch(previousJar, () -> false);
                        log.info("Restored previous Spring JAR backendPid=" + backend.pid());
                        throw failedStartup;
                    }
                    // Publication is committed. Cleanup failure must not roll the server
                    // back underneath an already published frontend; stop the session.
                    try { Files.deleteIfExists(previousJar); }
                    catch (IOException cleanup) { throw new IllegalStateException("Cannot remove previous development JAR", cleanup); }
                    acceptedContract = nextContract; acceptedServer = nextServer; coordinationPending = false;
                    log.info("JX " + (coordinated ? "contract generation committed" : "backend restarted")
                            + " backendPid=" + backend.pid() + " elapsedMs=" + (System.nanoTime() - started) / 1_000_000);
                } catch (IOException failedUpdate) {
                    log.error("Development update failed; previous generation retained: " + failedUpdate.getMessage());
                    frontend.check();
                    if (!backend.isAlive()) throw failedUpdate;
                }
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt(); log.info("JX Spring development stopped");
        } catch (Exception failure) {
            throw new MojoExecutionException("Spring development failed: " + failure.getMessage(), failure);
        } finally {
            if (frontend != null) frontend.close();
            processes.close();
            if (session != null) try { DevWorker.clear(session); } catch (IOException cleanup) { log.warn("Could not remove session files: " + cleanup.getMessage()); }
            try { Runtime.getRuntime().removeShutdownHook(shutdown); } catch (IllegalStateException shuttingDown) { }
        }
    }
    private List<Path> configuration() {
        var paths = new ArrayList<Path>(List.of(root.resolve("package.json"), root.resolve("package-lock.json"),
                root.resolve(".mvn"), wrapper, project.getFile().toPath(), web.getFile().toPath(),
                server.getFile().toPath(), contract.getFile().toPath()));
        paths.addAll(invocation.configuration());
        for (MavenProject parent = project.getParent(); parent != null; parent = parent.getParent())
            if (parent.getFile() != null) paths.add(parent.getFile().toPath());
        return List.copyOf(paths);
    }
    private List<String> maven(MavenProject selected) {
        var command = new ArrayList<String>();
        if (System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win")) command.addAll(List.of("cmd.exe", "/d", "/c"));
        command.add(wrapper.toString());
        command.addAll(List.of("-B", "-ntp", "-Dstyle.color=never", "-f", selected.getFile().getAbsolutePath()));
        command.addAll(invocation.arguments());
        return command;
    }
    private List<String> frontendCommand() {
        var command = maven(web);
        command.addAll(List.of("-Djx.port=0", "-Djx.devMode=fast", "-Djx.controlled=true",
                "-Djx.buildTimeoutSeconds=" + timeout, "dev.jx:jx-maven-plugin:" + version() + ":dev"));
        return command;
    }
    private String version() {
        return project.getPluginManagement().getPlugins().stream()
                .filter(p -> p.getGroupId().equals("dev.jx") && p.getArtifactId().equals("jx-maven-plugin"))
                .map(org.apache.maven.model.Plugin::getVersion).findFirst().orElseThrow(() -> new IllegalArgumentException("Declare the JX plugin version in pluginManagement"));
    }
    private boolean build(MavenProject selected, String goal) throws IOException, InterruptedException {
        var command = maven(selected);
        command.add(goal);
        log.info("Building " + (selected == project ? "coordinated contract/web/server" : "backend only") + " with " + goal);
        Process process = processes.start(new ProcessBuilder(command).directory(root.toFile()).inheritIO());
        try {
            if (!process.waitFor(timeout, TimeUnit.SECONDS)) throw new IOException("Development build exceeded " + timeout + " seconds");
            return process.exitValue() == 0;
        } finally {
            if (process.isAlive()) processes.stop(process); else processes.completed(process);
        }
    }
    private Path candidate() throws IOException {
        Path source = Path.of(server.getBuild().getDirectory(), server.getBuild().getFinalName() + ".jar");
        if (!Files.isRegularFile(source) || Files.size(source) > 256L * 1024 * 1024)
            throw new IOException("Missing or oversized executable Spring JAR: " + source);
        Path copy = session.resolve("server-" + (++generation) + ".jar");
        Files.copy(source, copy);
        return copy;
    }
    /** Tells a pending startup that newer sources were saved, so it gives way to them. */
    private interface Superseded { boolean check() throws IOException; }
    /**
     * Starts the backend and returns once it serves. Startup has no deadline: an application
     * may take as long as it needs, and a loaded machine must not turn a slow start into a
     * rollback. The wait ends when the backend answers as this process, the process exits,
     * the endpoint is missing, or {@code superseded} reports a newer save. Ctrl+C interrupts it.
     */
    private Process launch(Path jar, Superseded superseded) throws Exception {
        String executable = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win") ? "java.exe" : "java";
        Process process = processes.start(new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", executable).toString(),
                "-jar", jar.toString(), "--server.address=127.0.0.1", "--server.port=" + port,
                "--jx.development.frontend-origin=http://127.0.0.1:" + frontend.port())
                .directory(server.getBasedir()).inheritIO());
        try (var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(1)).build()) {
            var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/__jx_dev/backend"))
                    .timeout(Duration.ofSeconds(1)).GET().build();
            for (long attempt = 0; ; attempt++) {
                if (!process.isAlive()) throw new IOException("Spring startup exited with code " + process.exitValue());
                try {
                    var response = client.send(request, HttpResponse.BodyHandlers.ofString());
                    if (response.statusCode() == 200 && response.body().equals("{\"protocol\":1,\"pid\":" + process.pid() + "}")) return process;
                    if (response.statusCode() == 404) throw new MissingEndpoint();
                } catch (MissingEndpoint missing) { throw missing;
                } catch (IOException starting) { /* retry only readiness reads */ }
                // Reading the source tree is far dearer than one readiness request.
                if (attempt % 25 == 24 && superseded.check())
                    throw new IOException("Source revision changed during backend startup; retry latest sources");
                Thread.sleep(20);
            }
        } catch (Exception startup) { processes.stop(process); throw startup; }
    }
    private static final class MissingEndpoint extends IOException {
        MissingEndpoint() { super("Spring started without the JX development endpoint; include jx-spring-boot-starter and allow the loopback development endpoint"); }
    }
}
