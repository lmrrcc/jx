import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Local gate for {@code git push}: runs the checks of the Verify workflow so a commit
 * that would fail there does not leave this machine.
 *
 * <p>Git calls this through {@code .githooks/pre-push} once the hooks directory is
 * enabled with {@code java tools/PrePush.java --install}. The checks run against the
 * working tree, so the push is refused unless the working tree is exactly the commit
 * being pushed: no uncommitted or untracked files, and the pushed commit checked out.
 * {@code git push --no-verify} skips the gate; the protected main branch still requires
 * the Verify check on GitHub.
 *
 * <p>The gate runs every step by default, the same set as CI. {@code JX_GATE=quick git push}
 * runs only the steps marked {@code quick}, for a fast trial during development; the push
 * says so, and the skipped steps are then first exercised by CI.
 *
 * <p>The step definition in {@code tools/verify-steps.tsv} is shared with CI through
 * {@code tools/Verify.java}. Local conformance shards run sequentially. {@code --check}
 * verifies that the workflow dispatches every shared phase and retains its final aggregator.
 */
public final class PrePush {
    private static final String WORKFLOW = ".github/workflows/verify.yml";
    private static final String HOOKS = ".githooks";
    private static final String NO_COMMIT = "0".repeat(40);


    private PrePush() {}

    public static void main(String[] args) throws Exception {
        if (args.length == 1 && args[0].equals("--install")) {
            System.exit(install());
        } else if (args.length == 1 && args[0].equals("--check")) {
            System.exit(checkWorkflow());
        } else if (args.length == 0) {
            System.exit(gate());
        }
        System.err.println("Usage: java tools/PrePush.java [--install | --check]");
        System.exit(2);
    }

    private static int install() throws Exception {
        if (!Files.isExecutable(Path.of(HOOKS, "pre-push"))) {
            System.err.println("FAIL: " + HOOKS + "/pre-push is missing or not executable");
            return 1;
        }
        if (run(List.of("git", "config", "core.hooksPath", HOOKS), 1) != 0) {
            return 1;
        }
        System.out.println("PASS: git push in this clone now runs " + HOOKS + "/pre-push");
        return 0;
    }

    /** Fails when the step list here and the workflow's run steps have drifted apart. */
    private static int checkWorkflow() throws Exception {
        List<String> workflow = Files.readAllLines(Path.of(WORKFLOW), StandardCharsets.UTF_8).stream()
                .map(String::strip).filter(line -> line.startsWith("- run: java tools/Verify.java "))
                .map(line -> line.substring("- run: ".length())).toList();
        List<String> expected = List.of("java tools/Verify.java prepare", "java tools/Verify.java checks",
                "java tools/Verify.java shard ${{ matrix.shard }}", "java tools/Verify.java aggregate");
        String yaml = Files.readString(Path.of(WORKFLOW));
        if (!workflow.equals(expected) || !yaml.contains("max-parallel: 4")
                || !yaml.contains("shard: [1, 2, 3, 4, 5, 6, 7, 8]")
                || !yaml.contains("needs: [build, conformance]") || !yaml.contains("framework:\n    if: always()")) {
            System.err.println("FAIL: " + WORKFLOW + " must dispatch every shared Verify phase and aggregate all eight shards");
            return 1;
        }
        System.out.println("PASS: CI and pre-push share " + Verify.steps().size() + " commands from tools/verify-steps.tsv");
        return 0;
    }

    private static int gate() throws Exception {
        List<String> pushed = pushedCommits();
        if (pushed.isEmpty()) {
            System.out.println("pre-push: nothing but deletions to push; checks skipped");
            return 0;
        }
        String head = output("git", "rev-parse", "HEAD");
        for (String commit : pushed) {
            if (!commit.equals(head)) {
                return refuse("the push includes " + commit.substring(0, 7) + ", which is not the checked-out commit "
                        + head.substring(0, 7) + "; check it out so the checks test what is pushed");
            }
        }
        String changes = output("git", "status", "--porcelain");
        if (!changes.isEmpty()) {
            return refuse("the working tree differs from the commit being pushed; commit, stash or remove:\n" + changes);
        }
        if (checkWorkflow() != 0) return 1;
        String mode = System.getenv().getOrDefault("JX_GATE", "full");
        if (!mode.equals("full") && !mode.equals("quick")) return refuse("JX_GATE must be full or quick, not " + mode);
        if (run(List.of("java", "tools/Verify.java", mode.equals("quick") ? "quick" : "local"), 240) != 0) {
            return refuse("a shared Verify step failed");
        }
        if (mode.equals("quick")) {
            System.err.println("pre-push: JX_GATE=quick ran a subset of Verify; the remaining steps run first on GitHub");
        }
        if (!output("git", "rev-parse", "HEAD").equals(head) || !output("git", "status", "--porcelain").isEmpty()) {
            return refuse("the commit or working tree changed while Verify was running");
        }
        return 0;
    }

    /** Reads git's "local-ref local-sha remote-ref remote-sha" lines; deletions are left out. */
    private static List<String> pushedCommits() throws Exception {
        List<String> commits = new ArrayList<>();
        var reader = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        for (String line = reader.readLine(); line != null; line = reader.readLine()) {
            String[] cells = line.strip().split(" ");
            if (cells.length == 4 && !cells[1].equals(NO_COMMIT)) {
                // Resolve to a commit so an annotated tag compares equal to its target.
                commits.add(output("git", "rev-parse", cells[1] + "^{commit}"));
            }
        }
        return commits;
    }

    private static int refuse(String reason) {
        System.err.println();
        System.err.println("pre-push: push refused: " + reason);
        System.err.println("pre-push: `git push --no-verify` skips this gate; main still requires Verify on GitHub");
        return 1;
    }

    private static int run(List<String> command, long timeoutMinutes) throws Exception {
        Process process = new ProcessBuilder(command).redirectOutput(ProcessBuilder.Redirect.INHERIT)
                .redirectError(ProcessBuilder.Redirect.INHERIT).start();
        process.getOutputStream().close();
        if (!process.waitFor(timeoutMinutes, TimeUnit.MINUTES)) {
            process.descendants().forEach(ProcessHandle::destroyForcibly);
            process.destroyForcibly();
            System.err.println("pre-push: timed out after " + timeoutMinutes + " minutes: " + String.join(" ", command));
            return 1;
        }
        return process.exitValue();
    }

    private static String output(String... command) throws Exception {
        Process process = new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.INHERIT).start();
        process.getOutputStream().close();
        String text = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).strip();
        if (process.waitFor() != 0) {
            throw new IOException("command failed: " + String.join(" ", command));
        }
        return text;
    }
}
