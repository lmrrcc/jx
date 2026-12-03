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
            Path witnesses = directory.resolve("interactions.tsv");
            String originalWitnesses = Files.readString(witnesses);
            List<String> witnessLines = originalWitnesses.lines().toList();
            String[] witness = witnessLines.get(1).split("\t", -1);
            String witnessedPair = GenerateInteractions.pair(witness[1], witness[2]);
            String assessedWitness = lines.stream().skip(1)
                    .filter(line -> line.startsWith(witnessedPair + "\t")).findFirst().orElseThrow();
            Files.writeString(assessments, original + lines.get(1) + "\n");
            reject(scratch, "duplicate pair assessment");
            String[] row = assessedWitness.split("\t", -1);
            row[1] = "not-applicable";
            row[3] = row[4] = row[5] = row[6] = "-";
            Files.writeString(assessments, original.replace(assessedWitness, String.join("\t", row)));
            reject(scratch, "inapplicable pair retaining witnesses");
            row = assessedWitness.split("\t", -1);
            row[5] = "client";
            row[6] = "-";
            Files.writeString(assessments, original.replace(assessedWitness, String.join("\t", row)));
            reject(scratch, "unexplained omitted modes");
            row = assessedWitness.split("\t", -1);
            row[4] = "-";
            Files.writeString(assessments, original.replace(assessedWitness, String.join("\t", row)));
            reject(scratch, "missing counterexample");
            Files.writeString(assessments, original);

            // Assessment precedes execution in the approved campaign. Removing a
            // pair's witnesses must keep its contract valid without inventing evidence.
            List<String> withoutWitnesses = witnessLines.stream().filter(line -> {
                String[] cells = line.split("\t", -1);
                return !GenerateInteractions.pair(cells[1], cells[2]).equals(witnessedPair);
            }).toList();
            Files.write(witnesses, withoutWitnesses);
            expectUnwitnessed(scratch, witnessedPair, "applicable");
            row = assessedWitness.split("\t", -1);
            row[1] = "not-applicable";
            row[2] = "Test fixture exclusion with no executable witness";
            row[3] = row[4] = row[5] = row[6] = "-";
            Files.writeString(assessments, original.replace(assessedWitness, String.join("\t", row)));
            expectUnwitnessed(scratch, witnessedPair, "not-applicable");
            Files.writeString(witnesses, originalWitnesses);
            Files.writeString(assessments, original);
            if (!valid.equals(GenerateInteractions.generate(scratch))) throw new AssertionError("Restored inventory differs");
            System.out.println("PASS: inventory rejects replacement/expanded baselines, duplicate assessments, improper non-applicability, missing counterexamples and mode omissions");
            System.out.println("PASS: unwitnessed contracts and reasoned exclusions remain valid without executable evidence");
        } finally {
            try (var files = Files.walk(scratch)) {
                for (Path file : files.sorted(Comparator.reverseOrder()).toList()) Files.delete(file);
            }
        }
    }
    private static void expectUnwitnessed(Path root, String pair, String applicability) throws Exception {
        String[] row = GenerateInteractions.generate(root).lines().skip(1)
                .filter(line -> line.startsWith(pair + "\t")).findFirst().orElseThrow().split("\t", -1);
        if (!row[4].equals(applicability) || !row[8].equals("-"))
            throw new AssertionError("Unwitnessed " + applicability + " assessment changed state or gained evidence");
    }
    private static void reject(Path root, String operation) throws Exception {
        try { GenerateInteractions.generate(root); }
        catch (IllegalArgumentException expected) { return; }
        throw new AssertionError("Accepted " + operation);
    }
}
