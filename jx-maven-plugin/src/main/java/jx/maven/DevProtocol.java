package jx.maven;

import com.google.gson.Gson;
import java.io.*;
import java.util.List;

/** Private, bounded JSON-lines protocol. No application values cross this boundary. */
final class DevProtocol {
    static final Gson JSON = new Gson();
    record Config(String fingerprint, String root, String owned, String metadata, String mainClass, String browserMainClass,
                  List<String> classpath, List<String> contractTypes, List<String> apiTypes) {
        Config { classpath = List.copyOf(classpath); contractTypes = List.copyOf(contractTypes); apiTypes = List.copyOf(apiTypes); }
    }
    record Request(String revision, String configuration) {
        Request {
            if (revision == null || !revision.matches("[a-f0-9]{64}") || configuration == null
                    || !configuration.matches("[a-f0-9]{64}")) throw new IllegalArgumentException("Invalid revision/configuration");
        }
    }
    record Result(String revision, String configuration, boolean success, List<String> diagnostics,
                  long javaMs, long teaVmMs, long bundleMs, List<jx.development.PreviewProtocol.Problem> problems) {
        Result {
            diagnostics = List.copyOf(diagnostics);
            problems = problems == null ? List.of() : List.copyOf(problems);
        }
    }
    static String line(Reader input) throws IOException {
        StringBuilder line = new StringBuilder();
        for (int value; (value = input.read()) != -1;) {
            if (value == '\n') return line.toString();
            if (line.length() >= 256 * 1024) throw new IOException("Development protocol frame exceeds 256 KiB");
            line.append((char) value);
        }
        if (!line.isEmpty()) throw new EOFException("Truncated development frame");
        return null;
    }
    private DevProtocol() {}
}
