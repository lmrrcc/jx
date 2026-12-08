import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Measures whether the conformance bench detects defects. Each mutant in
 * {@code tests/conformance/mutants.tsv} is one deliberate change to JX. The tool
 * applies it in a scratch copy of the repository, rebuilds, and runs the JX side of
 * the bench: a failing bench kills the mutant, a passing bench means a case is missing.
 *
 * <p>The working tree and its Maven repository are never modified. The run takes
 * a build and all applicable JX rendering modes per mutant. With {@code --only},
 * optional {@code --cases} limits mutated runs to named cases while retaining
 * each baseline mode; both baseline and restoration always run the complete bench.
 * Run it without concurrent builds or browser suites to avoid resource contention
 * and timeouts.
 */
public final class MutateBench {
    private static final String MUTANTS = "tests/conformance/mutants.tsv";
    private static final String RESULTS = "docs/evidence/mutation-results.tsv";
    private static final List<String> MODULES = List.of("jx-core", "jx-react", "jx-compiler", "jx-maven-plugin",
            "tests/conformance");
    private static final Pattern FAILED_CASE = Pattern.compile("(?m)^\\s+\\d+\\) \\[jx(?:-hydrate|-static|-lazy)?\\] › \\S+ › ([a-z0-9-]+): ");
    private static final long STEP_TIMEOUT_MINUTES = 6;
    private static final long MUTANT_TEST_TIMEOUT_MILLIS = 20_000;
    private static final int MAX_PROGRESS_BYTES = 4 * 1024 * 1024;

    private record Mutant(String id, String file, String find, String replace, String change) {}

    private record Outcome(Mutant mutant, String result, String detail) {}

    private record BenchAssessment(String result, String detail) {}
    private enum StepResult { PASSED, FAILED, TIMED_OUT, ABORTED }
    private record BenchRun(StepResult result, Set<String> declarations) {
        BenchRun { declarations = Set.copyOf(declarations); }
    }

    /** An append-only native test lifecycle, independent of arbitrary console output. */
    private static final class BenchProgress {
        private final long started, idleNanos;
        private final Set<String> expected;
        private long advanced, budgetNanos = Long.MAX_VALUE, timeoutMillis;
        private String previous = "";
        private final Set<String> selected = new TreeSet<>(), completed = new TreeSet<>();
        private int workers, count;
        private boolean ready;

        BenchProgress(java.time.Duration idle, long now) {
            this(idle, now, null);
        }

        BenchProgress(java.time.Duration idle, long now, Set<String> expected) {
            started = advanced = now;
            idleNanos = idle.toNanos();
            this.expected = expected == null ? null : Set.copyOf(expected);
            require(idleNanos > 0, "Invalid inactivity limit");
        }

        void observe(String text, long now) {
            require(text.length() <= MAX_PROGRESS_BYTES, "Oversized progress receipt");
            // A concurrent append can end midway through a record.
            String complete = text.substring(0, text.lastIndexOf('\n') + 1);
            require(complete.startsWith(previous), "Progress receipt was rewritten");
            String appended = complete.substring(previous.length());
            for (String line : appended.split("\n")) {
                if (line.isEmpty()) continue;
                String[] row = line.split("\t", -1);
                switch (row[0]) {
                    case "suite" -> {
                        require(row.length == 3 && count == 0 && selected.isEmpty(), "Duplicate/invalid suite header");
                        workers = Integer.parseInt(row[1]); count = Integer.parseInt(row[2]);
                        require(workers > 0 && workers <= 64 && count > 0 && count <= 32768, "Invalid suite bounds");
                    }
                    case "test" -> {
                        require(row.length == 4 && count > 0 && !ready && selected.size() < count, "Unexpected test declaration");
                        require(selected.add(key(row[1], row[2])), "Duplicate declared test");
                        long timeout = Long.parseLong(row[3]);
                        require(timeout > 0 && timeout <= java.time.Duration.ofHours(1).toMillis(), "Unbounded/invalid test timeout");
                        timeoutMillis = Math.addExact(timeoutMillis, timeout);
                    }
                    case "ready" -> {
                        require(row.length == 1 && !ready && count > 0 && selected.size() == count, "Incomplete suite declaration");
                        require(expected == null || selected.equals(expected), "Declared tests differ from the required case/mode selection");
                        // Allow each test its configured body and teardown budgets, shared
                        // by the configured workers, plus startup and finalization grace.
                        long workNanos = java.time.Duration.ofMillis(Math.multiplyExact(timeoutMillis, 2)).toNanos();
                        budgetNanos = Math.addExact(workNanos / Math.min(workers, count), Math.multiplyExact(idleNanos, 2));
                        ready = true; advanced = now;
                    }
                    case "result" -> {
                        require(row.length == 5 && ready, "Result before suite declaration");
                        String key = key(row[1], row[2]);
                        require(selected.contains(key) && completed.add(key), "Unknown/duplicate completed test");
                        require(Set.of("passed", "failed", "skipped", "timedOut", "interrupted").contains(row[3])
                                && row[4].equals("0"), "Invalid/retried completion");
                        advanced = now;
                    }
                    default -> throw new IllegalArgumentException("Unknown progress record");
                }
            }
            previous = complete;
        }

        private static String key(String project, String id) {
            require(Set.of("jx", "jx-hydrate", "jx-static", "jx-lazy").contains(project)
                    && id.matches("[a-z0-9]+(?:-[a-z0-9]+)*"), "Invalid completed-test identity");
            return project + "\t" + id;
        }

        String expired(long now) {
            if (now - advanced >= idleNanos) return "no newly completed test within the inactivity limit";
            if (now - started >= budgetNanos) return "suite exceeded its configured test/teardown budget";
            return null;
        }

        boolean complete() { return ready && completed.size() == count; }

        private static void require(boolean condition, String message) {
            if (!condition) throw new IllegalArgumentException(message);
        }
    }

    /** Separates a completed failing test from a failed test harness. */
    private static BenchAssessment assessBench(StepResult result, String log) {
        if (result == StepResult.PASSED) return new BenchAssessment("survived", "");
        if (result == StepResult.TIMED_OUT) return new BenchAssessment("unusable", "test process timed out");
        if (result == StepResult.ABORTED) return new BenchAssessment("unusable", "test process aborted");
        if (log.contains("browserType.launch:") || log.contains("browser.newContext:")
                || log.contains("browserContext.newPage:") || log.contains("worker process exited unexpectedly")
                || log.contains("Target page, context or browser has been closed")
                || log.contains("TimeoutError:")
                || Pattern.compile("Test timeout of \\d+ms exceeded").matcher(log).find()
                || log.contains("Timed out waiting") && log.contains("config.webServer")
                || Pattern.compile("(?m)^\\s*\\d+ interrupted\\b").matcher(log).find())
            return new BenchAssessment("unusable", "browser, worker or server infrastructure failed");
        Set<String> cases = new TreeSet<>();
        List<String> failedCases = new ArrayList<>();
        List<Integer> starts = new ArrayList<>();
        Matcher matcher = FAILED_CASE.matcher(log);
        while (matcher.find()) { failedCases.add(matcher.group(1)); starts.add(matcher.end()); }
        for (int index = 0; index < starts.size(); index++) {
            String failure = log.substring(starts.get(index), index + 1 < starts.size() ? starts.get(index + 1) : log.length());
            if (!Pattern.compile("(?:Error: expect\\(|AssertionError(?:\\s|:|\\[))").matcher(failure).find()) {
                return new BenchAssessment("unusable", "failed case has no explicit assertion failure: " + failedCases.get(index));
            }
            cases.add(failedCases.get(index));
        }
        if (cases.isEmpty() || !Pattern.compile("(?m)^\\s*\\d+ failed\\b").matcher(log).find())
            return new BenchAssessment("unusable", "no completed failing test report");
        return new BenchAssessment("killed", String.join(",", cases));
    }

    private final Path root;
    private final Path work;

    private MutateBench(Path root, Path work) {
        this.root = root;
        this.work = work;
    }

    public static void main(String[] args) throws Exception {
        if (Arrays.equals(args, new String[]{"--check"})) {
            checkAssessment();
            return;
        }
        Set<String> only = new TreeSet<>();
        Set<String> cases = new TreeSet<>();
        boolean keep = false;
        for (int index = 0; index < args.length; index++) {
            if (args[index].equals("--only") && index + 1 < args.length) {
                only.addAll(Arrays.asList(args[++index].split(",")));
            } else if (args[index].equals("--cases") && index + 1 < args.length) {
                for (String id : args[++index].split(",", -1)) {
                    if (!id.matches("[a-z0-9]+(?:-[a-z0-9]+)*")) throw new IllegalArgumentException("Invalid case id: " + id);
                    cases.add(id);
                }
            } else if (args[index].equals("--keep")) {
                keep = true;
            } else {
                System.err.println("Usage: java tools/MutateBench.java [--only id,id [--cases case,case]] [--keep] | --check");
                System.exit(2);
            }
        }
        if (!cases.isEmpty() && only.isEmpty()) throw new IllegalArgumentException("--cases requires --only; scoped runs cannot replace the global mutation report");
        Path root = Path.of(".").toRealPath();
        Path work = Files.createTempDirectory("jx-mutation-");
        var tool = new MutateBench(root, work);
        int status;
        try {
            status = tool.run(only, cases);
        } finally {
            if (keep) {
                System.out.println("Scratch copy kept at " + work);
            } else {
                delete(work);
            }
        }
        System.exit(status);
    }

    private static void checkAssessment() throws Exception {
        String failure = "  1) [jx] › tests/conformance/specs/bench.js:59:3 › state-counter: queues state updates\n"
                + "    Error: expect(received).toBe(expected)\n  1 failed\n";
        requireAssessment("passed suite", "survived", assessBench(StepResult.PASSED, "  1 passed\n"));
        requireAssessment("observable assertion", "killed", assessBench(StepResult.FAILED, failure));
        requireAssessment("process timeout", "unusable", assessBench(StepResult.TIMED_OUT, failure));
        requireAssessment("aborted process", "unusable", assessBench(StepResult.ABORTED, failure));
        requireAssessment("missing failure report", "unusable", assessBench(StepResult.FAILED, "bench failed\n"));
        requireAssessment("incomplete failure report", "unusable", assessBench(StepResult.FAILED, failure.replace("  1 failed\n", "")));
        requireAssessment("browser launch failure", "unusable", assessBench(StepResult.FAILED,
                failure.replace("Error: expect(received).toBe(expected)", "TimeoutError: browserType.launch: Timeout 180000ms exceeded.")));
        requireAssessment("worker startup failure", "unusable", assessBench(StepResult.FAILED,
                failure + "Error: worker process exited unexpectedly\n"));
        requireAssessment("context setup failure", "unusable", assessBench(StepResult.FAILED,
                failure + "Error: browserContext.newPage: Target page, context or browser has been closed\n"));
        requireAssessment("interrupted suite", "unusable", assessBench(StepResult.FAILED, failure + "  1 interrupted\n"));
        requireAssessment("test timeout is not an assertion kill", "unusable", assessBench(StepResult.FAILED,
                failure.replace("Error: expect(received).toBe(expected)", "Test timeout of 20000ms exceeded.")));
        requireAssessment("operation timeout is not an assertion kill", "unusable", assessBench(StepResult.FAILED,
                failure.replace("Error: expect(received).toBe(expected)", "TimeoutError: page.goto: Timeout 20000ms exceeded.")));
        requireAssessment("assertion interrupted by test deadline", "unusable", assessBench(StepResult.FAILED,
                failure + "Test timeout of 20000ms exceeded.\n"));
        requireAssessment("fixture exception is not an assertion kill", "unusable", assessBench(StepResult.FAILED,
                failure.replace("Error: expect(received).toBe(expected)", "Error: fixture did not initialize")));
        checkProgress();
        checkSelection();
        checkProcesses();
        System.out.println("PASS: mutation outcomes distinguish assertions from infrastructure failures; complete baseline/restoration selection, advancing suites, finite budgets and real process boundary checks pass");
    }

    private static void checkProgress() {
        var idle = java.time.Duration.ofSeconds(6);
        long second = java.time.Duration.ofSeconds(1).toNanos();
        String plan = "suite\t2\t3\ntest\tjx\tfirst\t20000\ntest\tjx\tsecond\t20000\ntest\tjx\tthird\t20000\nready\n";
        var progress = new BenchProgress(idle, 0);
        progress.observe(plan, 0);
        String first = plan + "result\tjx\tfirst\tpassed\t0\n";
        progress.observe(first, 5 * second);
        String secondResult = first + "result\tjx\tsecond\tfailed\t0\n";
        progress.observe(secondResult, 10 * second);
        if (progress.expired(11 * second) != null || progress.complete())
            throw new AssertionError("An advancing suite must outlive one inactivity interval without becoming complete");
        progress.observe(secondResult + "result\tjx\tthird\tskipped\t0\n", 15 * second);
        if (!progress.complete() || progress.expired(16 * second) != null)
            throw new AssertionError("A slow complete suite must retain every result");
        if (progress.expired(21 * second) == null) throw new AssertionError("Finalization must remain bounded");
        var stalled = new BenchProgress(idle, 0);
        stalled.observe(plan, 0);
        stalled.observe(plan, 5 * second);
        if (stalled.expired(6 * second) == null) throw new AssertionError("Repeated snapshots cannot renew progress");
        for (String invalid : List.of(first + "result\tjx\tfirst\tpassed\t0\n",
                plan + "result\tjx\tunknown\tpassed\t0\n", plan + "result\tjx\tfirst\tpassed\t1\n",
                plan.replace("20000", "0"), plan + "arbitrary console output\n")) {
            try { new BenchProgress(idle, 0).observe(invalid, 0); }
            catch (IllegalArgumentException expected) { continue; }
            throw new AssertionError("Invalid progress was accepted");
        }
        var partial = new BenchProgress(idle, 0);
        partial.observe(plan + "result\tjx\tfirst", 0);
        partial.observe(first, second);
        if (partial.completed.size() != 1) throw new AssertionError("Partial appends must complete exactly once");
        try { partial.observe(plan, second); throw new AssertionError("Rewritten progress was accepted"); }
        catch (IllegalArgumentException expected) { /* append-only ownership */ }
        var bounded = new BenchProgress(idle, 0);
        String tiny = plan.replace("20000", "100");
        bounded.observe(tiny, 0);
        bounded.observe(tiny + "result\tjx\tfirst\tpassed\t0\n", 5 * second);
        bounded.observe(tiny + "result\tjx\tfirst\tpassed\t0\nresult\tjx\tsecond\tpassed\t0\n", 10 * second);
        if (bounded.expired(13 * second) == null) throw new AssertionError("Progress must not bypass the overall finite budget");
    }

    /** A case filter must retain every baseline mode and cannot silently weaken restoration. */
    private static void checkSelection() {
        Set<String> full = new TreeSet<>();
        for (String project : List.of("jx", "jx-hydrate", "jx-static", "jx-lazy")) {
            full.add(project + "\tselected");
            full.add(project + "\tunrelated");
        }
        Set<String> selected = selectCases(full, Set.of("selected"));
        if (selected.size() != 4 || !selectCases(full, Set.of()).equals(full))
            throw new AssertionError("Filtering must retain all native baseline modes and leave the default complete");
        try { selectCases(full, Set.of("selected", "unknown")); throw new AssertionError("Unknown cases were ignored"); }
        catch (IllegalArgumentException expected) { /* no silent subset */ }
        var idle = java.time.Duration.ofSeconds(6);
        String scoped = selectionPlan(selected);
        var progress = new BenchProgress(idle, 0, selected);
        progress.observe(scoped, 0);
        StringBuilder completed = new StringBuilder(scoped);
        for (String identity : selected) completed.append("result\t").append(identity).append("\tpassed\t0\n");
        progress.observe(completed.toString(), 1);
        if (!progress.complete()) throw new AssertionError("Complete selected modes were rejected");
        Set<String> missing = new TreeSet<>(selected);
        missing.remove("jx-hydrate\tselected");
        Set<String> wrongCase = new TreeSet<>(selected);
        wrongCase.remove("jx-lazy\tselected");
        wrongCase.add("jx-lazy\tunrelated");
        for (String invalid : List.of(selectionPlan(missing), selectionPlan(wrongCase), selectionPlan(full))) {
            try { new BenchProgress(idle, 0, selected).observe(invalid, 0); }
            catch (IllegalArgumentException expected) { continue; }
            throw new AssertionError("A changed case/mode selection was accepted");
        }
        try { new BenchProgress(idle, 0, full).observe(scoped, 0); throw new AssertionError("A filtered restoration was accepted"); }
        catch (IllegalArgumentException expected) { /* restoration owns the entire original declaration */ }
    }

    private static String selectionPlan(Set<String> identities) {
        StringBuilder plan = new StringBuilder("suite\t2\t" + identities.size() + "\n");
        for (String identity : new TreeSet<>(identities)) plan.append("test\t").append(identity).append("\t20000\n");
        return plan.append("ready\n").toString();
    }

    /** Exercises the same process boundary used by Maven and Playwright without running a mutation campaign. */
    private static void checkProcesses() throws Exception {
        Path directory = Files.createTempDirectory("jx-mutation-runner-check-");
        try {
            Path source = directory.resolve("MutationProbe.java");
            Files.writeString(source, """
                    public final class MutationProbe {
                        public static void main(String[] args) throws Exception {
                            System.out.println("mutation process ready");
                            if (args.length > 1) {
                                var path = java.nio.file.Path.of(args[1]);
                                java.nio.file.Files.writeString(path,
                                    "suite\\t1\\t1\\ntest\\tjx\\tstate-counter\\t20000\\nready\\n");
                                if (!args[0].equals("hang")) java.nio.file.Files.writeString(path,
                                    "result\\tjx\\tstate-counter\\t" + (args[0].equals("failure") ? "failed" : "passed") + "\\t0\\n",
                                    java.nio.file.StandardOpenOption.APPEND);
                            }
                            if (args[0].equals("hang")) Thread.sleep(60_000);
                            if (args[0].equals("failure")) {
                                System.out.println("  1) [jx] › tests/conformance/specs/bench.js:59:3 › state-counter: queues state updates");
                                System.out.println("    Error: expect(received).toBe(expected)");
                                System.out.println("  1 failed");
                                System.exit(1);
                            }
                            if (args[0].equals("abort")) System.exit(7);
                        }
                    }
                    """);
            int compiled = javax.tools.ToolProvider.getSystemJavaCompiler().run(null, null, null,
                    "-proc:none", "-classpath", directory.toString(), "-d", directory.toString(), source.toString());
            if (compiled != 0) throw new IllegalStateException("Process fixture failed to compile");
            String executable = System.getProperty("os.name").startsWith("Windows") ? "java.exe" : "java";
            String javaExecutable = Path.of(System.getProperty("java.home"), "bin", executable).toString();
            var tool = new MutateBench(directory, directory);
            for (String mode : List.of("pass", "failure", "abort", "hang")) {
                var timeout = java.time.Duration.ofSeconds(mode.equals("hang") ? 3 : 20);
                StepResult result = tool.step("probe", timeout, javaExecutable, "-cp", directory.toString(), "MutationProbe", mode);
                String log = Files.readString(directory.resolve("mutation.log"));
                String expected = switch (mode) { case "pass" -> "survived"; case "failure" -> "killed"; default -> "unusable"; };
                requireAssessment("real process " + mode, expected, assessBench(result, log));
                if (mode.equals("hang") && (result != StepResult.TIMED_OUT
                        || !log.contains("mutation process ready") || !log.contains("probe timed out")))
                    throw new IllegalStateException("Timeout must preserve child output and append its reason");
            }
            for (String mode : List.of("pass", "failure", "hang")) {
                Path progress = directory.resolve("progress-" + mode + ".tsv");
                StepResult result = tool.step("progress probe", java.time.Duration.ofSeconds(mode.equals("hang") ? 3 : 20),
                        progress, javaExecutable, "-cp", directory.toString(), "MutationProbe", mode, progress.toString());
                String log = Files.readString(directory.resolve("mutation.log"));
                requireAssessment("real progress process " + mode, mode.equals("pass") ? "survived" : mode.equals("failure") ? "killed" : "unusable",
                        assessBench(result, log));
                if (mode.equals("hang") && (result != StepResult.TIMED_OUT || !log.contains("no newly completed test")))
                    throw new IllegalStateException("A stalled native lifecycle must terminate with its reason");
            }
            Path filtered = directory.resolve("filtered-restoration.tsv");
            StepResult filteredResult = tool.step("selection probe", java.time.Duration.ofSeconds(20), filtered,
                    Set.of("jx\tstate-counter", "jx-hydrate\tstate-counter"), javaExecutable, "-cp", directory.toString(),
                    "MutationProbe", "hang", filtered.toString());
            String filteredLog = Files.readString(directory.resolve("mutation.log"));
            if (filteredResult != StepResult.ABORTED || !filteredLog.contains("Declared tests differ"))
                throw new AssertionError("A process omitting a required mode must be rejected before its deadline");
            requireAssessment("filtered restoration process", "unusable", assessBench(filteredResult, filteredLog));
        } finally {
            delete(directory);
        }
    }

    private static void requireAssessment(String scenario, String expected, BenchAssessment actual) {
        if (!actual.result().equals(expected)) throw new AssertionError(scenario + ": expected "
                + expected + ", got " + actual.result() + " (" + actual.detail() + ")");
    }

    private int run(Set<String> only, Set<String> cases) throws Exception {
        List<Mutant> mutants = readMutants().stream().filter(mutant -> only.isEmpty() || only.contains(mutant.id())).toList();
        if (mutants.isEmpty()) {
            System.err.println("FAIL: no mutants selected");
            return 2;
        }
        System.out.println("Copying the repository to " + work);
        copyRepository();
        if (step("reference build", "npm", "run", "build:bench") != StepResult.PASSED) {
            System.err.println("FAIL: the reference build failed in the scratch copy; see " + work.resolve("mutation.log"));
            return 1;
        }
        if (!build()) {
            System.err.println("FAIL: the unmutated bench does not pass; fix that first. Log: " + work.resolve("mutation.log"));
            return 1;
        }
        BenchRun baseline = bench(Set.of(), null);
        Files.copy(work.resolve("mutation.log"), work.resolve("baseline.log"), StandardCopyOption.REPLACE_EXISTING);
        if (baseline.result() != StepResult.PASSED) {
            System.err.println("FAIL: the complete unmutated bench does not pass; fix that first. Log: " + work.resolve("mutation.log"));
            return 1;
        }
        Set<String> selected = selectCases(baseline.declarations(), cases);
        System.out.println("Unmutated bench passes. Running " + mutants.size() + " mutants.");
        List<Outcome> outcomes = new ArrayList<>();
        for (Mutant mutant : mutants) {
            Path file = work.resolve(mutant.file());
            String original = Files.readString(file, StandardCharsets.UTF_8);
            Outcome outcome;
            if (count(original, mutant.find()) != 1) {
                outcome = new Outcome(mutant, "stale", "target text occurs " + count(original, mutant.find()) + " times");
            } else {
                Files.writeString(file, original.replace(mutant.find(), mutant.replace()), StandardCharsets.UTF_8);
                try {
                    if (!build()) {
                        outcome = new Outcome(mutant, "invalid", "does not compile");
                    } else {
                        StepResult result = bench(cases, selected).result();
                        BenchAssessment assessment = assessBench(result, Files.readString(work.resolve("mutation.log")));
                        outcome = new Outcome(mutant, assessment.result(), assessment.detail());
                    }
                } finally {
                    Files.writeString(file, original, StandardCharsets.UTF_8);
                }
                Files.copy(work.resolve("mutation.log"), work.resolve("mutant-" + mutant.id() + ".log"),
                        StandardCopyOption.REPLACE_EXISTING);
            }
            outcomes.add(outcome);
            System.out.printf("%-9s %-28s %s%n", outcome.result(), mutant.id(), outcome.detail());
        }
        long killed = outcomes.stream().filter(outcome -> outcome.result().equals("killed")).count();
        long survived = outcomes.stream().filter(outcome -> outcome.result().equals("survived")).count();
        long unusable = outcomes.size() - killed - survived;
        System.out.printf("Mutation result: %d killed, %d survived, %d unusable of %d.%n",
                killed, survived, unusable, outcomes.size());
        boolean restored = build() && bench(Set.of(), baseline.declarations()).result() == StepResult.PASSED;
        Files.copy(work.resolve("mutation.log"), work.resolve("restored.log"), StandardCopyOption.REPLACE_EXISTING);
        if (!restored) {
            System.err.println("FAIL: restored sources do not pass the unmutated bench; no mutation result is accepted. Log: " + work.resolve("mutation.log"));
            return 1;
        }
        System.out.println("Restored unmutated bench passes.");
        if (only.isEmpty()) {
            var table = new StringBuilder("id\tresult\tdetected-by\tchange\n");
            for (Outcome outcome : outcomes) {
                table.append(outcome.mutant().id()).append('\t').append(outcome.result()).append('\t')
                        .append(outcome.detail()).append('\t').append(outcome.mutant().change()).append('\n');
            }
            Files.writeString(root.resolve(RESULTS), table.toString(), StandardCharsets.UTF_8);
            System.out.println("Wrote " + RESULTS);
        }
        return survived == 0 && unusable == 0 ? 0 : 1;
    }

    private List<Mutant> readMutants() throws IOException {
        List<String> lines = Files.readAllLines(root.resolve(MUTANTS), StandardCharsets.UTF_8);
        List<Mutant> mutants = new ArrayList<>();
        for (int index = 1; index < lines.size(); index++) {
            String[] cells = lines.get(index).split("\t", -1);
            if (cells.length != 5) {
                throw new IOException(MUTANTS + ":" + (index + 1) + " needs 5 columns");
            }
            mutants.add(new Mutant(cells[0], cells[1], cells[2], cells[3], cells[4]));
        }
        return mutants;
    }

    /** Copies tracked and unignored files, the Maven repository, and links node_modules. */
    private void copyRepository() throws Exception {
        Process list = new ProcessBuilder("git", "ls-files", "-co", "--exclude-standard", "-z").directory(root.toFile())
                .redirectError(ProcessBuilder.Redirect.DISCARD).start();
        String names = new String(list.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        if (list.waitFor() != 0) {
            throw new IOException("git ls-files failed");
        }
        for (String name : names.split("\0")) {
            Path source = root.resolve(name);
            if (name.isBlank() || !Files.isRegularFile(source)) {
                continue;
            }
            Path target = work.resolve(name);
            Files.createDirectories(target.getParent());
            Files.copy(source, target, StandardCopyOption.COPY_ATTRIBUTES);
        }
        Path repository = root.resolve(".cache/maven-repository");
        if (!Files.isDirectory(repository) || !Files.isDirectory(root.resolve("node_modules"))) {
            throw new IOException("run npm ci and the Maven install once before mutation testing");
        }
        // A worktree may borrow the clone's cache; still copy it, never mutate it in place.
        repository = repository.toRealPath();
        Path copy = work.resolve(".cache/maven-repository");
        try (var files = Files.walk(repository)) {
            for (Path source : files.toList()) {
                Path target = copy.resolve(repository.relativize(source).toString());
                if (Files.isDirectory(source)) {
                    Files.createDirectories(target);
                } else {
                    Files.copy(source, target);
                }
            }
        }
        Files.createSymbolicLink(work.resolve("node_modules"), root.resolve("node_modules"));
    }

    private boolean build() throws Exception {
        return step("build", Verify.STALL_LIMIT, "./mvnw", "-o", "-B", "-ntp", "-Dmaven.repo.local=.cache/maven-repository",
                "-DskipTests", "-pl", String.join(",", MODULES), "install") == StepResult.PASSED
                // Both bundles wrap compiled applications, so they follow every mutated build.
                && step("server bundle", "npm", "run", "build:bench-server") == StepResult.PASSED
                && step("lazy bundle", "npm", "run", "build:bench-lazy") == StepResult.PASSED
                && step("production bundles", "npm", "run", "build:bench-production") == StepResult.PASSED;
    }

    /** The baseline's native declarations own the mode set; a filter cannot drop a required mode. */
    private static Set<String> selectCases(Set<String> all, Set<String> cases) {
        if (cases.isEmpty()) return Set.copyOf(all);
        Set<String> seen = new TreeSet<>(), selected = new TreeSet<>();
        for (String declaration : all) {
            String id = declaration.substring(declaration.indexOf('\t') + 1);
            if (cases.contains(id)) { seen.add(id); selected.add(declaration); }
        }
        if (!seen.equals(cases)) {
            Set<String> unknown = new TreeSet<>(cases);
            unknown.removeAll(seen);
            throw new IllegalArgumentException("Unknown case ids in complete baseline: " + unknown);
        }
        return Set.copyOf(selected);
    }

    private BenchRun bench(Set<String> cases, Set<String> expected) throws Exception {
        Path progress = work.resolve("mutation-progress-" + UUID.randomUUID() + ".tsv");
        var command = new ArrayList<>(List.of("npx", "playwright", "test", "-c", "tests/conformance/playwright.config.js",
                "--project=jx", "--project=jx-hydrate", "--project=jx-static", "--project=jx-lazy", "--workers=2", "--retries=0",
                // Ordinary runs carry no test deadline. A mutant is expected to hang some case, so only
                // this supervised run bounds each test and counts that bound in its budget.
                "--timeout=" + MUTANT_TEST_TIMEOUT_MILLIS));
        if (!cases.isEmpty()) {
            command.add("--grep");
            // Canonical IDs contain only lowercase letters, digits and single hyphens,
            // so they are literal alternatives in Playwright's JavaScript regex.
            command.add("(?:^|\\s)(?:" + String.join("|", new TreeSet<>(cases)) + "):");
        }
        var idle = java.time.Duration.ofMinutes(STEP_TIMEOUT_MINUTES);
        StepResult result = step("bench", idle, progress, expected, command.toArray(String[]::new));
        if (result != StepResult.PASSED && result != StepResult.FAILED) return new BenchRun(result, Set.of());
        var receipt = new BenchProgress(idle, 0, expected);
        receipt.observe(Files.readString(progress), 0);
        if (!receipt.complete()) throw new IllegalStateException("Bench returned without complete progress");
        return new BenchRun(result, receipt.selected);
    }

    /** Runs one bounded step in the scratch copy; its output replaces the step log. */
    private StepResult step(String name, String... command) throws Exception {
        return step(name, java.time.Duration.ofMinutes(STEP_TIMEOUT_MINUTES), command);
    }

    private StepResult step(String name, java.time.Duration timeout, String... command) throws Exception {
        return step(name, timeout, null, command);
    }

    private StepResult step(String name, java.time.Duration timeout, Path progressFile, String... command) throws Exception {
        return step(name, timeout, progressFile, null, command);
    }

    private StepResult step(String name, java.time.Duration timeout, Path progressFile, Set<String> expected,
                            String... command) throws Exception {
        Path log = work.resolve("mutation.log");
        var builder = new ProcessBuilder(command).directory(work.toFile()).redirectErrorStream(true)
                .redirectOutput(log.toFile());
        builder.environment().put("BENCH_NO_COMPARE", "1");
        builder.environment().put("CI", "1");
        builder.environment().put("BENCH_PORT", "4574");
        builder.environment().remove("BENCH_MUTATION_PROGRESS");
        if (progressFile != null) builder.environment().put("BENCH_MUTATION_PROGRESS", progressFile.toString());
        Process process = builder.start();
        try {
            process.getOutputStream().close();
            String expired = null;
            boolean invalid = false;
            if (progressFile == null) {
                if (!process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS)) expired = "fixed step deadline";
            } else {
                var progress = new BenchProgress(timeout, System.nanoTime(), expected);
                boolean announced = false;
                while (true) {
                    boolean ended = process.waitFor(250, TimeUnit.MILLISECONDS);
                    try {
                        if (Files.exists(progressFile) && Files.size(progressFile) > MAX_PROGRESS_BYTES)
                            throw new IllegalArgumentException("Oversized progress receipt");
                        progress.observe(Files.exists(progressFile) ? Files.readString(progressFile) : "", System.nanoTime());
                        if (progress.ready && !announced) {
                            System.out.printf("%s: %d declared tests, %d workers; inactivity %d s; configured overall budget %d s%n",
                                    name, progress.count, progress.workers, timeout.toSeconds(),
                                    java.time.Duration.ofNanos(progress.budgetNanos).toSeconds());
                            announced = true;
                        }
                        if (ended) {
                            if (!progress.complete()) throw new IllegalArgumentException("Process exited without every declared test result");
                            break;
                        }
                        expired = progress.expired(System.nanoTime());
                        if (expired != null) break;
                    } catch (IllegalArgumentException | ArithmeticException malformed) {
                        expired = malformed.getMessage(); invalid = true; break;
                    }
                }
            }
            if (expired != null) {
                process.descendants().forEach(ProcessHandle::destroyForcibly);
                process.destroyForcibly();
                if (!process.waitFor(10, TimeUnit.SECONDS)) throw new IOException("Could not stop timed-out " + name);
                Files.writeString(log, "\n" + name + (invalid ? " invalid progress: " : " timed out: ") + expired + "\n",
                        StandardCharsets.UTF_8, StandardOpenOption.APPEND);
                return invalid ? StepResult.ABORTED : StepResult.TIMED_OUT;
            }
            return switch (process.exitValue()) {
                case 0 -> StepResult.PASSED;
                case 1 -> StepResult.FAILED;
                default -> StepResult.ABORTED;
            };
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw interrupted;
        } finally {
            if (process.isAlive()) {
                process.descendants().forEach(ProcessHandle::destroyForcibly);
                process.destroyForcibly();
            }
        }
    }

    private static int count(String text, String part) {
        int count = 0;
        for (int index = text.indexOf(part); index >= 0; index = text.indexOf(part, index + part.length())) {
            count++;
        }
        return count;
    }

    private static void delete(Path directory) throws IOException {
        Files.walkFileTree(directory, new SimpleFileVisitor<>() {
            @Override public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
                Files.delete(file);
                return FileVisitResult.CONTINUE;
            }

            @Override public FileVisitResult postVisitDirectory(Path visited, IOException failure) throws IOException {
                Files.delete(visited);
                return FileVisitResult.CONTINUE;
            }
        });
    }
}
