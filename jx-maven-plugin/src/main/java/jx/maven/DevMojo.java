package jx.maven;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import jx.development.PreviewSession;
import jx.development.PreviewProtocol;
import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;
import org.apache.maven.project.MavenProject;

/**
 * Watch sources/assets, build the application and publish state-preserving browser updates on loopback.
 * Requires a Maven wrapper in this project or an ancestor.
 */
@Mojo(name = "dev", threadSafe = false, requiresDependencyResolution = org.apache.maven.plugins.annotations.ResolutionScope.RUNTIME)
public final class DevMojo extends AbstractMojo {
    @Parameter(defaultValue = "${project}", readonly = true, required = true)
    private MavenProject project;
    @Parameter(defaultValue = "${reactorProjects}", readonly = true, required = true)
    private List<MavenProject> reactorProjects;
    @Parameter(defaultValue = "${session}", readonly = true, required = true)
    private org.apache.maven.execution.MavenSession mavenSession;
    private DevelopmentMaven invocation;
    /** Internal owned-process pipe; no network control endpoint is exposed. */
    @Parameter(defaultValue = "false", property = "jx.controlled")
    private boolean controlled;

    @Parameter(defaultValue = "${project.build.directory}/jx/dev-site", property = "jx.browserDirectory", required = true)
    private File browserDirectory;

    @Parameter(defaultValue = "${project.basedir}/src/main/web", property = "jx.webDirectory", required = true)
    private File webDirectory;

    @Parameter(defaultValue = "auto", property = "jx.devMode")
    private String devMode;
    @Parameter(defaultValue = "${plugin.artifacts}", readonly = true, required = true)
    private List<org.apache.maven.artifact.Artifact> pluginArtifacts;
    private volatile FastDevelopment fast;
    private PreviewSession preview;
    private Path module;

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
        try { invocation = DevelopmentMaven.capture(mavenSession.getRequest()); }
        catch (IllegalArgumentException invalid) { throw new MojoExecutionException("Cannot inherit Maven development configuration", invalid); }
        if (!List.of("auto", "fast", "maven").contains(devMode)) throw new MojoExecutionException("jx.devMode must be auto, fast or maven");
        if ("pom".equals(project.getPackaging()) && project.getProperties().getProperty("jx.webModule") != null) {
            if (controlled) throw new MojoExecutionException("A coordinator cannot be its own frontend");
            new SpringDevelopment(project, reactorProjects, port, buildTimeoutSeconds, mavenExecutable, invocation, getLog()).run();
            return;
        }
        String unsupported = "verify".equals(buildGoal) ? "verify requires the Maven lifecycle" : FastDevelopment.unsupported(project);
        for (String property : List.of("jx.sourceDirectory", "jx.outputDirectory", "jx.compiledJavaScript", "jx.nodeExecutable"))
            if (System.getProperty(property) != null) unsupported = "custom " + property;
        if ("fast".equals(devMode) && unsupported != null) throw new MojoExecutionException("Fast development unsupported: " + unsupported);
        if ("auto".equals(devMode) && unsupported != null) getLog().info("JX auto fallback to Maven: " + unsupported);
        if (port < 0 || port > 65535) throw new MojoExecutionException("jx.port must be between 0 and 65535");
        if (controlled && (!"fast".equals(devMode) || unsupported != null))
            throw new MojoExecutionException("Coordinated development requires the supported fast frontend");
        if (!List.of("package", "verify").contains(buildGoal))
            throw new MojoExecutionException("jx.buildGoal must be package or verify, without recursive dev goals");
        if (buildTimeoutSeconds < 10 || buildTimeoutSeconds > 1800)
            throw new MojoExecutionException("jx.buildTimeoutSeconds must be between 10 and 1800");
        Path basedir = project.getBasedir().toPath().toAbsolutePath().normalize();
        try { basedir = basedir.toRealPath(); }
        catch (IOException failure) { throw new MojoExecutionException("Cannot resolve development module", failure); }
        module = basedir;
        List<Path> watched = new ArrayList<>(List.of(basedir.resolve("src"), basedir.resolve("browser"),
                basedir.resolve("public"), basedir.resolve("pom.xml")));
        if (watchDirectories != null) watchDirectories.forEach(file -> watched.add(file.toPath()));
        Path configuredBase = project.getBasedir().toPath().toAbsolutePath().normalize();
        Path configuredWeb = webDirectory.toPath().toAbsolutePath().normalize();
        Path web = configuredWeb.startsWith(configuredBase) ? basedir.resolve(configuredBase.relativize(configuredWeb)) : configuredWeb;
        watched.add(web);
        for (MavenProject parent = project.getParent(); parent != null; parent = parent.getParent())
            if (parent.getFile() != null) watched.add(parent.getFile().toPath());
        try {
            Path npm = BrowserMojo.npmRoot(basedir);
            watched.add(npm.resolve("package-lock.json")); watched.add(npm.resolve("package.json"));
        } catch (IOException failure) { throw new MojoExecutionException("Cannot resolve browser tools", failure); }
        var status = new AtomicReference<>(new DevServer.Status(0, "building"));
        Thread owner = Thread.currentThread();
        Thread shutdown = new Thread(() -> {
            owner.interrupt();
            stopProcess();
            if (fast != null) fast.close();
        }, "jx-dev-shutdown");
        Runtime.getRuntime().addShutdownHook(shutdown);
        boolean workerAttempted = false;
        DevControl control = controlled ? new DevControl(System.in, System.out, owner) : null;
        try (control;
             PreviewSession editor = !"maven".equals(devMode) && unsupported == null ? new PreviewSession(basedir) : null;
             DevServer server = new DevServer(browserDirectory.toPath(), port, status, apiOrigin, apiSessionCookie)) {
            preview = editor;
            DevelopmentSnapshot resolutionInputs = DevelopmentSnapshot.read(invocation.configuration());
            Path wrapper = mavenExecutable == null ? findWrapper(basedir) : mavenExecutable.toPath().toAbsolutePath();
            getLog().info("JX development server: http://127.0.0.1:" + server.port() + " (Ctrl+C stops the server and build)");
            DevelopmentSnapshot observed = DevelopmentSnapshot.read(watched);
            var textUpdates = new DevelopmentTextUpdates(basedir.resolve("src/main/jx"));
            var initialText = textUpdates.read(observed);
            build(wrapper, status, server, observed, watched);
            if (status.get().state().equals("ready")) textUpdates.accept(initialText);
            if (!"maven".equals(devMode) && unsupported == null && status.get().state().equals("ready")) {
                workerAttempted = true;
                startFast(observed, watched, web);
            }
            if (editor != null) {
                if (fast == null) { editor.close(); preview = null; }
                else editor.completed(editor.snapshot(), observed.revision(), true, List.of(), "");
            }
            DevelopmentSnapshot built = observed;
            DevelopmentSnapshot successful = status.get().state().equals("ready") ? observed : new DevelopmentSnapshot(java.util.Map.of());
            long lastChange = System.nanoTime();
            long pollMillis = 2;
            boolean paused = false;
            DevelopmentSnapshot prepared = null;
            DevelopmentInputs preparedInputs = null;
            PreviewSession.Snapshot observedPreview = previewSnapshot(), builtPreview = observedPreview;
            if (control != null) {
                if (fast == null || !status.get().state().equals("ready")) throw new IOException("Frontend startup failed");
                control.reply(reply(0, DevSessionProtocol.Phase.READY, observed, "", server, status));
            }
            while (!Thread.currentThread().isInterrupted()) {
                if (!resolutionInputs.equals(DevelopmentSnapshot.read(invocation.configuration())))
                    throw new IOException("Maven settings or toolchains changed; restart jx:dev to resolve the project again");
                var command = control == null ? null : control.poll();
                if (command != null) {
                    try {
                        DevSessionProtocol.Phase phase;
                        DevelopmentSnapshot reported = successful;
                        switch (command.action()) {
                            case SNAPSHOT -> { reported = observe(watched, previewSnapshot()); phase = DevSessionProtocol.Phase.SNAPSHOT; }
                            case PAUSE -> {
                                paused = true; prepared = null;
                                preparedInputs = null;
                                if (preview != null) preview.phase(PreviewProtocol.Phase.PAUSED);
                                if (fast != null) { fast.close(); fast = null; }
                                phase = DevSessionProtocol.Phase.PAUSED;
                            }
                            case PREPARE -> {
                                if (!paused) throw new IOException("Pause the frontend before preparing a contract generation");
                                if (fast != null) { fast.close(); fast = null; }
                                prepared = null;
                                var inputs = DevelopmentInputs.read(module, watched, preview);
                                var requested = inputs.snapshot();
                                fast = new FastDevelopment(project, pluginArtifacts, browserDirectory.toPath().toAbsolutePath(), web);
                                var result = fast.build(inputs, buildTimeoutSeconds);
                                if (!result.success()) {
                                    if (preview != null && !changed(inputs, watched))
                                        preview.completed(inputs.preview(), requested.revision(), false, result.problems(), detail(result));
                                    throw new IOException(String.join("\n", result.diagnostics()));
                                }
                                if (changed(inputs, watched)) throw new IOException("Prepared frontend was superseded; retry latest sources");
                                prepared = requested;
                                preparedInputs = inputs;
                                reported = requested;
                                phase = DevSessionProtocol.Phase.PREPARED;
                            }
                            case COMMIT -> {
                                if (!paused || prepared == null || preparedInputs == null || fast == null) throw new IOException("No prepared frontend generation");
                                if (changed(preparedInputs, watched)) throw new IOException("Prepared frontend was superseded; retry latest sources");
                                try (var assets = preparedInputs.web(web, metadata())) { fast.publishFiles(assets.path()); server.publish(); }
                                status.updateAndGet(old -> new DevServer.Status(old.version() + 1, "ready", old.resources() + 1,
                                        old.reload() + (server.reloadRequired() ? 1 : 0)));
                                observed = prepared; built = prepared; successful = prepared;
                                reported = prepared;
                                textUpdates.accept(textUpdates.read(prepared, preparedInputs.jx()));
                                observedPreview = preparedInputs.preview(); builtPreview = observedPreview;
                                if (preview != null) preview.completed(observedPreview, prepared.revision(), true, List.of(), "");
                                prepared = null; preparedInputs = null; paused = false;
                                server.signal();
                                phase = DevSessionProtocol.Phase.COMMITTED;
                            }
                            case RESUME -> {
                                if (!paused) throw new IOException("Frontend is not paused");
                                if (fast != null) { fast.close(); fast = null; }
                                startFast(observe(watched, previewSnapshot()), watched, web);
                                built = new DevelopmentSnapshot(java.util.Map.of()); prepared = null; paused = false;
                                phase = DevSessionProtocol.Phase.RESUMED;
                            }
                            default -> throw new IOException("Unsupported development command");
                        }
                        control.reply(reply(command.id(), phase, reported, "", server, status));
                    } catch (Exception failure) {
                        if (failure instanceof InterruptedException) { Thread.currentThread().interrupt(); throw (InterruptedException) failure; }
                        String message = failure.getMessage() == null ? failure.getClass().getSimpleName() : failure.getMessage();
                        getLog().error("Coordinated frontend update failed: " + message);
                        control.reply(reply(command.id(), DevSessionProtocol.Phase.ERROR, successful,
                                message.substring(0, Math.min(4096, message.length())), server, status));
                    }
                }
                if (paused) { Thread.sleep(10); continue; }
                Thread.sleep(pollMillis);
                long scanStarted = System.nanoTime();
                DevelopmentSnapshot current;
                var currentPreview = previewSnapshot();
                try { current = observe(watched, currentPreview); }
                catch (java.nio.file.NoSuchFileException transientSave) { continue; }
                // Small modules get low latency; expensive scans back off to avoid a busy watcher.
                long scanNanos = System.nanoTime() - scanStarted;
                pollMillis = Math.max(2, Math.min(1000, scanNanos * 9 / 1_000_000));
                if (!current.equals(observed) || !currentPreview.equals(observedPreview)) {
                    observed = current; observedPreview = currentPreview; lastChange = System.nanoTime();
                }
                if ((!observed.equals(built) || !observedPreview.equals(builtPreview) || status.get().state().equals("building"))
                        && System.nanoTime() - lastChange >= 2_000_000L) {
                    long textStarted = System.nanoTime();
                    DevelopmentInputs inputs;
                    try { inputs = DevelopmentInputs.read(module, watched, preview); }
                    catch (java.nio.file.NoSuchFileException saving) { continue; }
                    if (!inputs.snapshot().equals(observed) || !inputs.preview().equals(observedPreview)) continue;
                    var text = textUpdates.read(observed, inputs.jx());
                    long textPrepared = System.nanoTime();
                    // Text, like CSS, updates the running generation and consumes no dependency bytecode.
                    // All watched Java/POM/tool configuration must match its checked source baseline.
                    // A compiler build still verifies the complete dependency-content fingerprint.
                    boolean textOnly = fast != null && textUpdates.compatible(text);
                    long textChecked = System.nanoTime();
                    if (!textOnly && System.nanoTime() - lastChange < 50_000_000L) continue;
                    // A truncate/write save may finish while text planning rejects
                    // the earlier snapshot. Do not compile a revision already stale.
                    if (changed(inputs, watched)) { built = successful; continue; }
                    built = observed;
                    builtPreview = observedPreview;
                    DevelopmentSnapshot.Change change = observed.changeFrom(successful, web);
                    boolean compiled = false;
                    if (textOnly) {
                        if (changed(inputs, watched)) { built = successful; continue; }
                        server.publishText(text.plan());
                        status.updateAndGet(old -> old.state("ready"));
                        getLog().info("Published JX text without compilation, revision " + observed.revision()
                                + " prepareMs=" + (textPrepared - textStarted) / 1_000_000
                                + " matchMs=" + (textChecked - textPrepared) / 1_000_000
                                + " publishMs=" + (System.nanoTime() - textChecked) / 1_000_000);
                    } else if (change != DevelopmentSnapshot.Change.JAVA) {
                        try (var assets = inputs.web(web, metadata())) {
                            if (changed(inputs, watched)) { built = successful; continue; }
                            server.publishResources(assets.path(), change == DevelopmentSnapshot.Change.RELOAD);
                            status.updateAndGet(old -> new DevServer.Status(old.version(), "ready", old.resources() + 1,
                                    old.reload() + (change == DevelopmentSnapshot.Change.RELOAD ? 1 : 0)));
                            getLog().info("Published JX resources without compilation, revision " + observed.revision());
                        } catch (IOException failure) {
                            status.updateAndGet(old -> old.state("failed"));
                            getLog().error("Resource update failed; previous assets retained: " + failure.getMessage());
                            if (preview != null && !changed(inputs, watched)) {
                                String message = String.valueOf(failure.getMessage());
                                preview.completed(inputs.preview(), observed.revision(), false, List.of(),
                                        message.substring(0, Math.min(4096, message.length())));
                            }
                        }
                    } else if (fast != null) {
                        compiled = true;
                        long buildStarted = System.nanoTime();
                        long publishNanos = 0;
                        status.updateAndGet(old -> old.state("building")); server.signal();
                        if (preview != null) preview.phase(PreviewProtocol.Phase.BUILDING);
                        try {
                            var result = fast.build(inputs, buildTimeoutSeconds);
                            if (changed(inputs, watched)) {
                                getLog().info("Discarded superseded JX build revision " + observed.revision());
                            } else if (result.success()) {
                                long publishStarted = System.nanoTime();
                                try (var assets = inputs.web(web, metadata())) { fast.publishFiles(assets.path()); server.publish(); }
                                status.updateAndGet(old -> new DevServer.Status(old.version() + 1, "ready", old.resources() + 1,
                                        old.reload() + (server.reloadRequired() ? 1 : 0)));
                                publishNanos = System.nanoTime() - publishStarted;
                            } else if (!result.success()) {
                                result.diagnostics().forEach(getLog()::error);
                                status.updateAndGet(old -> old.state("failed"));
                            }
                            if (preview != null && !changed(inputs, watched))
                                preview.completed(inputs.preview(), observed.revision(), result.success(), result.problems(),
                                        result.success() ? "" : detail(result));
                            getLog().info("JX fast timing revision=" + observed.revision() + " javaMs=" + result.javaMs()
                                    + " teaVmMs=" + result.teaVmMs() + " bundleMs=" + result.bundleMs()
                                    + " version=" + status.get().version() + " scanMs=" + scanNanos / 1_000_000
                                    + " quietMs=" + (buildStarted - lastChange) / 1_000_000
                                    + " publishMs=" + publishNanos / 1_000_000);
                        } catch (Exception failure) {
                            fast.close(); fast = null;
                            if ("fast".equals(devMode) || preview != null) throw new MojoExecutionException("Fast development failed; restart jx:dev", failure);
                            getLog().warn("JX auto fallback to Maven: " + failure.getMessage());
                            build(wrapper, status, server, observed, watched);
                        }
                    } else {
                        build(wrapper, status, server, observed, watched);
                        if (!workerAttempted && !"maven".equals(devMode) && unsupported == null && status.get().state().equals("ready")) {
                            workerAttempted = true;
                            startFast(observed, watched, web);
                        }
                    }
                    server.signal();
                    if (status.get().state().equals("ready")) {
                        successful = observed; textUpdates.accept(text);
                        if (!compiled && preview != null && !changed(inputs, watched))
                            preview.completed(inputs.preview(), observed.revision(), true, List.of(), "");
                    }
                }
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            if (control != null && control.failure() != null)
                throw new MojoExecutionException("Frontend coordinator disconnected", control.failure());
            getLog().info("JX development server stopped");
        } catch (IOException | IllegalArgumentException ex) {
            throw new MojoExecutionException("Cannot run JX development server", ex);
        } finally {
            stopProcess();
            if (fast != null) fast.close();
            try { Runtime.getRuntime().removeShutdownHook(shutdown); }
            catch (IllegalStateException ignored) { /* JVM shutdown already owns the hook. */ }
        }
    }

    private static DevSessionProtocol.Reply reply(long id, DevSessionProtocol.Phase phase, DevelopmentSnapshot snapshot,
                                                  String message, DevServer server, AtomicReference<DevServer.Status> status) {
        return new DevSessionProtocol.Reply(DevSessionProtocol.VERSION, id, phase, snapshot.revision(), message, server.port(), status.get().version());
    }

    private void startFast(DevelopmentSnapshot observed, List<Path> watched, Path web) throws MojoExecutionException {
        try {
            fast = new FastDevelopment(project, pluginArtifacts, browserDirectory.toPath().toAbsolutePath(), web);
            var warmed = fast.build(DevelopmentInputs.read(module, watched, preview), buildTimeoutSeconds);
            if (!warmed.success() && !superseded(observed, watched)) throw new IOException(String.join("\n", warmed.diagnostics()));
            getLog().info("JX fast development ready: persistent javac, TeaVM and esbuild; no Maven per source save");
        } catch (Exception failure) {
            if (fast != null) { fast.close(); fast = null; }
            if ("fast".equals(devMode)) throw new MojoExecutionException("Cannot start fast development", failure);
            getLog().warn("JX auto fallback to Maven: " + failure.getMessage());
        }
    }

    private Path metadata() { return Path.of(project.getBuild().getDirectory(), "jx"); }
    private static String detail(DevProtocol.Result result) {
        String value = String.join("\n", result.diagnostics());
        return value.substring(0, Math.min(4096, value.length()));
    }
    private PreviewSession.Snapshot previewSnapshot() {
        return preview == null ? new PreviewSession.Snapshot("", 0, List.of()) : preview.snapshot();
    }
    private DevelopmentSnapshot observe(List<Path> watched, PreviewSession.Snapshot snapshot) throws IOException {
        return DevelopmentInputs.observe(module, watched, snapshot);
    }
    private boolean changed(DevelopmentInputs inputs, List<Path> watched) throws IOException {
        if (preview != null && !preview.current(inputs.preview())) return true;
        try { return !inputs.snapshot().equals(observe(watched, previewSnapshot())); }
        catch (java.nio.file.NoSuchFileException saving) { return true; }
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
        command.addAll(invocation.arguments());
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
            if (superseded(requested, watched)) {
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
