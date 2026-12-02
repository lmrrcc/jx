package jx.maven;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.apache.maven.plugin.logging.Log;

/** Locked browser-tool setup for an explicitly invoked Maven build/development session. */
final class BrowserTools {
    static void prepare(Path root, Log log) throws IOException, InterruptedException {
        if (Runtime.version().feature() != 25) throw new IOException("This JX template requires JDK 25; select it with JAVA_HOME");
        String node = version(root, List.of("node", "--version"), "Node.js 22 or newer");
        var match = java.util.regex.Pattern.compile("v(\\d+)\\.\\d+\\.\\d+").matcher(node);
        if (!match.matches() || Integer.parseInt(match.group(1)) < 22)
            throw new IOException("This JX template requires Node.js 22 or newer; found " + node);
        String npm = version(root, npm("--version"), "npm");
        String fingerprint = fingerprint(root, node, npm);
        Path receipt = root.resolve("target/jx/npm-tools.sha256");
        if (Files.isRegularFile(receipt) && Files.size(receipt) < 256 && Files.readString(receipt).equals(fingerprint)
                && Files.isRegularFile(root.resolve("node_modules/esbuild/bin/esbuild"))
                && Files.isRegularFile(root.resolve("node_modules/react/package.json"))
                && Files.isRegularFile(root.resolve("node_modules/react-dom/package.json"))) return;
        log.info("Installing locked browser tools with npm ci in " + root);
        Process process = new ProcessBuilder(npm("ci", "--no-audit", "--no-fund")).directory(root.toFile()).inheritIO().start();
        try {
            if (!process.waitFor(300, TimeUnit.SECONDS)) throw new IOException("npm ci exceeded five minutes");
            if (process.exitValue() != 0) throw new IOException("npm ci failed with exit " + process.exitValue() + "; inspect the npm diagnostics above");
        } finally { stop(process); }
        if (!fingerprint.equals(fingerprint(root, node, npm))) throw new IOException("Browser dependencies changed during npm ci; run the build again");
        if (!Files.isRegularFile(root.resolve("node_modules/esbuild/bin/esbuild"))) throw new IOException("npm ci did not install the locked esbuild tool");
        Files.createDirectories(receipt.getParent());
        GenerationService.write(receipt, fingerprint);
    }
    private static String version(Path root, List<String> command, String required) throws IOException, InterruptedException {
        Process process;
        try { process = new ProcessBuilder(command).directory(root.toFile()).redirectErrorStream(true).start(); }
        catch (IOException missing) { throw new IOException(required + " is required on PATH before building this JX application", missing); }
        try {
            if (!process.waitFor(10, TimeUnit.SECONDS)) throw new IOException(required + " version check timed out");
            byte[] output = process.getInputStream().readNBytes(4097);
            if (process.exitValue() != 0 || output.length > 4096) throw new IOException("Cannot determine " + required + " version");
            return new String(output, StandardCharsets.UTF_8).strip();
        } finally { stop(process); }
    }
    private static List<String> npm(String... arguments) {
        var command = new ArrayList<String>();
        if (System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win"))
            command.addAll(List.of("cmd.exe", "/d", "/c", "npm.cmd"));
        else command.add("npm");
        command.addAll(List.of(arguments)); return List.copyOf(command);
    }
    private static String fingerprint(Path root, String node, String npm) throws IOException {
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            for (String name : List.of("package.json", "package-lock.json")) {
                Path file = root.resolve(name);
                if (!Files.isRegularFile(file) || Files.size(file) > 2_097_152)
                    throw new IOException("A bounded " + name + " is required in " + root);
                digest.update(Files.readAllBytes(file));
            }
            digest.update((node + "\n" + npm + "\n" + System.getProperty("os.name") + "\n" + System.getProperty("os.arch")).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
    private static void stop(Process process) {
        if (!process.isAlive()) return;
        var descendants = process.descendants().toList();
        descendants.forEach(ProcessHandle::destroy); process.destroy();
        try { if (!process.waitFor(2, TimeUnit.SECONDS)) process.destroyForcibly(); }
        catch (InterruptedException interrupted) { process.destroyForcibly(); Thread.currentThread().interrupt(); }
        descendants.stream().filter(ProcessHandle::isAlive).forEach(ProcessHandle::destroyForcibly);
    }
    private BrowserTools() {}
}
