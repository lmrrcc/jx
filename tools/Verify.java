import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * The single command definition consumed by CI and the local push gate.
 *
 * <p>{@code local} runs every step and is what the push gate and, phase by phase, CI run.
 * {@code quick} runs only the steps marked {@code quick} in the definition: static checks, the
 * Maven build with its unit tests and the short browser suites. It is a development aid and
 * proves less than {@code local}; it never replaces it.
 */
public final class Verify {
    /**
     * The one limit of a run. Checks carry no deadlines, so a loaded machine only makes a run longer.
     * A command that prints nothing for this long is treated as stuck and stopped; it bounds silence,
     * never duration, and is far above the longest quiet stretch of a healthy command.
     */
    static final java.time.Duration STALL_LIMIT = java.time.Duration.ofMinutes(60);
    record Step(String phase, boolean quick, List<String> command) {
        Step { command = List.copyOf(command); }
        String display() { return String.join(" ", command); }
    }
    private Verify() {}

    public static void main(String[] args) throws Exception {
        if (args.length < 1 || args.length > 2 || !Set.of("local", "quick", "prepare", "checks", "shard", "aggregate").contains(args[0])) {
            throw new IllegalArgumentException("Usage: java tools/Verify.java local | quick | prepare | checks | shard N | aggregate");
        }
        List<Step> all = steps();
        List<Step> selected = all.stream().filter(step -> switch (args[0]) {
            case "local" -> true;
            case "quick" -> step.quick();
            default -> step.phase().equals(args[0]);
        }).toList();
        if (args[0].equals("shard")) {
            if (args.length != 2) throw new IllegalArgumentException("Shard index required");
            int index = Integer.parseInt(args[1]);
            if (index < 1 || index > 8) throw new IllegalArgumentException("Expected shard 1 through 8");
            selected = List.of(selected.get(index - 1));
        } else if (args.length != 1) throw new IllegalArgumentException("Unexpected argument");
        long start = System.nanoTime();
        for (int index = 0; index < selected.size(); index++) {
            Step step = selected.get(index);
            System.out.printf("%nVerify [%d/%d] %s%n", index + 1, selected.size(), step.display());
            Process process = new ProcessBuilder(step.command()).redirectErrorStream(true)
                    .redirectInput(ProcessBuilder.Redirect.INHERIT).start();
            var lastOutput = new java.util.concurrent.atomic.AtomicLong(System.nanoTime());
            Thread output = Thread.ofPlatform().daemon().start(() -> {
                try (var stream = process.getInputStream()) {
                    byte[] buffer = new byte[8192];
                    for (int read; (read = stream.read(buffer)) >= 0;) {
                        System.out.write(buffer, 0, read); System.out.flush();
                        lastOutput.set(System.nanoTime());
                    }
                } catch (java.io.IOException closed) { /* the command ended or was stopped */ }
            });
            try {
                while (!process.waitFor(1, TimeUnit.SECONDS)) {
                    if (System.nanoTime() - lastOutput.get() >= STALL_LIMIT.toNanos())
                        throw new IllegalStateException("Stalled, no output for " + STALL_LIMIT.toMinutes() + " minutes: " + step.display());
                }
                output.join();
                if (process.exitValue() != 0) throw new IllegalStateException("Failed: " + step.display());
            } finally {
                if (process.isAlive()) { process.descendants().forEach(ProcessHandle::destroyForcibly); process.destroyForcibly(); }
            }
        }
        long seconds = TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - start);
        if (args[0].equals("quick")) {
            System.out.println("PASS (quick): " + selected.size() + " of " + all.size() + " Verify steps in " + seconds + " s; "
                    + (all.size() - selected.size()) + " steps not run. Only `java tools/Verify.java local` is the full check.");
        } else System.out.println("PASS: " + selected.size() + " Verify steps in " + seconds + " s");
    }

    static List<Step> steps() throws Exception {
        List<String> lines = Files.readAllLines(Path.of("tools/verify-steps.tsv"));
        if (!lines.getFirst().equals("phase\tmode\tcommand")) throw new IllegalStateException("Invalid Verify step definition");
        List<Step> result = new ArrayList<>();
        for (String line : lines.subList(1, lines.size())) {
            String[] row = line.split("\t", -1);
            if (row.length != 3 || !Set.of("prepare", "checks", "shard", "aggregate").contains(row[0])
                    || !Set.of("quick", "full").contains(row[1])
                    || !row[2].matches("[A-Za-z0-9_./=,: -]+")) throw new IllegalStateException("Invalid Verify command: " + line);
            result.add(new Step(row[0], row[1].equals("quick"), List.of(row[2].split(" "))));
        }
        List<String> shards = result.stream().filter(step -> step.phase().equals("shard")).map(Step::display).toList();
        if (!shards.equals(java.util.stream.IntStream.rangeClosed(1, 8).mapToObj(index -> "java tools/Conformance.java shard " + index).toList())) {
            throw new IllegalStateException("Verify needs all eight conformance shards exactly once");
        }
        if (result.stream().anyMatch(step -> step.quick() && !Set.of("prepare", "checks").contains(step.phase()))
                || result.stream().noneMatch(Step::quick)) {
            throw new IllegalStateException("Quick Verify steps must exist and belong to the prepare or checks phase");
        }
        return List.copyOf(result);
    }
}
