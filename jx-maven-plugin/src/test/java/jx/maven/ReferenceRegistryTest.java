package jx.maven;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import jx.compiler.references.ReferenceArchives;
import jx.compiler.references.ReferenceDescriptor;
import jx.compiler.references.ReferenceIndex;
import jx.compiler.references.ReferenceScanner;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class ReferenceRegistryTest {
    @TempDir Path temporary;
    private final ReferenceRegistryGenerator generator = new ReferenceRegistryGenerator();

    @Test void generationIsDeterministicAndKeepsPublicMetadataSeparateFromServerCode() throws Exception {
        Path root = project();
        var client = source(root, "library:client:1", ReferenceDescriptor.Kind.CLIENT, "fixture.ui", List.of("Panel"));
        var server = source(root, "library:server:1", ReferenceDescriptor.Kind.FUNCTION, "fixture.actions", List.of("read"));
        var clientModule = clientModule("fixture.ui");
        var serverModule = serverModule("fixture.actions", "bridges/server.mjs");
        Path first = root.resolve("target/first"), second = root.resolve("target/second");
        assertEquals(first.resolve("manifest.json"), generator.generate("build-one", root, first,
                List.of(clientModule, serverModule), List.of(client, server)));
        generator.generate("build-one", root, second, List.of(serverModule, clientModule), List.of(server, client));
        assertEquals(files(first), files(second), "Input/configuration order must not change generated identities");
        var snapshot = files(first);
        generator.generate("build-one", root, first, List.of(clientModule, serverModule), List.of(client, server));
        assertEquals(snapshot, files(first));
        String manifest = Files.readString(first.resolve("manifest.json"));
        assertTrue(manifest.contains("library:client:1"));
        assertTrue(manifest.contains(client.descriptorHash()));
        assertTrue(manifest.contains(server.descriptorHash()));
        String inputs = Files.readString(first.resolve("inputs.json"));
        assertTrue(inputs.contains(client.inputs().getFirst().sha256()));
        assertTrue(inputs.contains(server.inputs().getFirst().path().toString()));
        String publicModule = Files.readString(first.resolve("public.mjs"));
        assertTrue(publicModule.contains("\"id\":\"fixture.actions.ref0\""));
        assertFalse(publicModule.contains("import "));
        assertFalse(publicModule.contains("require("));
        assertFalse(publicModule.contains("SERVER_ONLY_SECRET_SENTINEL"));
        assertFalse(publicModule.contains(root.toString()), "Absolute producer paths belong only to build-time input validation");
        assertTrue(Files.readString(first.resolve("server-modules.cjs")).contains("require.resolveWeak(\"./server/fixture.actions.mjs\")"));
        assertFalse(Files.readString(first.resolve("server-modules.cjs")).contains("fixture.ui"));
        assertTrue(Files.readString(first.resolve("client/fixture.ui.mjs")).startsWith("'use client';"));
        assertFalse(Files.readString(first.resolve("ssr/fixture.ui.mjs")).contains("'use client'"));
    }

    @Test void userExportNamesDoNotBecomeCollidingOrForbiddenLocalBindings() throws Exception {
        Path root = project();
        var names = List.of("runtime", "checked", "describe", "eval", "arguments", "__jxRef0");
        var client = source(root, "client", ReferenceDescriptor.Kind.CLIENT, "fixture.ui", names);
        var server = source(root, "server", ReferenceDescriptor.Kind.FUNCTION, "fixture.actions", names);
        Path output = root.resolve("target/aliases");
        generator.generate("build-one", root, output,
                List.of(clientModule("fixture.ui"), serverModule("fixture.actions", "bridges/server.mjs")), List.of(client, server));
        for (String file : List.of("client/fixture.ui.mjs", "ssr/fixture.ui.mjs", "server/fixture.actions.mjs")) {
            String generated = Files.readString(output.resolve(file));
            for (String name : names) {
                assertTrue(generated.contains(" as " + name + "}"), file + ": missing export alias " + name);
                assertFalse(generated.contains("export const " + name + " ="), file + ": export name became a local binding");
            }
        }
        String serverModule = Files.readString(output.resolve("server/fixture.actions.mjs"));
        assertTrue(serverModule.contains("import {runtime, describe}"));
        assertTrue(serverModule.contains("const actual = describe(fn)"));
        assertFalse(serverModule.contains("runtime.describe"), "Introspection must not consume a handler export name");
        // Parsing and executing these ESM modules is exercised by the separate Node proof.
    }

    @Test void bindingsMustMatchTheCompleteDeclaredModuleAndRoleSet() throws Exception {
        Path root = project();
        var server = source(root, "server", ReferenceDescriptor.Kind.FUNCTION, "fixture.actions", List.of("read"));
        var binding = serverModule("fixture.actions", "bridges/server.mjs");
        Path output = root.resolve("target/invalid");
        assertThrows(IOException.class, () -> generator.generate("build-one", root, output, List.of(), List.of(server)));
        assertThrows(IOException.class, () -> generator.generate("build-one", root, output, List.of(binding, binding), List.of(server)));
        assertThrows(IOException.class, () -> generator.generate("build-one", root, output,
                List.of(binding, serverModule("fixture.extra", "bridges/server.mjs")), List.of(server)));
        var wrongRole = serverModule("fixture.actions", "bridges/server.mjs");
        wrongRole.setBrowserBridge("bridges/browser.mjs");
        assertThrows(IOException.class, () -> generator.generate("build-one", root, output, List.of(wrongRole), List.of(server)));
        var mixed = source(root, "client", ReferenceDescriptor.Kind.CLIENT, "fixture.actions", List.of("Panel"));
        // Use distinct IDs so the module-role conflict, rather than a duplicate ID, is the rejection.
        var original = mixed.index().entries().getFirst();
        var distinct = new ReferenceDescriptor(original.kind(), original.module(), original.exportName(), "fixture.panel",
                original.inputSchema(), original.outputSchema(), original.owner(), original.member(), original.signature(), original.classHash());
        var mixedSource = new ReferenceArchives.Loaded(mixed.artifact(), mixed.descriptorHash(),
                new ReferenceIndex(List.of(distinct)), mixed.inputs());
        assertThrows(IOException.class, () -> generator.generate("build-one", root, output, List.of(binding), List.of(server, mixedSource)));
        assertThrows(IllegalArgumentException.class, () -> generator.generate("invalid/build", root, output, List.of(binding), List.of(server)));
    }

    @Test void compiledClientBootstrapIsBoundedOwnedAndAttestedInBothEnvironments() throws Exception {
        Path root = project();
        var producer = source(root, "shared:client-props:1", ReferenceDescriptor.Kind.CLIENT_PROPS, "fixture.ui", List.of("Panel"));
        Path compiled = root.resolve("target/browser/application.js");
        Files.createDirectories(compiled.getParent());
        Files.writeString(compiled, "export function clientReferences() { throw new Error('Only invoked at runtime'); }\n");
        var binding = new ReferenceModule(); binding.setId("fixture.ui");
        binding.setBrowserEntry("target/browser/application.js"); binding.setSsrEntry("target/browser/application.js");
        Path output = root.resolve("target/generated");
        generator.generate("build-one", root, output, List.of(binding), List.of(producer));
        String browser = Files.readString(output.resolve("client/fixture.ui.mjs"));
        String ssr = Files.readString(output.resolve("ssr/fixture.ui.mjs"));
        assertTrue(browser.startsWith("'use client';"));
        assertFalse(ssr.contains("'use client'"));
        for (String module : List.of(browser, ssr)) {
            assertTrue(module.contains("clientReferences as __jxBootstrap"));
            assertTrue(module.contains("__jxModule.describe(__jxRef0)"));
            assertTrue(module.contains("\"fixture.ui.ref0\""));
            assertTrue(module.contains(".schema !== \"text-v1\""));
        }
        assertTrue(Files.readString(output.resolve("inputs.json")).contains(ReferenceScanner.hash(Files.readAllBytes(compiled))));
        assertThrows(IOException.class, () -> generator.generate("build-one", root, output,
                List.of(clientModule("fixture.ui")), List.of(producer)));
        binding.setBrowserBridge("bridges/browser.mjs");
        assertThrows(IOException.class, () -> generator.generate("build-one", root, output, List.of(binding), List.of(producer)));
        binding.setBrowserBridge(null); binding.setSsrEntry("target/missing.js");
        assertThrows(IOException.class, () -> generator.generate("build-one", root, output, List.of(binding), List.of(producer)));
        binding.setSsrEntry("target/browser/application.js");
        Files.write(compiled, new byte[16 * 1024 * 1024 + 1]);
        assertThrows(IOException.class, () -> generator.generate("build-one", root, output, List.of(binding), List.of(producer)));
    }

    @Test void invalidExternalOutputIsRejectedBeforeCreatingDirectories() throws Exception {
        Path root = project();
        Path outside = temporary.resolve("outside/not-created");
        assertThrows(IOException.class, () -> generator.generate("build-one", root, outside, List.of(), List.of()));
        assertFalse(Files.exists(temporary.resolve("outside")), "Rejected output must not create any external ancestor");
        Path external = Files.createDirectories(temporary.resolve("external"));
        Files.createSymbolicLink(root.resolve("escape"), external);
        assertThrows(IOException.class,
                () -> generator.generate("build-one", root, root.resolve("escape/not-created"), List.of(), List.of()));
        assertFalse(Files.exists(external.resolve("not-created")));
    }

    @Test void bridgePathsAreCanonicalOwnedAndBounded() throws Exception {
        Path root = project();
        var server = source(root, "server", ReferenceDescriptor.Kind.FUNCTION, "fixture.actions", List.of("read"));
        Path output = root.resolve("target/paths");
        for (String path : List.of("../outside.mjs", "bridges/../bridges/server.mjs", "./bridges/server.mjs",
                "bridges\\server.mjs", "bridges//server.mjs", "bridges/server%20one.mjs", "bridges/server#part.mjs",
                "file:server.mjs", root.resolve("bridges/server.mjs").toString()))
            assertThrows(IOException.class, () -> generator.generate("build-one", root, output,
                    List.of(serverModule("fixture.actions", path)), List.of(server)), path);
        Path outside = Files.writeString(temporary.resolve("outside.mjs"), "export const runtime = {};\n");
        Files.createSymbolicLink(root.resolve("bridges/linked.mjs"), outside);
        assertThrows(IOException.class, () -> generator.generate("build-one", root, output,
                List.of(serverModule("fixture.actions", "bridges/linked.mjs")), List.of(server)));
        Files.write(root.resolve("bridges/large.mjs"), new byte[1024 * 1024 + 1]);
        assertThrows(IOException.class, () -> generator.generate("build-one", root, output,
                List.of(serverModule("fixture.actions", "bridges/large.mjs")), List.of(server)));
        assertThrows(IOException.class, () -> generator.generate("build-one", root, output,
                java.util.Collections.nCopies(129, serverModule("fixture.actions", "bridges/server.mjs")), List.of(server)));
        assertThrows(IOException.class, () -> generator.generate("build-one", root, output,
                List.of(serverModule("fixture.actions", "bridges/server.mjs")), java.util.Collections.nCopies(257, server)));
    }

    private Path project() throws IOException {
        Path root = Files.createDirectories(temporary.resolve("project"));
        Files.createDirectories(root.resolve("bridges"));
        Files.writeString(root.resolve("bridges/browser.mjs"), "export const runtime = {};\n");
        Files.writeString(root.resolve("bridges/ssr.mjs"), "export const runtime = {};\n");
        Files.writeString(root.resolve("bridges/server.mjs"), "// SERVER_ONLY_SECRET_SENTINEL\nexport const runtime = {};\n");
        return root.toRealPath();
    }

    /** Preverified producer metadata is the unit boundary; archive admission has its own real-javac/JAR tests. */
    private ReferenceArchives.Loaded source(Path root, String artifact, ReferenceDescriptor.Kind kind, String module,
            List<String> exports) throws IOException {
        Path input = Files.writeString(root.resolve(module + "." + kind.name().toLowerCase(java.util.Locale.ROOT) + ".producer"),
                "producer " + artifact);
        String inputHash = ReferenceScanner.hash(Files.readAllBytes(input));
        var entries = new ArrayList<ReferenceDescriptor>();
        for (int i = 0; i < exports.size(); i++) entries.add(new ReferenceDescriptor(kind, module, exports.get(i),
                module + ".ref" + i, "text-v1", kind.client() ? "" : "text-v1", "fixture.References",
                kind == ReferenceDescriptor.Kind.CLIENT ? "JX" : "READ" + i,
                kind == ReferenceDescriptor.Kind.CLIENT ? "Ljx/ComponentType<Ljava/lang/String;>;"
                        : kind == ReferenceDescriptor.Kind.CLIENT_PROPS ? "Ljx/ClientPropsContract<Ljava/lang/String;>;"
                        : "Ljx/ServerFunction$Contract<Ljava/lang/String;Ljava/lang/String;>;", inputHash));
        var index = new ReferenceIndex(entries);
        return new ReferenceArchives.Loaded(artifact, ReferenceScanner.hash(index.bytes()), index,
                List.of(new ReferenceArchives.Input(input.toRealPath(), Files.size(input), inputHash)));
    }

    private static ReferenceModule clientModule(String id) {
        var module = new ReferenceModule(); module.setId(id);
        module.setBrowserBridge("bridges/browser.mjs"); module.setSsrBridge("bridges/ssr.mjs"); return module;
    }
    private static ReferenceModule serverModule(String id, String path) {
        var module = new ReferenceModule(); module.setId(id); module.setServerBridge(path); return module;
    }
    private static Map<String,String> files(Path directory) throws IOException {
        var result = new LinkedHashMap<String,String>();
        try (var paths = Files.walk(directory)) {
            for (Path file : paths.filter(Files::isRegularFile).sorted().toList())
                result.put(directory.relativize(file).toString(), Files.readString(file));
        }
        return result;
    }
}
