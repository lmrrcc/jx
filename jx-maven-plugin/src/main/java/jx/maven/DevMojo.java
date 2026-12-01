package jx.maven;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;
import org.apache.maven.project.MavenProject;

/**
 * Watch sources/assets, build the application and publish state-preserving browser updates on loopback.
 * Requires a Maven wrapper in this project or an ancestor.
 */
@Mojo(name = "dev", threadSafe = false)
public final class DevMojo extends AbstractMojo {
    @Parameter(defaultValue = "${project}", readonly = true, required = true)
    private MavenProject project;

    @Parameter(defaultValue = "${project.build.directory}/jx/dev-site", property = "jx.browserDirectory", required = true)
    private File browserDirectory;

    @Parameter(defaultValue = "${project.basedir}/src/main/web", property = "jx.webDirectory", required = true)
    private File webDirectory;

    @Parameter(defaultValue = "4173", property = "jx.port")
    private int port;

    /** Optional loopback API backend. Only /api/ requests are forwarded. */
    @Parameter(property = "jx.apiOrigin")
    private String apiOrigin;
    /** Explicit local session cookie forwarding; anonymous proxy behavior remains the default. */
    @Parameter(property = "jx.apiSessionCookie")
    private String apiSessionCookie;

    @Parameter(defaultValue = "package", property = "jx.buildGoal")
    private String buildGoal;

    @Parameter(defaultValue = "180", property = "jx.buildTimeoutSeconds")
    private int buildTimeoutSeconds;

    /** Optional explicit Maven Wrapper executable; default searches this project and its ancestors. */
    @Parameter(property = "jx.mavenExecutable")
    private File mavenExecutable;

    /** Optional extra watched source/asset roots in addition to src, browser, public and pom.xml. */
    @Parameter
    private List<File> watchDirectories;

    private final AtomicReference<Process> running = new AtomicReference<>();

    @Override public void execute() throws MojoExecutionException {
        if (port < 1 || port > 65535) throw new MojoExecutionException("jx.port must be between 1 and 65535");
        if (!List.of("package", "verify").contains(buildGoal))
            throw new MojoExecutionException("jx.buildGoal must be package or verify, without recursive dev goals");
        if (buildTimeoutSeconds < 10 || buildTimeoutSeconds > 1800)
            throw new MojoExecutionException("jx.buildTimeoutSeconds must be between 10 and 1800");
        Path basedir = project.getBasedir().toPath().toAbsolutePath().normalize();
        List<Path> watched = new ArrayList<>(List.of(basedir.resolve("src"), basedir.resolve("browser"),
                basedir.resolve("public"), basedir.resolve("pom.xml")));
        if (watchDirectories != null) watchDirectories.forEach(file -> watched.add(file.toPath()));
        Path web = webDirectory.toPath().toAbsolutePath().normalize();
        watched.add(web);
        var status = new AtomicReference<>(new DevServer.Status(0, "building"));
        Thread owner = Thread.currentThread();
        Thread shutdown = new Thread(() -> {
            owner.interrupt();
            stopProcess();
        }, "jx-dev-shutdown");
        Runtime.getRuntime().addShutdownHook(shutdown);
        try (DevServer server = new DevServer(browserDirectory.toPath(), port, status, apiOrigin, apiSessionCookie)) {
            Path wrapper = mavenExecutable == null ? findWrapper(basedir) : mavenExecutable.toPath().toAbsolutePath();
            getLog().info("JX development server: http://127.0.0.1:" + server.port() + " (Ctrl+C stops the server and build)");
            DevelopmentSnapshot observed = DevelopmentSnapshot.read(watched);
            build(wrapper, status, server, observed, watched);
            DevelopmentSnapshot built = observed;
            DevelopmentSnapshot successful = status.get().state().equals("ready") ? observed : new DevelopmentSnapshot(java.util.Map.of());
            long lastChange = System.nanoTime();
            while (!Thread.currentThread().isInterrupted()) {
                Thread.sleep(50);
                DevelopmentSnapshot current;
                try { current = DevelopmentSnapshot.read(watched); }
                catch (java.nio.file.NoSuchFileException transientSave) { continue; }
                if (!current.equals(observed)) { observed = current; lastChange = System.nanoTime(); }
                if ((!observed.equals(built) || status.get().state().equals("building")) && System.nanoTime() - lastChange >= 50_000_000L) {
                    built = observed;
                    DevelopmentSnapshot.Change change = observed.changeFrom(successful, web);
                    if (change != DevelopmentSnapshot.Change.JAVA) {
                        try {
                            server.publishResources(web, change == DevelopmentSnapshot.Change.RELOAD);
                            status.updateAndGet(old -> new DevServer.Status(old.version(), "ready", old.resources() + 1,
                                    old.reload() + (change == DevelopmentSnapshot.Change.RELOAD ? 1 : 0)));
                            getLog().info("Published JX resources without compilation, revision " + observed.revision());
                        } catch (IOException failure) {
                            status.updateAndGet(old -> old.state("failed"));
                            getLog().error("Resource update failed; previous assets retained: " + failure.getMessage());
                        }
                    } else build(wrapper, status, server, observed, watched);
                    server.signal();
                    if (status.get().state().equals("ready")) successful = observed;
                }
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            getLog().info("JX development server stopped");
        } catch (IOException | IllegalArgumentException ex) {
            throw new MojoExecutionException("Cannot run JX development server", ex);
        } finally {
            stopProcess();
            try { Runtime.getRuntime().removeShutdownHook(shutdown); }
            catch (IllegalStateException ignored) { /* JVM shutdown already owns the hook. */ }
        }
    }

    private void build(Path wrapper, AtomicReference<DevServer.Status> status, DevServer server,
                       DevelopmentSnapshot requested, List<Path> watched) throws IOException, InterruptedException {
        status.updateAndGet(previous -> previous.state("building"));
        server.signal();
        List<String> command = new ArrayList<>();
        boolean windows = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).contains("win");
        if (windows) command.addAll(List.of("cmd.exe", "/d", "/c"));
        command.add(wrapper.toString());
        command.addAll(List.of("-B", "-ntp", "-f", project.getFile().getAbsolutePath()));
        String repository = System.getProperty("maven.repo.local");
        if (repository != null) command.add("-Dmaven.repo.local=" + Path.of(repository).toAbsolutePath());
        command.add("-Djx.hotReload=true");
        command.add("-Djx.browserDirectory=" + browserDirectory.toPath().toAbsolutePath());
        command.add("-Djx.browserMetadataDirectory=" + Path.of(project.getBuild().getDirectory(), "jx", "dev-browser").toAbsolutePath());
        command.add(buildGoal);
        getLog().info("Building JX browser assets with the project's " + buildGoal + " lifecycle");
        long started = System.nanoTime();
        getLog().info("JX build revision " + requested.revision());
        Process process = new ProcessBuilder(command).directory(project.getBasedir()).inheritIO().start();
        running.set(process);
        try {
            boolean exited = process.waitFor(buildTimeoutSeconds, TimeUnit.SECONDS);
            if (!exited) { stopProcess(); getLog().error("JX build timed out after " + buildTimeoutSeconds + " seconds"); }
            boolean success = exited && process.exitValue() == 0;
            if (success && superseded(requested, watched)) {
                getLog().info("Discarded superseded JX build revision " + requested.revision());
                return;
            }
            long compiled = System.nanoTime();
            if (success) try { server.publish(); }
            catch (IOException ex) { success = false; getLog().error("Cannot publish browser assets: " + ex.getMessage()); }
            DevServer.Status previous = status.get();
            status.set(new DevServer.Status(previous.version() + (success ? 1 : 0), success ? "ready" : "failed",
                    previous.resources() + (success ? 1 : 0), previous.reload() + (success && server.reloadRequired() ? 1 : 0)));
            server.signal();
            getLog().info("JX build timing revision=" + requested.revision() + " buildMs="
                    + java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(compiled - started) + " publishMs="
                    + java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - compiled));
            if (!success) getLog().error("JX build failed; fix the source and save to retry");
        } finally {
            if (process.isAlive()) stopProcess();
            running.compareAndSet(process, null);
        }
    }

    static boolean superseded(DevelopmentSnapshot requested, List<Path> watched) throws IOException {
        try { return !requested.equals(DevelopmentSnapshot.read(watched)); }
        catch (java.nio.file.NoSuchFileException atomicSave) { return true; }
    }
    private void stopProcess() {
        Process process = running.getAndSet(null);
        if (process == null) return;
        List<ProcessHandle> descendants = process.descendants().toList();
        descendants.reversed().forEach(ProcessHandle::destroy);
        process.destroy();
        try {
            if (!process.waitFor(2, TimeUnit.SECONDS)) {
                descendants.reversed().stream().filter(ProcessHandle::isAlive).forEach(ProcessHandle::destroyForcibly);
                process.destroyForcibly();
            }
        } catch (InterruptedException ex) {
            descendants.reversed().stream().filter(ProcessHandle::isAlive).forEach(ProcessHandle::destroyForcibly);
            process.destroyForcibly(); Thread.currentThread().interrupt();
        }
    }
    static Path findWrapper(Path start) throws IOException {
        String filename = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).contains("win") ? "mvnw.cmd" : "mvnw";
        for (Path path = start; path != null; path = path.getParent()) {
            Path candidate = path.resolve(filename);
            if (Files.isRegularFile(candidate)) return candidate;
        }
        throw new IOException("No Maven Wrapper found. Configure jx.mavenExecutable explicitly.");
    }

    /** Content hashes avoid missed same-size/same-timestamp edits. Work is bounded per watch iteration. */
    static String fingerprint(List<Path> roots) throws IOException {
        return DevelopmentSnapshot.read(roots).revision();
    }
}
