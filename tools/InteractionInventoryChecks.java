import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;

/** Real generator rejection checks for denominator and assessment manipulation. */
final class InteractionInventoryChecks {
    private InteractionInventoryChecks() {}
    static void run() throws Exception {
        Path scratch = Files.createTempDirectory("jx-interaction-inventory-");
        try {
            Path directory = scratch.resolve("tests/conformance");
            Files.createDirectories(directory);
            for (String name : List.of("baseline-features.tsv", "baseline-features.sha256", "pair-assessments.tsv", "interactions.tsv")) {
                Files.copy(Path.of("tests/conformance", name), directory.resolve(name));
            }
            String valid = GenerateInteractions.generate(scratch);
            if (!valid.equals(Files.readString(GenerateInteractions.INVENTORY))) throw new AssertionError("Real generator changed in isolation");
            Path features = directory.resolve("baseline-features.tsv");
            String snapshot = Files.readString(features);
            Files.writeString(features, snapshot + "react:futureCapability\tstate\n");
            reject(scratch, "expanded baseline");
            Files.writeString(features, snapshot.replace("react:useState\t", "react:futureState\t"));
            reject(scratch, "equal-size baseline replacement");
            Files.writeString(features, snapshot.replace("react:useState\tstate", "react:useState\tdom"));
            reject(scratch, "changed frozen baseline family");
            Files.writeString(features, snapshot);
            Path assessments = directory.resolve("pair-assessments.tsv");
            String original = Files.readString(assessments);
            List<String> lines = original.lines().toList();
            Files.writeString(assessments, original + lines.get(1) + "\n");
            reject(scratch, "duplicate pair assessment");
            String[] row = lines.get(1).split("\t", -1);
            row[1] = "not-applicable";
            row[3] = row[4] = row[5] = row[6] = "-";
            Files.writeString(assessments, original.replace(lines.get(1), String.join("\t", row)));
            reject(scratch, "inapplicable pair retaining witnesses");
            row = lines.get(1).split("\t", -1);
            row[6] = "-";
            Files.writeString(assessments, original.replace(lines.get(1), String.join("\t", row)));
            reject(scratch, "unexplained omitted modes");
            row = lines.get(1).split("\t", -1);
            row[4] = "-";
            Files.writeString(assessments, original.replace(lines.get(1), String.join("\t", row)));
            reject(scratch, "missing counterexample");
            Files.writeString(assessments, original);
            if (!valid.equals(GenerateInteractions.generate(scratch))) throw new AssertionError("Restored inventory differs");
            System.out.println("PASS: inventory rejects replacement/expanded baselines, duplicate assessments, improper non-applicability, missing counterexamples and mode omissions");
        } finally {
            try (var files = Files.walk(scratch)) {
                for (Path file : files.sorted(Comparator.reverseOrder()).toList()) Files.delete(file);
            }
        }
    }
    private static void reject(Path root, String operation) throws Exception {
        try { GenerateInteractions.generate(root); }
        catch (IllegalArgumentException expected) { return; }
        throw new AssertionError("Accepted " + operation);
    }
}
