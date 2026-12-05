import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/** The single command definition consumed by CI and the local push gate. */
public final class Verify {
    /** The shared bound for one build/verification command, distinct from test deadlines. */
    static final java.time.Duration STEP_TIMEOUT = java.time.Duration.ofMinutes(20);
    record Step(String phase, List<String> command) {
        Step { command = List.copyOf(command); }
        String display() { return String.join(" ", command); }
    }
    private Verify() {}

    public static void main(String[] args) throws Exception {
        if (args.length < 1 || args.length > 2 || !Set.of("local", "prepare", "checks", "shard", "aggregate").contains(args[0])) {
            throw new IllegalArgumentException("Usage: java tools/Verify.java local | prepare | checks | shard N | aggregate");
        }
        List<Step> selected = steps().stream().filter(step -> args[0].equals("local") || step.phase().equals(args[0])).toList();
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
            Process process = new ProcessBuilder(step.command()).inheritIO().start();
            try {
                if (!process.waitFor(STEP_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS)) throw new IllegalStateException("Timed out: " + step.display());
                if (process.exitValue() != 0) throw new IllegalStateException("Failed: " + step.display());
            } finally {
                if (process.isAlive()) { process.descendants().forEach(ProcessHandle::destroyForcibly); process.destroyForcibly(); }
            }
        }
        System.out.println("PASS: " + selected.size() + " Verify steps in " + TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - start) + " s");
    }

    static List<Step> steps() throws Exception {
        List<String> lines = Files.readAllLines(Path.of("tools/verify-steps.tsv"));
        if (!lines.getFirst().equals("phase\tcommand")) throw new IllegalStateException("Invalid Verify step definition");
        List<Step> result = new ArrayList<>();
        for (String line : lines.subList(1, lines.size())) {
            String[] row = line.split("\t", -1);
            if (row.length != 2 || !Set.of("prepare", "checks", "shard", "aggregate").contains(row[0])
                    || !row[1].matches("[A-Za-z0-9_./=,: -]+")) throw new IllegalStateException("Invalid Verify command: " + line);
            result.add(new Step(row[0], List.of(row[1].split(" "))));
        }
        List<String> shards = result.stream().filter(step -> step.phase().equals("shard")).map(Step::display).toList();
        if (!shards.equals(java.util.stream.IntStream.rangeClosed(1, 8).mapToObj(index -> "java tools/Conformance.java shard " + index).toList())) {
            throw new IllegalStateException("Verify needs all eight conformance shards exactly once");
        }
        return List.copyOf(result);
    }
}
