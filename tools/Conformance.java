import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Build once, verify provenance, run eight bounded shards, then merge Playwright blobs. */
public final class Conformance {
    private static final int SHARDS = 8;
    private static final Path MANIFEST = Path.of("target/conformance-build.tsv");
    private static final Path INPUTS = Path.of("target/conformance-inputs.tsv");
    private static final Path ARCHIVE = Path.of("target/conformance-build.zip");
    private static final Path BENCH = Path.of("tests/conformance");
    private static final List<String> ASSET_ROOTS = List.of("browser", "site", "jx", "jx-server", "jx-lazy",
            "reference-site", "reference-lazy", "reference-production", "jx-production", "lazy-host", "lazy-route", "generated-sources");
    private static final Set<String> METADATA = Set.of("format", "commit", "source", "inventory", "tools", "run",
            "node", "java", "os", "chrome", "lock", "versions", "packages");
    private static final Set<String> RECEIPT_METADATA = Set.of("format", "build", "run", "commit", "inventory",
            "source", "tools", "shard", "status", "blob");
    private static final Duration STEP_TIMEOUT = Duration.ofMinutes(20);

    record Asset(String path, String sha256) {}
    record Build(Map<String, String> metadata, List<Asset> assets) {
        Build { metadata = Map.copyOf(metadata); assets = List.copyOf(assets); }
        Path results() { return Path.of("target/conformance-results", metadata.get("run")); }
    }
    record Receipt(Map<String, String> metadata, Set<String> selected, Map<String, String> results) {
        Receipt { metadata = Map.copyOf(metadata); selected = Set.copyOf(selected); results = Map.copyOf(results); }
    }

    private Conformance() {}

    public static void main(String[] args) throws Exception {
        if (Arrays.equals(args, new String[]{"begin"})) begin();
        else if (Arrays.equals(args, new String[]{"seal"})) seal();
        else if (Arrays.equals(args, new String[]{"verify"})) verify(true);
        else if (args.length == 2 && args[0].equals("shard")) shard(Integer.parseInt(args[1]));
        else if (args.length >= 1 && args[0].equals("aggregate") && args.length <= 2) {
            require(args.length == 1 || args[1].equals("--qualify"), "Unknown aggregation option");
            aggregate(args.length == 2 || "1".equals(System.getenv("BENCH_REQUIRE_98")));
        } else if (Arrays.equals(args, new String[]{"local"}) || Arrays.equals(args, new String[]{"qualify"})) {
            for (int shard = 1; shard <= SHARDS; shard++) shard(shard);
            aggregate(args[0].equals("qualify") || "1".equals(System.getenv("BENCH_REQUIRE_98")));
        } else if (Arrays.equals(args, new String[]{"--check"})) check();
        else throw new IllegalArgumentException("Usage: java tools/Conformance.java begin | seal | verify | shard N | aggregate [--qualify] | local | qualify | --check");
    }

    private static String inputSnapshot(Map<String, String> identity) {
        return String.join("\n", identity.entrySet().stream().sorted(Map.Entry.comparingByKey())
                .map(entry -> entry.getKey() + "\t" + entry.getValue()).toList()) + "\n";
    }

    private static void begin() throws Exception {
        Files.createDirectories(INPUTS.getParent());
        Files.writeString(INPUTS, inputSnapshot(currentIdentity(true)));
        // A prior build cannot be reused while its replacement is being compiled.
        Files.deleteIfExists(MANIFEST);
        System.out.println("Recorded immutable build inputs before compilation");
    }

    private static void seal() throws Exception {
        var metadata = new TreeMap<>(currentIdentity(true));
        require(Files.exists(INPUTS) && Files.readString(INPUTS).equals(inputSnapshot(metadata)),
                "Build inputs changed or were not recorded before compilation; rerun java tools/Verify.java prepare");
        metadata.put("format", "jx-conformance-build-v1");
        metadata.put("run", UUID.randomUUID().toString());
        List<Asset> assets = assets();
        require(!assets.isEmpty(), "No built conformance assets");
        for (String required : List.of("site/application.js", "jx-server/server.cjs", "reference-site/server.cjs",
                "reference-lazy/site/host.js", "jx-lazy/site/host.js", "jx-production/application.js")) {
            require(Files.isRegularFile(BENCH.resolve("target").resolve(required)), "Missing build output " + required);
        }
        Files.createDirectories(MANIFEST.getParent());
        StringBuilder manifest = new StringBuilder();
        metadata.forEach((key, value) -> manifest.append("meta\t").append(key).append('\t').append(value).append('\n'));
        for (Asset asset : assets) manifest.append("asset\t").append(asset.path()).append('\t').append(asset.sha256()).append('\n');
        Files.writeString(MANIFEST, manifest);
        try (var zip = new ZipOutputStream(Files.newOutputStream(ARCHIVE))) {
            zip(zip, MANIFEST);
            for (Asset asset : assets) zip(zip, Path.of(asset.path()));
        }
        System.out.println("Sealed " + assets.size() + " artifacts for " + metadata.get("commit") + ", run " + metadata.get("run"));
    }

    private static void zip(ZipOutputStream zip, Path path) throws IOException {
        var entry = new ZipEntry(path.toString().replace('\\', '/'));
        entry.setTime(0);
        zip.putNextEntry(entry);
        Files.copy(path, zip);
        zip.closeEntry();
    }

    private static Build readBuild() throws Exception {
        Map<String, String> metadata = new TreeMap<>();
        List<Asset> assets = new ArrayList<>();
        Set<String> names = new HashSet<>();
        for (String line : Files.readAllLines(MANIFEST)) {
            String[] row = line.split("\t", -1);
            require(row.length == 3, "Malformed build manifest");
            if (row[0].equals("meta")) require(metadata.putIfAbsent(row[1], row[2]) == null, "Duplicate build metadata");
            else {
                require(row[0].equals("asset") && row[2].matches("[a-f0-9]{64}") && names.add(row[1]), "Invalid/duplicate artifact");
                Path path = Path.of(row[1]);
                require(!path.isAbsolute() && path.equals(path.normalize()) && path.startsWith(BENCH.resolve("target")), "Unsafe artifact path");
                require(ASSET_ROOTS.contains(path.getName(3).toString()), "Unknown artifact root");
                assets.add(new Asset(row[1], row[2]));
            }
        }
        require(metadata.keySet().equals(METADATA) && metadata.get("format").equals("jx-conformance-build-v1")
                && metadata.get("commit").matches("[a-f0-9]{40}")
                && metadata.get("run").matches("[a-f0-9-]{36}"), "Incomplete build metadata");
        return new Build(metadata, assets);
    }

    private static Build verify(boolean browser) throws Exception {
        Build build = readBuild();
        for (var entry : currentIdentity(browser).entrySet()) {
            require(entry.getValue().equals(build.metadata().get(entry.getKey())), "Stale build: " + entry.getKey() + " differs");
        }
        require(assets().equals(build.assets()), "Built artifact contents or file set differ from the sealed build");
        return build;
    }

    private static Map<String, String> currentIdentity(boolean browser) throws Exception {
        Map<String, String> result = new TreeMap<>();
        result.put("commit", output("git", "rev-parse", "HEAD"));
        result.put("source", sourceDigest());
        result.put("inventory", hash(BENCH.resolve("pair-inventory.tsv")));
        result.put("lock", hash(Path.of("package-lock.json")));
        result.put("versions", hash(Path.of("docs/evidence/versions.tsv")));
        List<String> packages = new ArrayList<>();
        for (String name : List.of("react", "react-dom", "react-devtools-core", "@playwright/test", "esbuild")) {
            String json = Files.readString(Path.of("node_modules", name, "package.json"));
            var version = java.util.regex.Pattern.compile("\"version\"\\s*:\\s*\"([^\"]+)\"").matcher(json);
            require(version.find(), "Installed package has no version: " + name);
            packages.add(name + "=" + version.group(1));
        }
        result.put("packages", String.join(",", packages));
        result.put("node", output("node", "--version"));
        result.put("java", System.getProperty("java.runtime.version") + " " + System.getProperty("java.vendor"));
        result.put("os", System.getProperty("os.name") + " " + System.getProperty("os.arch"));
        if (browser) {
            String chrome = System.getProperty("os.name").equals("Mac OS X")
                    ? "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome" : "google-chrome";
            result.put("chrome", output(chrome, "--version"));
            String tools = String.join("\n", List.of(result.get("node"), result.get("java"), result.get("os"),
                    result.get("chrome"), result.get("lock"), result.get("versions"), result.get("packages"),
                    // The inspector is injected at execution, so bind its actual bytes as well as its version.
                    hash(Path.of("node_modules/react-devtools-core/dist/backend.js"))));
            result.put("tools", digest(tools.getBytes(StandardCharsets.UTF_8)));
        }
        return result;
    }

    private static String sourceDigest() throws Exception {
        String files = output("git", "ls-files", "--cached", "--others", "--exclude-standard", "-z");
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        for (String name : new TreeSet<>(List.of(files.split("\0")))) {
            Path file = Path.of(name);
            require(!file.isAbsolute() && !name.contains("\n") && !name.contains("\t"), "Invalid source path");
            digest.update(name.getBytes(StandardCharsets.UTF_8));
            digest.update((byte) 0);
            String content = Files.isSymbolicLink(file) ? "link:" + Files.readSymbolicLink(file)
                    : Files.exists(file) ? hash(file) : "deleted";
            digest.update(content.getBytes(StandardCharsets.UTF_8));
            digest.update((byte) '\n');
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    private static List<Asset> assets() throws Exception {
        List<Path> files = new ArrayList<>();
        for (String root : ASSET_ROOTS) {
            Path path = BENCH.resolve("target").resolve(root);
            require(Files.isDirectory(path), "Missing compiled artifact directory " + path);
            try (var stream = Files.walk(path)) {
                for (Path file : stream.filter(Files::isRegularFile).toList()) {
                    require(!Files.isSymbolicLink(file), "Artifact must not be a symbolic link: " + file);
                    files.add(file);
                }
            }
        }
        files.sort(Comparator.comparing(Path::toString));
        List<Asset> result = new ArrayList<>();
        for (Path file : files) result.add(new Asset(file.toString().replace('\\', '/'), hash(file)));
        return List.copyOf(result);
    }

    private static Map<String, String> environment(Build build) throws Exception {
        Map<String, String> env = new LinkedHashMap<>();
        env.put("BENCH_BUILD", hash(MANIFEST));
        for (String name : List.of("run", "commit", "inventory", "source", "tools")) env.put("BENCH_" + name.toUpperCase(java.util.Locale.ROOT), build.metadata().get(name));
        return env;
    }

    private static void shard(int index) throws Exception {
        require(index >= 1 && index <= SHARDS, "Shard must be between 1 and 8");
        Build build = verify(true);
        Files.createDirectories(build.results());
        Path receipt = build.results().resolve("shard-" + index + ".tsv");
        Path blob = build.results().resolve("shard-" + index + ".zip");
        require(!Files.exists(receipt) && !Files.exists(blob), "Duplicate shard; seal a new run instead of overwriting results");
        Map<String, String> env = environment(build);
        env.put("BENCH_SHARD", index + "/" + SHARDS);
        env.put("BENCH_RECEIPT", receipt.toString());
        env.put("PLAYWRIGHT_BLOB_OUTPUT_FILE", blob.toString());
        run(env, "npx", "playwright", "test", "-c", "tests/conformance/playwright.config.js", "--workers=2", "--retries=0", "--shard=" + index + "/" + SHARDS);
        require(Files.isRegularFile(blob) && Files.isRegularFile(receipt), "Shard produced incomplete artifacts");
        Files.writeString(receipt, "blob\t" + hash(blob) + "\n", StandardOpenOption.APPEND);
        validateReceipt(readReceipt(receipt), build, hash(MANIFEST), index);
    }

    static Receipt readReceipt(Path path) throws Exception {
        Map<String, String> metadata = new TreeMap<>(), results = new TreeMap<>();
        Set<String> selected = new TreeSet<>();
        for (String line : Files.readAllLines(path)) {
            String[] row = line.split("\t", -1);
            if (row.length == 3 && row[0].equals("selected")) require(selected.add(row[1] + "\t" + row[2]), "Duplicate selected test");
            else if (row.length == 4 && row[0].equals("result")) {
                require(results.putIfAbsent(row[1] + "\t" + row[2], row[3]) == null, "Duplicate test result");
            } else require(row.length == 2 && metadata.putIfAbsent(row[0], row[1]) == null, "Invalid/duplicate shard metadata");
        }
        return new Receipt(metadata, selected, results);
    }

    static void validateReceipt(Receipt receipt, Build build, String buildHash, int index) {
        var meta = receipt.metadata();
        require(meta.keySet().equals(RECEIPT_METADATA), "Incomplete shard metadata");
        require(meta.get("format").equals("jx-conformance-shard-v1") && meta.get("build").equals(buildHash), "Stale/different shard build");
        for (String key : List.of("run", "commit", "inventory", "source", "tools")) {
            require(meta.get(key).equals(build.metadata().get(key)), "Mixed shard " + key);
        }
        require(meta.get("shard").equals(index + "/" + SHARDS) && meta.get("status").equals("passed"), "Missing, duplicate, failed or cancelled shard");
        require(meta.get("blob").matches("[a-f0-9]{64}"), "Missing blob digest");
        require(!receipt.selected().isEmpty() && receipt.selected().equals(receipt.results().keySet()), "Incomplete selected test results");
        require(receipt.results().values().stream().allMatch(value -> Set.of("passed", "skipped").contains(value)), "Failed test in shard");
    }

    static Map<String, String> validateSet(Build build, String buildHash, Path directory, Set<String> expected) throws Exception {
        Set<String> names = new TreeSet<>();
        for (int index = 1; index <= SHARDS; index++) { names.add("shard-" + index + ".tsv"); names.add("shard-" + index + ".zip"); }
        try (var files = Files.list(directory)) {
            require(files.map(path -> path.getFileName().toString()).collect(java.util.stream.Collectors.toSet()).equals(names), "Missing/extra/duplicate shard files");
        }
        Map<String, String> results = new TreeMap<>();
        for (int index = 1; index <= SHARDS; index++) {
            Receipt receipt = readReceipt(directory.resolve("shard-" + index + ".tsv"));
            validateReceipt(receipt, build, buildHash, index);
            require(hash(directory.resolve("shard-" + index + ".zip")).equals(receipt.metadata().get("blob")), "Stale or changed blob");
            for (var entry : receipt.results().entrySet()) require(results.putIfAbsent(entry.getKey(), entry.getValue()) == null, "A test occurs in multiple shards: " + entry.getKey());
        }
        require(results.keySet().equals(expected), "Shard union does not match the independently collected complete suite");
        return Map.copyOf(results);
    }

    private static void aggregate(boolean qualify) throws Exception {
        Build build = verify(false);
        Path merge = Path.of("target/conformance-merge", build.metadata().get("run"));
        Files.createDirectories(merge);
        Path discovery = merge.resolve("discovery-" + UUID.randomUUID() + ".tsv");
        Map<String, String> env = environment(build);
        env.put("BENCH_RECEIPT", discovery.toString());
        env.put("BENCH_DISCOVER_ONLY", "1");
        run(env, "npx", "playwright", "test", "-c", "tests/conformance/playwright.config.js", "--list", "--reporter=./tests/conformance/shard-report.js");
        Set<String> expected = new TreeSet<>();
        for (String line : Files.readAllLines(discovery)) {
            require(line.startsWith("selected\t") && expected.add(line.substring(9)), "Invalid discovered test");
        }
        Map<String, String> results = validateSet(build, hash(MANIFEST), build.results(), expected);
        Path blobs = Files.createTempDirectory(merge, "blobs-");
        for (int index = 1; index <= SHARDS; index++) Files.copy(build.results().resolve("shard-" + index + ".zip"), blobs.resolve("shard-" + index + ".zip"));
        Path outcomes = merge.resolve("expected.tsv");
        Files.writeString(outcomes, String.join("\n", results.entrySet().stream().sorted(Map.Entry.comparingByKey())
                .map(entry -> entry.getKey() + "\t" + entry.getValue()).toList()) + "\n");
        env.remove("BENCH_DISCOVER_ONLY");
        env.remove("BENCH_RECEIPT");
        env.put("BENCH_REQUIRE_COMPLETE", "1");
        env.put("BENCH_EXPECTED_RESULTS", outcomes.toString());
        Path verdict = merge.resolve("verdict-" + UUID.randomUUID() + ".tsv");
        env.put("BENCH_VERDICT", verdict.toString());
        if (qualify) env.put("BENCH_REQUIRE_98", "1");
        run(env, "npx", "playwright", "merge-reports", "--config=tests/conformance/merge.config.js", blobs.toString());
        validateVerdict(verdict, build, hash(MANIFEST));
        System.out.println("PASS: eight coherent shards; " + results.size() + " test outcomes on " + build.metadata().get("commit"));
    }

    static void validateVerdict(Path verdict, Build build, String buildHash) throws Exception {
        require(Files.isRegularFile(verdict), "Merged reporter produced no verdict");
        Map<String, String> values = new TreeMap<>();
        for (String line : Files.readAllLines(verdict)) {
            String[] row = line.split("\t", -1);
            require(row.length == 2 && values.putIfAbsent(row[0], row[1]) == null, "Invalid merged verdict");
        }
        require(values.keySet().equals(Set.of("format", "run", "build", "status"))
                && values.get("format").equals("jx-conformance-verdict-v1")
                && values.get("run").equals(build.metadata().get("run")) && values.get("build").equals(buildHash), "Stale merged verdict");
        require(values.get("status").equals("passed"), "Merged reporter rejected the evidence");
    }

    private static void check() throws Exception {
        ConformanceChecks.run();
    }

    private static void run(Map<String, String> env, String... command) throws Exception {
        System.out.println("conformance: " + String.join(" ", command));
        ProcessBuilder builder = new ProcessBuilder(command).inheritIO();
        // Parent filters/bypass flags must not turn a required campaign into a partial one.
        for (String key : List.of("BENCH_SHARD", "BENCH_DISCOVER_ONLY", "BENCH_REQUIRE_COMPLETE", "BENCH_REQUIRE_98",
                "BENCH_NO_COMPARE", "BENCH_EXPECTED_RESULTS", "BENCH_VERDICT", "PLAYWRIGHT_BLOB_OUTPUT_FILE")) builder.environment().remove(key);
        builder.environment().putAll(env);
        Process process = builder.start();
        try {
            require(process.waitFor(STEP_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS), "Conformance command timed out");
            require(process.exitValue() == 0, "Conformance command failed: " + String.join(" ", command));
        } finally {
            if (process.isAlive()) { process.descendants().forEach(ProcessHandle::destroyForcibly); process.destroyForcibly(); }
        }
    }

    private static String output(String... command) throws Exception {
        Path log = Files.createTempFile("jx-conformance-command-", ".txt");
        Process process = new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.INHERIT).redirectOutput(log.toFile()).start();
        try {
            process.getOutputStream().close();
            require(process.waitFor(30, TimeUnit.SECONDS) && process.exitValue() == 0, "Could not inspect " + String.join(" ", command));
            return Files.readString(log).strip();
        } finally {
            if (process.isAlive()) { process.descendants().forEach(ProcessHandle::destroyForcibly); process.destroyForcibly(); }
            Files.deleteIfExists(log);
        }
    }

    static String hash(Path path) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (var stream = Files.newInputStream(path)) {
            byte[] buffer = new byte[64 * 1024];
            for (int count; (count = stream.read(buffer)) != -1;) digest.update(buffer, 0, count);
        }
        return HexFormat.of().formatHex(digest.digest());
    }
    private static String digest(byte[] bytes) throws Exception { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)); }
    static void require(boolean condition, String message) { if (!condition) throw new IllegalStateException(message); }
}
