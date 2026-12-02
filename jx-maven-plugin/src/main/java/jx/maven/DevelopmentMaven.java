package jx.maven;

import java.io.File;
import java.nio.file.*;
import java.util.*;
import org.apache.maven.execution.MavenExecutionRequest;

/** Resolution and model inputs inherited by owned Maven processes. Credentials
 * remain in settings files; neither their contents nor user property values are
 * logged. Invocation-local paths are made absolute before changing modules. */
record DevelopmentMaven(List<String> arguments, List<Path> configuration) {
    DevelopmentMaven { arguments = List.copyOf(arguments); configuration = List.copyOf(configuration); }
    static DevelopmentMaven capture(MavenExecutionRequest request) {
        Objects.requireNonNull(request);
        var arguments = new ArrayList<String>(); var files = new ArrayList<Path>();
        file(arguments, files, "-s", request.getUserSettingsFile());
        file(arguments, files, "-gs", request.getGlobalSettingsFile());
        file(arguments, files, "-t", request.getUserToolchainsFile());
        file(arguments, files, "-gt", request.getGlobalToolchainsFile());
        if (request.getLocalRepositoryPath() != null)
            arguments.add("-Dmaven.repo.local=" + request.getLocalRepositoryPath().toPath().toAbsolutePath().normalize());
        if (request.isOffline()) arguments.add("-o");
        if (request.isUpdateSnapshots()) arguments.add("-U");
        if (request.isNoSnapshotUpdates()) arguments.add("-nsu");
        if ("fail".equals(request.getGlobalChecksumPolicy())) arguments.add("-C");
        else if ("warn".equals(request.getGlobalChecksumPolicy())) arguments.add("-c");
        var profiles = new ArrayList<String>();
        request.getActiveProfiles().forEach(profile -> profiles.add(profile(profile)));
        request.getInactiveProfiles().forEach(profile -> profiles.add("!" + profile(profile)));
        if (!profiles.isEmpty()) arguments.addAll(List.of("-P", String.join(",", profiles)));
        Properties properties = request.getUserProperties();
        for (String key : properties.stringPropertyNames().stream().sorted().toList()) {
            if (key.equals("maven.repo.local")) continue; // The resolved path above is authoritative.
            String value = properties.getProperty(key);
            if (key.isEmpty() || key.indexOf('=') >= 0 || controls(key) || controls(value))
                throw new IllegalArgumentException("Unsupported development Maven property name or control character");
            arguments.add("-D" + key + "=" + value);
        }
        if (arguments.size() > 1024 || arguments.stream().mapToLong(String::length).sum() > 65536)
            throw new IllegalArgumentException("Development Maven arguments exceed the bounded child invocation");
        return new DevelopmentMaven(arguments, files);
    }
    private static String profile(String value) {
        if (value.isBlank() || value.contains(",") || controls(value))
            throw new IllegalArgumentException("Unsupported development Maven profile selector");
        return value;
    }
    private static boolean controls(String text) { return text.chars().anyMatch(c -> c < 32); }
    private static void file(List<String> arguments, List<Path> watched, String option, File file) {
        if (file == null) return;
        Path path = file.toPath().toAbsolutePath().normalize();
        watched.add(path);
        // Maven records default settings/toolchain paths even when absent.
        if (Files.isRegularFile(path)) arguments.addAll(List.of(option, path.toString()));
    }
    @Override public String toString() { return "DevelopmentMaven[arguments=redacted, configurationFiles=" + configuration.size() + "]"; }
}
