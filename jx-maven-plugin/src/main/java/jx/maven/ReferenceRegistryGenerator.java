package jx.maven;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import jx.compiler.references.ReferenceArchives;
import jx.compiler.references.ReferenceDescriptor;
import jx.compiler.references.ReferenceIndex;
import jx.compiler.references.ReferenceScanner;

/** Generates framework bridge modules from checked metadata and owned build paths. */
final class ReferenceRegistryGenerator {
    Path generate(String build, Path projectRoot, Path directory, List<ReferenceModule> configured,
            List<ReferenceArchives.Loaded> sources) throws IOException {
        ReferenceDescriptor.logical(build, "build");
        Path root = projectRoot.toRealPath();
        Path ancestor = directory.toAbsolutePath().normalize();
        while (!Files.exists(ancestor)) ancestor = ancestor.getParent();
        if (!ancestor.toRealPath().startsWith(root)) throw new IOException("Reference output must be owned by the project root");
        Files.createDirectories(directory); Path output = directory.toRealPath();
        if (!output.startsWith(root)) throw new IOException("Reference output must be owned by the project root");
        if (sources.size() > 256 || configured.size() > 128) throw new IOException("Reference registry exceeds source/module bounds");
        var index = new ReferenceIndex(sources.stream().flatMap(source -> source.index().entries().stream()).toList());
        Map<String,ReferenceModule> modules = new TreeMap<>();
        for (var module : configured) {
            ReferenceDescriptor.logical(module.getId(), "module");
            if (modules.putIfAbsent(module.getId(), module) != null) throw new IOException("Duplicate logical module binding");
        }
        Set<String> used = index.entries().stream().map(ReferenceDescriptor::module).collect(Collectors.toSet());
        if (!modules.keySet().equals(used)) throw new IOException("Reference module bindings must exactly match advertised modules");
        Map<String,byte[]> files = new TreeMap<>();
        List<ReferenceArchives.Input> inputs = new ArrayList<>(sources.stream().flatMap(source -> source.inputs().stream()).toList());
        List<String> clients = new ArrayList<>(), servers = new ArrayList<>(), ssr = new ArrayList<>();
        for (var binding : modules.entrySet()) {
            var entries = index.entries().stream().filter(entry -> entry.module().equals(binding.getKey())).toList();
            boolean client = entries.getFirst().kind().client();
            if (entries.stream().anyMatch(entry -> entry.kind().client() != client))
                throw new IOException("A logical module cannot mix client and server exports");
            var module = binding.getValue();
            if (client) {
                if (module.getServerBridge() != null) throw new IOException("Client module has a server bridge");
                String browser = "client/" + binding.getKey() + ".mjs", server = "ssr/" + binding.getKey() + ".mjs";
                boolean bootstrap = module.getBrowserEntry() != null || module.getSsrEntry() != null;
                if (bootstrap) {
                    if (module.getBrowserBridge() != null || module.getSsrBridge() != null ||
                            entries.stream().anyMatch(entry -> entry.kind() != ReferenceDescriptor.Kind.CLIENT_PROPS))
                        throw new IOException("Generated client bootstrap requires only shared props contracts and compiled entries");
                    files.put(browser, bytes(clientBootstrap(entries, relative(output.resolve(browser), owned(root, module.getBrowserEntry(), inputs, 16 * 1024 * 1024)), true)));
                    files.put(server, bytes(clientBootstrap(entries, relative(output.resolve(server), owned(root, module.getSsrEntry(), inputs, 16 * 1024 * 1024)), false)));
                } else {
                    if (entries.stream().anyMatch(entry -> entry.kind() == ReferenceDescriptor.Kind.CLIENT_PROPS))
                        throw new IOException("Shared client props require generated bootstrap entries");
                    files.put(browser, bytes(clientBridge(entries, relative(output.resolve(browser), owned(root, module.getBrowserBridge(), inputs)), true)));
                    files.put(server, bytes(clientBridge(entries, relative(output.resolve(server), owned(root, module.getSsrBridge(), inputs)), false)));
                }
                clients.add(binding.getKey()); ssr.add(binding.getKey());
            } else {
                if (module.getBrowserBridge() != null || module.getSsrBridge() != null || module.getBrowserEntry() != null || module.getSsrEntry() != null) throw new IOException("Server module has a client/SSR bridge");
                String name = "server/" + binding.getKey() + ".mjs";
                files.put(name, bytes(serverBridge(entries, relative(output.resolve(name), owned(root, module.getServerBridge(), inputs)))));
                servers.add(binding.getKey());
            }
        }
        String entries = index.entries().stream().map(ReferenceRegistryGenerator::entryJson).collect(Collectors.joining(","));
        String provenance = sources.stream().sorted(Comparator.comparing(ReferenceArchives.Loaded::artifact)).map(source ->
                "{\"artifact\":" + json(source.artifact()) + ",\"descriptorSha256\":" + json(source.descriptorHash()) + "}").collect(Collectors.joining(","));
        String payload = "{\"format\":\"jx-reference-manifest-v1\",\"build\":" + json(build) + ",\"entries\":[" + entries + "],\"provenance\":[" + provenance + "]}";
        String digest = ReferenceScanner.hash(bytes(payload));
        files.put("manifest.json", bytes("{\"sha256\":" + json(digest) + ",\"payload\":" + payload + "}\n"));
        files.put("public.mjs", bytes("// Generated public codec identities; no server imports.\nexport const manifest = Object.freeze(" + payload + ");\n"));
        Map<Path,ReferenceArchives.Input> unique = new TreeMap<>();
        for (var input : inputs) {
            var previous = unique.putIfAbsent(input.path(), input);
            if (previous != null && !previous.equals(input)) throw new IOException("Reference inputs changed during generation");
        }
        if (unique.size() > 4096) throw new IOException("Too many registry inputs");
        Map<Path,ReferenceArchives.ClassDirectory> directories = new TreeMap<>();
        for (var source : sources) for (var input : source.directories()) {
            var previous = directories.putIfAbsent(input.path(), input);
            if (previous != null && !previous.equals(input)) throw new IOException("Reference class directory changed during generation");
        }
        if (directories.size() > 256) throw new IOException("Too many reference class directories");
        String ledger = unique.values().stream().map(input -> "{\"path\":" + json(input.path().toString()) + ",\"bytes\":" + input.bytes() + ",\"sha256\":" + json(input.sha256()) + "}").collect(Collectors.joining(","));
        String classDirectories = directories.values().stream().map(input -> "{\"path\":" + json(input.path().toString()) + ",\"classes\":" + input.classes() + ",\"bytes\":" + input.bytes() + ",\"sha256\":" + json(input.sha256()) + "}").collect(Collectors.joining(","));
        byte[] inputBytes = bytes("{\"files\":[" + ledger + "],\"directories\":[" + classDirectories + "]}\n");
        files.put("inputs.json", inputBytes);
        files.put("server-modules.cjs", bytes(moduleIds(servers, "server")));
        files.put("ssr-modules.cjs", bytes(moduleIds(ssr, "ssr")));
        files.put("config.cjs", bytes(config(digest, ReferenceScanner.hash(inputBytes), clients, servers)));
        writeAll(output, files);
        return output.resolve("manifest.json");
    }
    private static String clientBridge(List<ReferenceDescriptor> entries, String bridge, boolean browser) {
        StringBuilder code = new StringBuilder(browser ? "'use client';\n" : "// Generated normal-React SSR exports.\n");
        code.append("import {runtime} from ").append(json(bridge)).append(";\n");
        for (int i = 0; i < entries.size(); i++) {
            var entry = entries.get(i);
            code.append("if (typeof runtime[").append(json(entry.exportName())).append("] !== 'function') throw new TypeError('Missing declared client component');\nconst __jxRef")
                    .append(i).append(" = runtime[").append(json(entry.exportName())).append("];\nexport {__jxRef")
                    .append(i).append(" as ").append(entry.exportName()).append("};\n");
        }
        return code.toString();
    }
    private static String clientBootstrap(List<ReferenceDescriptor> entries, String entrypoint, boolean browser) {
        StringBuilder code = new StringBuilder(browser ? "'use client';\n" : "// Generated normal-React SSR bootstrap.\n");
        code.append("import {clientReferences as __jxBootstrap} from ").append(json(entrypoint)).append(";\n")
                .append("const __jxModule = __jxBootstrap();\nif (!__jxModule || !__jxModule.byId || typeof __jxModule.describe !== 'function') throw new TypeError('Invalid client reference bootstrap');\n")
                .append("const __jxIds = ").append(jsonArray(entries.stream().map(ReferenceDescriptor::id).toList())).append(";\n")
                .append("if (Reflect.ownKeys(__jxModule.byId).length !== __jxIds.length || __jxIds.some(id => !Object.hasOwn(__jxModule.byId, id))) throw new TypeError('Client bootstrap differs from manifest');\n");
        for (int i = 0; i < entries.size(); i++) {
            var entry = entries.get(i);
            code.append("const __jxRef").append(i).append(" = __jxModule.byId[").append(json(entry.id())).append("];\n")
                    .append("const __jxMeta").append(i).append(" = typeof __jxRef").append(i).append(" === 'function' ? __jxModule.describe(__jxRef").append(i).append(") : null;\n")
                    .append("if (!__jxMeta").append(i).append(" || __jxMeta").append(i).append(".id !== ").append(json(entry.id()))
                    .append(" || __jxMeta").append(i).append(".schema !== ").append(json(entry.inputSchema())).append(") throw new TypeError('Runtime client contract differs from generated registry');\n")
                    .append("export {__jxRef").append(i).append(" as ").append(entry.exportName()).append("};\n");
        }
        return code.toString();
    }
    private static String serverBridge(List<ReferenceDescriptor> entries, String bridge) {
        StringBuilder code = new StringBuilder("import {runtime, describe} from " + json(bridge) + ";\n");
        code.append("function checked(name, kind, id, input, output) {\n const fn = runtime[name]; if (typeof fn !== 'function' || typeof describe !== 'function') throw new TypeError('Missing declared server export');\n")
                .append(" const actual = describe(fn); if (!actual || actual.kind !== kind || actual.id !== id || actual.input !== input || actual.output !== output) throw new TypeError('Runtime server contract differs from generated registry'); return fn;\n}\n");
        for (int i = 0; i < entries.size(); i++) {
            var entry = entries.get(i);
            code.append("const __jxRef").append(i).append(" = checked(").append(json(entry.exportName())).append(",")
                    .append(json(entry.kind().name())).append(",").append(json(entry.id())).append(",").append(json(entry.inputSchema())).append(",").append(json(entry.outputSchema())).append(");\nexport {__jxRef")
                    .append(i).append(" as ").append(entry.exportName()).append("};\n");
        }
        return code.toString();
    }
    private static String moduleIds(List<String> modules, String role) {
        StringBuilder code = new StringBuilder("// Generated literal webpack registry. No request chooses an import.\n");
        for (int i = 0; i < modules.size(); i++) code.append("const module").append(i).append(" = require(").append(json("./" + role + "/" + modules.get(i) + ".mjs")).append(");\n");
        code.append("module.exports = Object.freeze({ids: Object.freeze({");
        code.append(modules.stream().map(module -> json(module) + ": require.resolveWeak(" + json("./" + role + "/" + module + ".mjs") + ")").collect(Collectors.joining(",")));
        code.append("}), exports: Object.freeze({");
        for (int i = 0; i < modules.size(); i++) { if (i != 0) code.append(','); code.append(json(modules.get(i))).append(":module").append(i); }
        return code.append("})});\n").toString();
    }
    private static String config(String digest, String inputDigest, List<String> clients, List<String> servers) {
        return """
                // Build-only input validation. Runtime bundles do not import this file.
                const fs = require('node:fs'), path = require('node:path'), crypto = require('node:crypto');
                function readBounded(file, limit) {
                  const fd = fs.openSync(file, 'r'), chunks = []; let total = 0;
                  try {
                    for (;;) {
                      const chunk = Buffer.alloc(Math.min(65536, limit + 1 - total));
                      const count = fs.readSync(fd, chunk, 0, chunk.length, null); if (count === 0) return Buffer.concat(chunks, total);
                      total += count; if (total > limit) throw new Error('Reference input exceeds size bound'); chunks.push(chunk.subarray(0, count));
                    }
                  } finally { fs.closeSync(fd); }
                }
                const envelope = JSON.parse(readBounded(path.join(__dirname, 'manifest.json'), 1048576).toString('utf8'));
                const hash = value => crypto.createHash('sha256').update(value).digest('hex');
                function directoryDigest(root) {
                  const files = []; let total = 0, visited = 0;
                  function walk(folder) {
                    for (const name of fs.readdirSync(folder)) {
                      if (++visited > 65536) throw new Error('Too many reference directory entries');
                      const file = path.join(folder, name), stat = fs.lstatSync(file);
                      if (stat.isDirectory()) walk(file);
                      else if (name.endsWith('.class')) {
                        if (!stat.isFile() || stat.isSymbolicLink() || files.length >= 16384 || stat.size > 1048576) throw new Error('Invalid reference class input');
                        total += stat.size; if (total > 67108864) throw new Error('Reference classes exceed size bound');
                        files.push(file);
                      }
                    }
                  }
                  walk(root); files.sort(); const digest = crypto.createHash('sha256');
                  for (const file of files) {
                    const name = Buffer.from(path.relative(root, file).split(path.sep).join('/')), bytes = readBounded(file, 1048576);
                    const length = Buffer.alloc(4), size = Buffer.alloc(8); length.writeUInt32BE(name.length); size.writeBigUInt64BE(BigInt(bytes.length));
                    digest.update(length); digest.update(name); digest.update(size); digest.update(bytes);
                  }
                  return {classes: files.length, bytes: total, sha256: digest.digest('hex')};
                }
                function verify() {
                  if (envelope.payload?.format !== 'jx-reference-manifest-v1' || envelope.sha256 !== EXPECTED || hash(JSON.stringify(envelope.payload)) !== EXPECTED) throw new Error('Stale reference manifest');
                  const file = path.join(__dirname, 'inputs.json'); if (fs.statSync(file).size > 1048576) throw new Error('Oversized reference input ledger');
                  const ledger = readBounded(file, 1048576); if (hash(ledger) !== INPUT_DIGEST) throw new Error('Stale reference input ledger');
                  const inputs = JSON.parse(ledger.toString('utf8')); if (!Array.isArray(inputs.files) || inputs.files.length > 4096 || !Array.isArray(inputs.directories) || inputs.directories.length > 256) throw new Error('Invalid reference input ledger');
                  for (const input of inputs.files) {
                    if (typeof input.path !== 'string' || !path.isAbsolute(input.path) || !Number.isInteger(input.bytes) || input.bytes < 0 || input.bytes > 67108864 || !/^[0-9a-f]{64}$/.test(input.sha256)) throw new Error('Invalid reference input');
                    const stat = fs.statSync(input.path); if (!stat.isFile() || stat.size !== input.bytes || hash(readBounded(input.path, 67108864)) !== input.sha256) throw new Error('Stale reference input; rebuild Maven producer and consumer');
                  }
                  for (const input of inputs.directories) {
                    if (typeof input.path !== 'string' || !path.isAbsolute(input.path) || !Number.isInteger(input.classes) || input.classes < 0 || input.classes > 16384 || !Number.isInteger(input.bytes) || input.bytes < 0 || input.bytes > 67108864 || !/^[0-9a-f]{64}$/.test(input.sha256)) throw new Error('Invalid reference directory input');
                    const actual = directoryDigest(input.path);
                    if (actual.classes !== input.classes || actual.bytes !== input.bytes || actual.sha256 !== input.sha256) throw new Error('Stale reference class directory; rebuild Maven producer and consumer');
                  }
                  return envelope.payload;
                }
                module.exports = Object.freeze({verify, manifest: envelope.payload,
                  clientModules: CLIENTS.map(id => ({id, file: path.join(__dirname, 'client', id + '.mjs')})),
                  serverModules: SERVERS.map(id => ({id, file: path.join(__dirname, 'server', id + '.mjs')}))});
                """.replace("EXPECTED", json(digest)).replace("INPUT_DIGEST", json(inputDigest)).replace("CLIENTS", jsonArray(clients)).replace("SERVERS", jsonArray(servers));
    }
    private static Path owned(Path root, String relative, List<ReferenceArchives.Input> inputs) throws IOException {
        return owned(root, relative, inputs, 1024 * 1024);
    }
    private static Path owned(Path root, String relative, List<ReferenceArchives.Input> inputs, long maximum) throws IOException {
        if (relative == null || !relative.matches("[A-Za-z0-9_./-]+") || relative.startsWith("/")) throw new IOException("Expected portable canonical project-relative bridge path");
        Path path = Path.of(relative);
        if (path.isAbsolute() || !path.normalize().equals(path) || path.startsWith("..") ||
                !path.toString().replace(java.io.File.separatorChar, '/').equals(relative)) throw new IOException("Noncanonical bridge path");
        Path file = root.resolve(path).toRealPath();
        if (!file.startsWith(root) || !file.equals(root.resolve(path)) || !Files.isRegularFile(file) || Files.size(file) > maximum) throw new IOException("Unowned or oversized reference bridge/entry");
        byte[] bytes = Files.readAllBytes(file); inputs.add(new ReferenceArchives.Input(file, bytes.length, ReferenceScanner.hash(bytes)));
        return file;
    }
    private static String relative(Path generated, Path bridge) {
        String path = generated.getParent().relativize(bridge).toString().replace('\\', '/');
        return path.startsWith(".") ? path : "./" + path;
    }
    private static String entryJson(ReferenceDescriptor entry) {
        return "{\"kind\":" + json(entry.kind().name()) + ",\"module\":" + json(entry.module()) + ",\"exportName\":" + json(entry.exportName()) +
                ",\"id\":" + json(entry.id()) + ",\"input\":" + json(entry.inputSchema()) + ",\"output\":" + json(entry.outputSchema()) +
                ",\"owner\":" + json(entry.owner()) + ",\"member\":" + json(entry.member()) + ",\"signature\":" + json(entry.signature()) + ",\"classSha256\":" + json(entry.classHash()) + "}";
    }
    private static String jsonArray(List<String> values) { return values.stream().map(ReferenceRegistryGenerator::json).collect(Collectors.joining(",", "[", "]")); }
    private static String json(String value) {
        StringBuilder escaped = new StringBuilder("\"");
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> escaped.append("\\\""); case '\\' -> escaped.append("\\\\");
                case '\b' -> escaped.append("\\b"); case '\f' -> escaped.append("\\f"); case '\n' -> escaped.append("\\n");
                case '\r' -> escaped.append("\\r"); case '\t' -> escaped.append("\\t");
                default -> { if (c < 32) escaped.append(String.format("\\u%04x", (int)c)); else escaped.append(c); }
            }
        }
        return escaped.append('"').toString();
    }
    private static byte[] bytes(String value) { return value.getBytes(StandardCharsets.UTF_8); }
    private static void writeAll(Path output, Map<String,byte[]> files) throws IOException {
        Path ownership = output.resolve("outputs.txt");
        if (Files.isSymbolicLink(ownership) || Files.exists(ownership) && Files.size(ownership) > 65536) throw new IOException("Invalid reference output ownership");
        List<String> previous = Files.exists(ownership) ? Files.readAllLines(ownership) : List.of("jx-reference-outputs-v1");
        if (previous.isEmpty() || !previous.getFirst().equals("jx-reference-outputs-v1") || previous.size() > 1024) throw new IOException("Unknown reference output ownership");
        for (String name : previous.subList(1, previous.size())) {
            Path path = safeOutput(output, name);
            if (!files.containsKey(name)) Files.deleteIfExists(path);
        }
        for (var file : files.entrySet()) {
            if (file.getValue().length > 1024 * 1024) throw new IOException("Generated reference file exceeds one MiB");
            writeOwned(safeOutput(output, file.getKey()), file.getValue());
        }
        writeOwned(ownership, bytes("jx-reference-outputs-v1\n" + String.join("\n", files.keySet()) + "\n"));
    }
    private static Path safeOutput(Path output, String name) throws IOException {
        if (!name.matches("(?:client/|server/|ssr/)?[a-z][a-z0-9.-]*\\.(?:mjs|cjs|json)")) throw new IOException("Invalid reference owned output");
        Path path = output.resolve(name); Files.createDirectories(path.getParent());
        if (!path.getParent().toRealPath().startsWith(output) || Files.isSymbolicLink(path)) throw new IOException("Reference output escapes its owner");
        return path;
    }
    static void writeOwned(Path path, byte[] bytes) throws IOException {
        Files.createDirectories(path.getParent());
        if (Files.isSymbolicLink(path)) throw new IOException("Cannot replace linked reference output");
        if (Files.exists(path) && Files.size(path) == bytes.length && java.util.Arrays.equals(Files.readAllBytes(path), bytes)) return;
        Path temporary = Files.createTempFile(path.getParent(), "jx-reference-", ".tmp");
        try {
            Files.write(temporary, bytes);
            try { Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
            catch (AtomicMoveNotSupportedException error) { Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING); }
        } finally { Files.deleteIfExists(temporary); }
    }
}
