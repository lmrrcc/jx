package jx.maven;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import org.apache.maven.artifact.Artifact;
import org.apache.maven.project.MavenProject;
import org.codehaus.plexus.util.xml.Xpp3Dom;

/** Coordinator-owned isolated workers. One synchronous request in flight; the watcher coalesces later saves. */
final class FastDevelopment implements AutoCloseable {
    private final Path owned;
    private final Path metadata;
    private final Path web;
    private final Path site;
    private final Path module;
    private final List<Path> configurationFiles;
    private final String fingerprint;
    private final Channel java;
    private final Channel node;
    private final java.util.concurrent.atomic.AtomicBoolean closed = new java.util.concurrent.atomic.AtomicBoolean();

    static String unsupported(MavenProject project) {
        if (Runtime.version().feature() != 25) return "requires the project JDK 25";
        if (!"25".equals(project.getProperties().getProperty("maven.compiler.release"))) return "requires Java release 25";
        if (!"jar".equals(project.getPackaging())) return "requires a single browser jar module";
        if (project.getBuild().getSourceDirectory() == null || !Path.of(project.getBuild().getSourceDirectory()).equals(project.getBasedir().toPath().resolve("src/main/java"))) return "custom Java source roots";
        try { contractTypes(project); apiTypes(project); }
        catch (IllegalArgumentException unsupported) { return unsupported.getMessage(); }
        for (var plugin : project.getBuildPlugins()) {
            String id = plugin.getArtifactId();
            if (id.equals("jx-maven-plugin")) {
                if (!plugin.getGroupId().equals("dev.jx")) return "unrecognized JX plugin group";
                if (plugin.getConfiguration() != null) return "custom JX plugin configuration";
                for (var execution : plugin.getExecutions()) {
                    if (execution.getGoals().equals(List.of("record-codecs"))) continue;
                    if (execution.getGoals().equals(List.of("http-apis"))) continue;
                    if (execution.getConfiguration() != null || execution.getGoals().stream().anyMatch(g -> !Set.of("generate", "check", "generate-test", "check-test", "browser", "web-jar").contains(g)))
                        return "additional JX generators or execution configuration";
                }
            } else if (id.equals("teavm-maven-plugin")) {
                var config = (Xpp3Dom) plugin.getConfiguration();
                if (config == null || config.getChild("mainClass") == null) return "TeaVM mainClass is required";
                String applicationMain = project.getProperties().getProperty("jx.browserMainClass");
                if (applicationMain != null && (!javax.lang.model.SourceVersion.isName(applicationMain)
                        || applicationMain.equals(BrowserBootstrap.ENTRY)
                        || !BrowserBootstrap.ENTRY.equals(config.getChild("mainClass").getValue())))
                    return "class checkpoint bootstrap requires a valid application main and the generated TeaVM entry";
                if (applicationMain == null && BrowserBootstrap.ENTRY.equals(config.getChild("mainClass").getValue()))
                    return "generated TeaVM entry requires jx.browserMainClass";
                if (config.getChild("targetType") == null || !"JAVASCRIPT".equals(config.getChild("targetType").getValue())) return "requires TeaVM JavaScript target";
                if (config.getChild("jsModuleType") == null || !"ES2015".equals(config.getChild("jsModuleType").getValue())) return "requires ES2015 TeaVM modules";
                if (config.getChild("targetFileName") == null || !"application.js".equals(config.getChild("targetFileName").getValue())) return "custom TeaVM output file";
                for (var child : config.getChildren()) if (!Set.of("mainClass", "targetType", "jsModuleType", "targetDirectory", "targetFileName", "minifying", "sourceMapsGenerated", "sourceFilesCopied").contains(child.getName())) return "custom TeaVM option " + child.getName();
                for (var execution : plugin.getExecutions()) if (execution.getConfiguration() != null
                        && !execution.getConfiguration().toString().equals(config.toString())) return "TeaVM execution configuration";
            } else if (!Set.of("maven-clean-plugin", "maven-resources-plugin", "maven-compiler-plugin", "maven-surefire-plugin", "maven-jar-plugin", "maven-install-plugin", "maven-deploy-plugin", "maven-site-plugin", "jacoco-maven-plugin").contains(id)) return "additional build plugin " + id;
            if (id.equals("maven-compiler-plugin") && plugin.getConfiguration() != null) return "custom javac configuration or processors";
            if (Set.of("maven-resources-plugin", "maven-compiler-plugin").contains(id))
                for (var execution : plugin.getExecutions()) if (execution.getConfiguration() != null) return "custom compiler/resource execution";
        }
        if (project.getBuildPlugins().stream().noneMatch(p -> p.getArtifactId().equals("teavm-maven-plugin"))) return "no TeaVM browser execution";
        if (Files.exists(project.getBasedir().toPath().resolve("src/main/resources"))) return "application resources need Maven processing";
        for (var resource : project.getResources()) if (Files.exists(Path.of(resource.getDirectory()))) return "application resources need Maven processing";
        return null;
    }

    /** Only the framework's single default codec output is reproducible in a private worker tree. */
    static List<String> contractTypes(MavenProject project) {
        var result = new ArrayList<String>();
        boolean found = false;
        for (var plugin : project.getBuildPlugins()) {
            if (!plugin.getArtifactId().equals("jx-maven-plugin")) continue;
            for (var execution : plugin.getExecutions()) {
                if (!execution.getGoals().contains("record-codecs")) continue;
                if (found || !execution.getGoals().equals(List.of("record-codecs")))
                    throw new IllegalArgumentException("requires one standalone record-codecs execution");
                found = true;
                var configuration = (Xpp3Dom) execution.getConfiguration();
                if (configuration == null) continue;
                if (configuration.getAttributeNames().length != 0 || configuration.getChildCount() != 1
                        || configuration.getChild("contractTypes") == null)
                    throw new IllegalArgumentException("custom record-codecs configuration or output");
                var types = configuration.getChild("contractTypes");
                if (types.getAttributeNames().length != 0 || types.getChildCount() > 64)
                    throw new IllegalArgumentException("unsupported record-codecs type list");
                for (var type : types.getChildren()) {
                    String name = type.getValue();
                    if (!type.getName().equals("contractType") || type.getChildCount() != 0
                            || type.getAttributeNames().length != 0 || name == null
                            || !javax.lang.model.SourceVersion.isName(name) || result.contains(name))
                        throw new IllegalArgumentException("invalid or duplicate record-codecs type");
                    result.add(name);
                }
            }
        }
        return List.copyOf(result);
    }

    /** Only generated browser HTTP clients with default owned outputs are reproducible here. */
    static List<String> apiTypes(MavenProject project) {
        var result = new ArrayList<String>();
        boolean found = false;
        for (var plugin : project.getBuildPlugins()) {
            if (!plugin.getArtifactId().equals("jx-maven-plugin")) continue;
            for (var execution : plugin.getExecutions()) {
                if (!execution.getGoals().contains("http-apis")) continue;
                if (found || !execution.getGoals().equals(List.of("http-apis")))
                    throw new IllegalArgumentException("requires one standalone http-apis execution");
                found = true;
                var configuration = (Xpp3Dom) execution.getConfiguration();
                if (configuration == null || configuration.getAttributeNames().length != 0
                        || configuration.getChild("apiTypes") == null
                        || configuration.getChildCount() != (configuration.getChild("apiTarget") == null ? 1 : 2))
                    throw new IllegalArgumentException("custom http-apis configuration or output");
                var target = configuration.getChild("apiTarget");
                if (target != null && (!"browser".equals(target.getValue()) || target.getAttributeNames().length != 0 || target.getChildCount() != 0))
                    throw new IllegalArgumentException("fast HTTP generation requires the browser target");
                var types = configuration.getChild("apiTypes");
                if (types.getAttributeNames().length != 0 || types.getChildCount() > 16)
                    throw new IllegalArgumentException("unsupported http-apis type list");
                for (var type : types.getChildren()) {
                    String name = type.getValue();
                    if (!type.getName().equals("apiType") || type.getChildCount() != 0 || type.getAttributeNames().length != 0
                            || name == null || !javax.lang.model.SourceVersion.isName(name) || result.contains(name))
                        throw new IllegalArgumentException("invalid or duplicate HTTP API type");
                    result.add(name);
                }
            }
        }
        return List.copyOf(result);
    }

    FastDevelopment(MavenProject project, List<Artifact> pluginArtifacts, Path site, Path web) throws Exception {
        this.site = site; this.web = web;
        module = project.getBasedir().toPath().toRealPath();
        metadata = Path.of(project.getBuild().getDirectory(), "jx", "dev-browser").toAbsolutePath();
        owned = Files.createTempDirectory(metadata, "fast-");
        try {
        Path npm = BrowserMojo.npmRoot(project.getBasedir().toPath());
        var dependencies = project.getRuntimeClasspathElements().stream().map(Path::of)
                .filter(p -> !p.equals(Path.of(project.getBuild().getOutputDirectory()))).toList();
        var configs = new ArrayList<Path>(List.of(npm.resolve("package-lock.json"), npm.resolve("package.json")));
        for (MavenProject p = project; p != null; p = p.getParent()) if (p.getFile() != null) configs.add(p.getFile().toPath());
        configs.addAll(dependencies);
        configurationFiles = List.copyOf(configs);
        fingerprint = DevelopmentSnapshot.read(configurationFiles).revision();
        var teavm = project.getBuildPlugins().stream().filter(p -> p.getArtifactId().equals("teavm-maven-plugin")).findFirst().orElseThrow();
        String main = ((Xpp3Dom) teavm.getConfiguration()).getChild("mainClass").getValue();
        var config = new DevProtocol.Config(fingerprint, module.toString(), owned.toString(), metadata.toString(), main,
                project.getProperties().getProperty("jx.browserMainClass"),
                dependencies.stream().map(Path::toString).toList(), contractTypes(project), apiTypes(project));
        Path file = owned.resolve("configuration.json"); Files.writeString(file, DevProtocol.JSON.toJson(config));
        // Reuse the already-qualified bootstrap and renderer, changing only the compiled module path.
        String entry = Files.readString(metadata.resolve("entry.mjs"));
        String original = metadata.relativize(Path.of(project.getBuild().getDirectory(), "browser", "application.js")).toString().replace('\\', '/');
        if (!original.startsWith(".")) original = "./" + original;
        String imported = DevProtocol.JSON.toJson(original);
        if (!entry.contains(imported)) throw new IOException("Custom browser entry requires Maven mode");
        entry = entry.replace(imported, "\"./browser/application.js\"")
                .replace("'./hot-protocol.mjs'", DevProtocol.JSON.toJson(metadata.resolve("hot-protocol.mjs").toString()));
        Files.writeString(owned.resolve("entry.mjs"), entry);
        try (var resource = FastDevelopment.class.getResourceAsStream("/jx-dev-bundler.mjs")) {
            if (resource == null) throw new IOException("Missing bundler worker");
            Files.copy(resource, owned.resolve("bundler.mjs"));
        }
        var paths = new LinkedHashSet<String>();
        paths.add(Path.of(DevWorker.class.getProtectionDomain().getCodeSource().getLocation().toURI()).toString());
        for (Artifact artifact : pluginArtifacts) if (artifact.getFile() != null) paths.add(artifact.getFile().getAbsolutePath());
        String executable = System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win") ? "java.exe" : "java";
        java = new Channel(List.of(Path.of(System.getProperty("java.home"), "bin", executable).toString(), "-Xmx768m", "-cp",
                String.join(File.pathSeparator, paths), DevWorker.class.getName(), file.toString()), project.getBasedir());
        try { node = new Channel(List.of("node", owned.resolve("bundler.mjs").toString(), npm.toString(), metadata.toString(), owned.toString()), project.getBasedir()); }
        catch (IOException failure) { java.close(); throw failure; }
        } catch (Exception failure) {
            try { DevWorker.clear(owned); } catch (IOException cleanup) { failure.addSuppressed(cleanup); }
            throw failure;
        }
    }

    boolean configurationChanged() throws IOException { return !fingerprint.equals(DevelopmentSnapshot.read(configurationFiles).revision()); }

    DevProtocol.Result build(DevelopmentInputs inputs, int timeoutSeconds) throws Exception {
        if (configurationChanged()) throw new IOException("Fast development configuration changed; restart jx:dev to resolve it again");
        String revision = inputs.snapshot().revision();
        Files.writeString(owned.resolve("sources.json"), DevProtocol.JSON.toJson(inputs.wire(module)));
        var request = new DevProtocol.Request(revision, fingerprint);
        var compiled = java.request(request, timeoutSeconds);
        if (!compiled.success()) return compiled;
        var bundled = node.request(request, timeoutSeconds);
        return new DevProtocol.Result(revision, fingerprint, bundled.success(), bundled.diagnostics(), compiled.javaMs(), compiled.teaVmMs(), bundled.bundleMs(), compiled.problems());
    }

    void publishFiles() throws IOException {
        publishFiles(web);
    }
    void publishFiles(Path webInputs) throws IOException {
        BrowserMojo.copyAssets(webInputs, site, metadata.resolve("assets.txt"));
        for (String name : List.of("application.js", "application.js.map"))
            Files.copy(metadata.resolve("bundle").resolve(name), site.resolve(name), StandardCopyOption.REPLACE_EXISTING);
    }

    @Override public void close() {
        if (!closed.compareAndSet(false, true)) return;
        node.close(); java.close();
        try { DevWorker.clear(owned); } catch (IOException failure) { System.err.println("Could not remove development session: " + failure.getMessage()); }
    }

    private static final class Channel implements AutoCloseable {
        private final Process process;
        private final BufferedReader input;
        private final BufferedWriter output;
        private final ExecutorService reader = Executors.newVirtualThreadPerTaskExecutor();
        private final java.util.concurrent.atomic.AtomicBoolean closed = new java.util.concurrent.atomic.AtomicBoolean();
        Channel(List<String> command, File directory) throws IOException {
            process = new ProcessBuilder(command).directory(directory).redirectError(ProcessBuilder.Redirect.INHERIT).start();
            input = process.inputReader(StandardCharsets.UTF_8); output = process.outputWriter(StandardCharsets.UTF_8);
        }
        DevProtocol.Result request(DevProtocol.Request request, int timeout) throws Exception {
            output.write(DevProtocol.JSON.toJson(request)); output.newLine(); output.flush();
            var reply = reader.submit(() -> DevProtocol.line(input));
            String line;
            try { line = reply.get(timeout, TimeUnit.SECONDS); }
            catch (Exception failure) { close(); throw failure; }
            if (line == null) throw new EOFException("Development worker exited");
            var result = DevProtocol.JSON.fromJson(line, DevProtocol.Result.class);
            if (!request.revision().equals(result.revision()) || !request.configuration().equals(result.configuration())) throw new IOException("Mismatched worker revision");
            return result;
        }
        @Override public void close() {
            if (!closed.compareAndSet(false, true)) return;
            try { output.close(); } catch (IOException ignored) { }
            var children = process.descendants().toList();
            process.destroy();
            children.forEach(ProcessHandle::destroy);
            try { if (!process.waitFor(2, TimeUnit.SECONDS)) process.destroyForcibly(); }
            catch (InterruptedException interrupted) { process.destroyForcibly(); Thread.currentThread().interrupt(); }
            children.stream().filter(ProcessHandle::isAlive).forEach(ProcessHandle::destroyForcibly);
            try { input.close(); } catch (IOException ignored) { }
            reader.shutdownNow();
        }
    }
}
