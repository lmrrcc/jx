package jx.compiler;

import java.nio.file.*;
import java.util.*;
import javax.tools.ToolProvider;
import jx.http.HttpApi;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class HttpApiGeneratorTest {
    @TempDir Path root;

    @Test void oneBinaryContractGeneratesBothSidesWithStableSchemaAndStrictRecords() throws Exception {
        contract("String name, boolean enabled, int count", "/api/greeting", "");
        var browser = generate(HttpApiGenerator.Target.BROWSER);
        var spring = generate(HttpApiGenerator.Target.SPRING);
        assertEquals(3, browser.size());
        assertEquals(1, spring.size());
        String client = browser.stream().filter(s -> s.qualifiedName().endsWith("Client")).findFirst().orElseThrow().content();
        String server = spring.getFirst().content();
        assertEquals(schema(client), schema(server));
        assertTrue(client.contains("jx.Task<sample.Response, jx.browser.Http.Failure<sample.Response>>"));
        assertTrue(client.contains("withHeader(\"X-JX-Schema\", SCHEMA)"));
        assertTrue(server.contains("json.get(\"count\").intValue()"));
        assertTrue(server.contains("json.get(\"enabled\").booleanValue()"));
        assertEquals(browser, generate(HttpApiGenerator.Target.BROWSER));
        contract("String name, boolean enabled, int count", "/api/renamed", "");
        assertNotEquals(schema(client), schema(generate(HttpApiGenerator.Target.SPRING).getFirst().content()));
        String renamed = schema(generate(HttpApiGenerator.Target.SPRING).getFirst().content());
        contract("String name, boolean enabled, int revision", "/api/renamed", "");
        assertNotEquals(renamed, schema(generate(HttpApiGenerator.Target.SPRING).getFirst().content()));
    }

    @Test void unsupportedTypesAndDeclarationsHaveExplicitDiagnostics() throws Exception {
        contract("long count", "/api/greeting", "");
        assertTrue(assertThrows(IllegalArgumentException.class, () -> generate(HttpApiGenerator.Target.BROWSER)).getMessage().contains("unsupported wire type long"));
        for (String path : List.of("//elsewhere", "/api/../secret", "/api/{name}", "/api/name?q=x", "/api/%2f", "/api/a#b")) {
            contract("String name", path, "");
            assertTrue(assertThrows(IllegalArgumentException.class, () -> generate(HttpApiGenerator.Target.SPRING)).getMessage().contains("literal absolute POST path"));
        }
        contract("String name", "/api/greeting", "@jx.http.Post(\"/api/greeting\") Response other(Request request);");
        assertThrows(IllegalArgumentException.class, () -> generate(HttpApiGenerator.Target.BROWSER));
        contract("String name", "/api/greeting", "default int helper() { return 1; }");
        assertThrows(IllegalArgumentException.class, () -> generate(HttpApiGenerator.Target.BROWSER));
        contract("String name", "/api/greeting", "@jx.http.Post(\"/api/overload\") Response greet(Response request);");
        assertThrows(IllegalArgumentException.class, () -> generate(HttpApiGenerator.Target.BROWSER));
    }

    private List<RecordCodecGenerator.Source> generate(HttpApiGenerator.Target target) throws Exception {
        return new HttpApiGenerator().generate(List.of("sample.GreetingApi"),
                List.of(root.resolve("classes"), annotations()), target);
    }
    private void contract(String fields, String path, String extra) throws Exception {
        Path sources = Files.createDirectories(root.resolve("source/sample"));
        Files.writeString(sources.resolve("Request.java"), "package sample; public record Request(" + fields + ") { static { if (System.nanoTime() != 0) throw new AssertionError(\"must not initialize\"); } }");
        Files.writeString(sources.resolve("Response.java"), "package sample; public record Response(String message) {}");
        Files.writeString(sources.resolve("GreetingApi.java"), "package sample; @jx.http.HttpApi public interface GreetingApi { @jx.http.Post(\"" + path + "\") Response greet(Request request); " + extra + " }");
        Path classes = Files.createDirectories(root.resolve("classes"));
        var options = new ArrayList<>(List.of("-proc:none", "--release", "25", "-classpath", annotations().toString(), "-d", classes.toString()));
        try (var files = Files.list(sources)) { options.addAll(files.map(Path::toString).sorted().toList()); }
        assertEquals(0, ToolProvider.getSystemJavaCompiler().run(null, null, null, options.toArray(String[]::new)));
        // Only compiled symbols remain; source discovery cannot hide a binary-contract defect.
        try (var files = Files.list(sources)) { for (Path file : files.toList()) Files.delete(file); }
    }
    private Path annotations() throws Exception { return Path.of(HttpApi.class.getProtectionDomain().getCodeSource().getLocation().toURI()); }
    private String schema(String source) {
        var match = java.util.regex.Pattern.compile("SCHEMA = \"([a-f0-9]{64})\"").matcher(source);
        assertTrue(match.find()); return match.group(1);
    }
}
