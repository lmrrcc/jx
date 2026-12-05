import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** Scoped mutations of evidence accounting, with passing baseline and restored checks. */
public final class MutateInteractionEvidence {
    record Mutant(String id, String file, String before, String after, List<String> command) {}
    private static final List<String> REPORT = List.of("node", "--test", "tests/conformance/interaction-report.test.js", "tests/conformance/report.test.js");
    private static final List<String> AGGREGATE = List.of("java", "tools/Conformance.java", "--check");
    private static final List<String> INVENTORY = List.of("java", "tools/GenerateInteractions.java", "--check");
    private static final List<String> MUTATION_RUNNER = List.of("java", "tools/MutateBench.java", "--check");
    private static final List<Mutant> MUTANTS = List.of(
        new Mutant("one-witness-instead-of-all", "tests/conformance/interaction-report.js",
            "witnesses.some(witness => PROJECTS.some(project => witness.results[project] === undefined))",
            "witnesses.every(witness => PROJECTS.some(project => witness.results[project] === undefined))", REPORT),
        new Mutant("marker-without-assertion", "tests/conformance/interaction-report.js",
            "const assertions = assertionEvidence(result.steps);",
            "const assertions = new Map([...markers].map(id => [id, true]));", REPORT),
        new Mutant("credit-after-case-failure", "tests/conformance/interaction-report.js",
            "result.status === 'passed'", "(result.status === 'passed' || result.status === 'failed')", REPORT),
        new Mutant("missing-required-mode", "tests/conformance/interaction-report.js",
            "pair.required.some(mode => !witnesses.some(witness => witness.applies.has(mode)))", "false", REPORT),
        new Mutant("mixed-shard-provenance", "tools/Conformance.java",
            "require(meta.get(key).equals(build.metadata().get(key)), \"Mixed shard \" + key);",
            "require(true, \"Mixed shard \" + key);", AGGREGATE),
        new Mutant("replaced-frozen-baseline", "tools/GenerateInteractions.java",
            "expected.matches(\"[a-f0-9]{64}\") && expected.equals(digest(Files.readString(root.resolve(FEATURES))))",
            "true", INVENTORY),
        new Mutant("ignored-merge-verdict", "tools/Conformance.java",
            "require(values.get(\"status\").equals(\"passed\"), \"Merged reporter rejected the evidence\");",
            "require(true, \"Merged reporter rejected the evidence\");", AGGREGATE),
        new Mutant("test-deadline-counted-as-kill", "tools/MutateBench.java",
            "|| Pattern.compile(\"Test timeout of \\\\d+ms exceeded\").matcher(log).find()", "|| false", MUTATION_RUNNER));

    private MutateInteractionEvidence() {}

    public static void main(String[] args) throws Exception {
        if (args.length != 0) throw new IllegalArgumentException("Usage: java tools/MutateInteractionEvidence.java");
        Path scratch = Files.createTempDirectory("jx-evidence-mutations-");
        try {
            List<String> files = new ArrayList<>(List.of("package.json", "tools/Conformance.java", "tools/ConformanceChecks.java",
                    "tools/GenerateInteractions.java", "tools/InteractionInventoryChecks.java", "tools/MutateBench.java",
                    "tools/Verify.java"));
            for (String file : List.of("interaction-report.js", "interaction-report.test.js", "report.js", "report.test.js",
                    "baseline-features.tsv", "baseline-features.sha256", "pair-assessments.tsv", "pair-inventory.tsv", "interactions.tsv")) {
                files.add("tests/conformance/" + file);
            }
            for (String name : files) {
                Path target = scratch.resolve(name);
                Files.createDirectories(target.getParent());
                Files.copy(Path.of(name), target, StandardCopyOption.COPY_ATTRIBUTES);
            }
            var commands = new LinkedHashSet<List<String>>();
            MUTANTS.forEach(mutant -> commands.add(mutant.command()));
            for (List<String> command : commands) requirePassingCheck(scratch, command, "Unmutated evidence checks failed");
            StringBuilder results = new StringBuilder("mutant\tresult\tassertion-suite\tsource-sha256\n");
            for (Mutant mutant : MUTANTS) {
                Path file = scratch.resolve(mutant.file());
                String original = Files.readString(file);
                require(original.indexOf(mutant.before()) >= 0 && original.indexOf(mutant.before()) == original.lastIndexOf(mutant.before()),
                        "Stale or ambiguous mutant " + mutant.id());
                Files.writeString(file, original.replace(mutant.before(), mutant.after()));
                try {
                    int exit = run(scratch, mutant.command());
                    String log = Files.readString(scratch.resolve("check.log"));
                    require(exit == 1 && (log.contains("ERR_ASSERTION") || log.contains("AssertionError:"))
                                    && !log.contains("SyntaxError") && !log.contains("error: cannot find symbol")
                                    && !log.contains("error: ';' expected"),
                            "Mutant survived or was unusable: " + mutant.id() + "\n" + log);
                    results.append(mutant.id()).append("\tkilled\t").append(String.join(" ", mutant.command()))
                            .append('\t').append(Conformance.hash(Path.of(mutant.file()))).append('\n');
                } finally {
                    Files.writeString(file, original);
                }
                requirePassingCheck(scratch, mutant.command(), "Restored check failed after " + mutant.id());
                System.out.println("PASS: " + mutant.id() + " killed by assertions; restored check passes");
            }
            Files.createDirectories(Path.of("target"));
            Files.writeString(Path.of("target/interaction-evidence-mutations.tsv"), results);
            System.out.println("PASS: " + MUTANTS.size() + " killed, 0 survived, 0 unusable evidence mutations");
        } finally {
            try (var paths = Files.walk(scratch)) {
                for (Path file : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(file);
            }
        }
    }

    private static void requirePassingCheck(Path scratch, List<String> command, String failure) throws Exception {
        int exit = run(scratch, command);
        if (exit == 0) return;
        String log = Files.readString(scratch.resolve("check.log"));
        int limit = 32_768;
        String excerpt = log.length() <= limit ? log : "[earlier output omitted]\n" + log.substring(log.length() - limit);
        throw new IllegalStateException(failure + " (exit " + exit + "): " + String.join(" ", command) + "\n" + excerpt);
    }

    private static int run(Path scratch, List<String> command) throws Exception {
        ProcessBuilder builder = new ProcessBuilder(command).directory(scratch.toFile()).redirectErrorStream(true)
                .redirectOutput(scratch.resolve("check.log").toFile());
        for (String name : List.of("BENCH_UPDATE", "BENCH_NO_COMPARE", "BENCH_REQUIRE_COMPLETE", "BENCH_REQUIRE_98", "BENCH_EXPECTED_RESULTS", "BENCH_VERDICT")) builder.environment().remove(name);
        Process process = builder.start();
        try {
            process.getOutputStream().close();
            require(process.waitFor(30, TimeUnit.SECONDS), "Mutation check timed out; this is not a kill");
            return process.exitValue();
        } finally {
            if (process.isAlive()) { process.descendants().forEach(ProcessHandle::destroyForcibly); process.destroyForcibly(); }
        }
    }
    private static void require(boolean condition, String message) { if (!condition) throw new IllegalStateException(message); }
}
