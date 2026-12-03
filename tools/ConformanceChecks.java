import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Adversarial checks of the real file-set/provenance boundary, without launching a browser. */
final class ConformanceChecks {
    private ConformanceChecks() {}
    @FunctionalInterface private interface Checked { void run() throws Exception; }

    static void run() throws Exception {
        Path scratch = Files.createTempDirectory("jx-shard-check-");
        try {
            Map<String, String> identity = Map.of("run", "run-one", "commit", "a".repeat(40), "inventory", "i",
                    "source", "s", "tools", "t");
            var build = new Conformance.Build(identity, List.of());
            Set<String> expected = new HashSet<>();
            for (int i = 1; i <= 8; i++) {
                String key = "jx\tcase-" + i;
                expected.add(key);
                Files.writeString(scratch.resolve("shard-" + i + ".zip"), "blob " + i);
                Map<String, String> metadata = new TreeMap<>(identity);
                metadata.put("format", "jx-conformance-shard-v1");
                metadata.put("build", "b");
                metadata.put("shard", i + "/8");
                metadata.put("status", "passed");
                metadata.put("blob", Conformance.hash(scratch.resolve("shard-" + i + ".zip")));
                StringBuilder text = new StringBuilder();
                metadata.forEach((name, value) -> text.append(name).append('\t').append(value).append('\n'));
                text.append("selected\t").append(key).append("\nresult\t").append(key).append("\tpassed\n");
                Files.writeString(scratch.resolve("shard-" + i + ".tsv"), text);
            }
            Conformance.require(Conformance.validateSet(build, "b", scratch, expected).size() == 8, "Complete coherent set must pass");
            Path receipt = scratch.resolve("shard-1.tsv");
            String original = Files.readString(receipt);
            for (String[] mutation : List.of(
                    new String[]{"commit\t" + "a".repeat(40), "commit\t" + "c".repeat(40)},
                    new String[]{"run\trun-one", "run\tprevious-run"},
                    new String[]{"inventory\ti", "inventory\told"},
                    new String[]{"tools\tt", "tools\tother"},
                    new String[]{"source\ts", "source\tother"},
                    new String[]{"build\tb", "build\told"},
                    new String[]{"shard\t1/8", "shard\t2/8"},
                    new String[]{"status\tpassed", "status\tfailed"},
                    new String[]{"status\tpassed", "status\tinterrupted"},
                    new String[]{"result\tjx\tcase-1\tpassed\n", ""},
                    new String[]{"result\tjx\tcase-1\tpassed", "result\tjx\tcase-1\ttimedOut"},
                    new String[]{"case-1", "case-2"})) {
                Files.writeString(receipt, original.replace(mutation[0], mutation[1]));
                reject(mutation[0], () -> Conformance.validateSet(build, "b", scratch, expected));
            }
            Files.writeString(receipt, original + "result\tjx\tcase-1\tpassed\n");
            reject("duplicate test", () -> Conformance.validateSet(build, "b", scratch, expected));
            Files.writeString(receipt, original);
            Files.writeString(scratch.resolve("duplicate.tsv"), original);
            reject("extra shard", () -> Conformance.validateSet(build, "b", scratch, expected));
            Files.delete(scratch.resolve("duplicate.tsv"));
            Files.delete(receipt);
            reject("missing shard", () -> Conformance.validateSet(build, "b", scratch, expected));
            Files.writeString(receipt, original);
            Files.writeString(scratch.resolve("shard-1.zip"), "changed blob");
            reject("changed blob", () -> Conformance.validateSet(build, "b", scratch, expected));
            Files.writeString(scratch.resolve("shard-1.zip"), "blob 1");
            Set<String> larger = new HashSet<>(expected);
            larger.add("reference\tforgotten-case");
            reject("omitted suite case", () -> Conformance.validateSet(build, "b", scratch, larger));
            Conformance.require(Conformance.validateSet(build, "b", scratch, expected).size() == 8, "Restored set must pass");
            Path verdict = scratch.resolve("verdict.tsv");
            reject("missing merge verdict", () -> Conformance.validateVerdict(verdict, build, "b"));
            String accepted = "format\tjx-conformance-verdict-v1\nrun\trun-one\nbuild\tb\nstatus\tpassed\n";
            Files.writeString(verdict, accepted);
            Conformance.validateVerdict(verdict, build, "b");
            for (String invalid : List.of(accepted.replace("passed", "failed"), accepted.replace("run-one", "old-run"),
                    accepted.replace("build\tb", "build\told-build"), accepted + "status\tpassed\n")) {
                Files.writeString(verdict, invalid);
                reject("rejected or stale merge verdict", () -> Conformance.validateVerdict(verdict, build, "b"));
            }
            Files.writeString(verdict, accepted);
            Conformance.validateVerdict(verdict, build, "b");
            System.out.println("PASS: shard aggregation rejects mixed commits/inventories/tools, stale blobs, missing/duplicate/cancelled shards and omitted tests; restored baseline passes");
        } finally {
            try (var files = Files.walk(scratch)) {
                for (Path file : files.sorted(Comparator.reverseOrder()).toList()) Files.delete(file);
            }
        }
    }

    private static void reject(String name, Checked check) throws Exception {
        try { check.run(); }
        catch (IllegalStateException expected) { return; }
        throw new AssertionError("Invalid aggregation accepted: " + name);
    }
}
