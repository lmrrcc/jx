import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** Deterministic R-27 inventory. Enumeration never creates behavioral evidence. */
public final class GenerateInteractions {
    static final Path DIRECTORY = Path.of("tests/conformance");
    static final Path FEATURES = DIRECTORY.resolve("baseline-features.tsv");
    static final Path ASSESSMENTS = DIRECTORY.resolve("pair-assessments.tsv");
    static final Path INVENTORY = DIRECTORY.resolve("pair-inventory.tsv");
    static final String HEADER = "pair\tfeature-a\tfeature-b\tfamily\tapplicability\trationale\tcontract\tcounterexample\twitnesses\trequired-modes\tmode-exclusions\n";
    static final int FEATURE_COUNT = 113;
    static final int PAIR_COUNT = 6328;
    static final Set<String> MODES = Set.of("client", "hydrate", "static", "lazy");

    private GenerateInteractions() {}

    public static void main(String[] args) throws Exception {
        if (args.length != 1 || !Set.of("--check", "--write").contains(args[0])) {
            throw new IllegalArgumentException("Usage: java tools/GenerateInteractions.java --check | --write");
        }
        String generated = generate(Path.of("."));
        if (args[0].equals("--write")) Files.writeString(INVENTORY, generated);
        else if (!Files.exists(INVENTORY) || !Files.readString(INVENTORY).equals(generated)) {
            throw new IllegalStateException("Pair inventory differs; run java tools/GenerateInteractions.java --write");
        }
        if (args[0].equals("--check")) InteractionInventoryChecks.run();
        System.out.println("PASS: fixed R-27 baseline: " + FEATURE_COUNT + " features, " + PAIR_COUNT
                + " pairs; inventory sha256=" + digest(generated));
    }

    static String generate(Path root) throws Exception {
        List<String[]> featureRows = table(root.resolve(FEATURES), "feature\tfamily");
        Map<String, String> features = new TreeMap<>();
        for (String[] row : featureRows) {
            require(row[0].matches("[a-z][a-z0-9/-]*:[A-Za-z][A-Za-z0-9_-]*"), "Invalid baseline feature " + row[0]);
            require(Set.of("state", "concurrency", "identity", "dom", "boundaries", "server", "utilities").contains(row[1]),
                    "Invalid feature family " + row[1]);
            require(features.putIfAbsent(row[0], row[1]) == null, "Duplicate baseline feature " + row[0]);
        }
        require(features.size() == FEATURE_COUNT, "The approved baseline has exactly 113 features");
        // The snapshot is independent of later supported/equivalent additions to the live ledger.
        String expected = Files.readString(root.resolve(DIRECTORY.resolve("baseline-features.sha256"))).strip();
        require(expected.matches("[a-f0-9]{64}") && expected.equals(digest(Files.readString(root.resolve(FEATURES)))),
                "The frozen feature snapshot changed; later features need a separate matrix");

        Map<String, List<String[]>> witnesses = new TreeMap<>();
        Set<String> witnessIds = new HashSet<>();
        for (String[] row : table(root.resolve(DIRECTORY.resolve("interactions.tsv")), "id\tfeature-a\tfeature-b\tcase\tmodes\tbehavior")) {
            require(features.containsKey(row[1]) && features.containsKey(row[2]) && row[1].compareTo(row[2]) < 0,
                    "Witness outside the fixed baseline or noncanonical: " + row[0]);
            require(witnessIds.add(row[0]), "Duplicate witness " + row[0]);
            modes(row[4]);
            witnesses.computeIfAbsent(pair(row[1], row[2]), ignored -> new ArrayList<>()).add(row);
        }

        Map<String, String[]> assessments = new HashMap<>();
        for (String[] row : table(root.resolve(ASSESSMENTS), "pair\tapplicability\trationale\tcontract\tcounterexample\trequired-modes\tmode-exclusions")) {
            require(assessments.putIfAbsent(row[0], row) == null, "Duplicate assessment " + row[0]);
            require(Set.of("applicable", "not-applicable").contains(row[1]), "Invalid applicability " + row[0]);
            if (row[1].equals("not-applicable")) {
                require(!row[2].equals("-") && row[3].equals("-") && row[4].equals("-") && row[5].equals("-") && row[6].equals("-"),
                        "Non-applicability needs an individual reason and cannot claim a contract or mode: " + row[0]);
                require(!witnesses.containsKey(row[0]), "An inapplicable pair has executable witnesses: " + row[0]);
            } else {
                require(!row[3].equals("-") && !row[4].equals("-"), "Applicable pair needs a contract and counterexample: " + row[0]);
                Set<String> required = modes(row[5]);
                Map<String, String> exclusions = new HashMap<>();
                for (String exclusion : row[6].equals("-") ? new String[0] : row[6].split(";", -1)) {
                    String[] parts = exclusion.split("=", 2);
                    require(parts.length == 2 && MODES.contains(parts[0]) && !parts[1].isBlank()
                                    && exclusions.putIfAbsent(parts[0], parts[1]) == null,
                            "Invalid mode exclusion: " + row[0]);
                }
                for (String mode : MODES) require(required.contains(mode) != exclusions.containsKey(mode),
                        "Every mode needs either a requirement or a reason for exclusion: " + row[0] + " " + mode);
                for (String[] witness : witnesses.getOrDefault(row[0], List.of())) {
                    require(required.containsAll(modes(witness[4])), "Witness mode excluded by pair contract: " + witness[0]);
                }
            }
        }

        StringBuilder output = new StringBuilder(HEADER);
        List<String> ids = List.copyOf(features.keySet());
        Set<String> seen = new HashSet<>();
        for (int first = 0; first < ids.size(); first++) {
            for (int second = first + 1; second < ids.size(); second++) {
                String a = ids.get(first), b = ids.get(second), id = pair(a, b);
                seen.add(id);
                String[] assessment = assessments.get(id);
                List<String[]> evidence = witnesses.getOrDefault(id, List.of()).stream().sorted(Comparator.comparing(row -> row[0])).toList();
                String family = features.get(a).equals(features.get(b)) ? features.get(a) : features.get(a) + "+" + features.get(b);
                String registered = evidence.isEmpty() ? "-" : String.join(",", evidence.stream().map(row -> row[0]).toList());
                // Unassessed is deliberately not "not applicable". It remains missing, with no credit.
                List<String> cells = new ArrayList<>(List.of(id, a, b, family));
                if (assessment == null) cells.addAll(List.of("unassessed", "Individual contract review outstanding", "-", "-", registered, "-", "-"));
                else cells.addAll(List.of(assessment[1], assessment[2], assessment[3], assessment[4], registered, assessment[5], assessment[6]));
                output.append(String.join("\t", cells)).append('\n');
            }
        }
        require(seen.size() == PAIR_COUNT && seen.containsAll(assessments.keySet()), "Assessment outside the 6,328 baseline pairs");
        return output.toString();
    }

    static Set<String> modes(String text) {
        Set<String> result = new HashSet<>();
        for (String mode : text.split(",", -1)) require(MODES.contains(mode) && result.add(mode), "Invalid/duplicate mode " + text);
        return Set.copyOf(result);
    }

    static List<String[]> table(Path file, String header) throws IOException {
        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        require(!lines.isEmpty() && lines.getFirst().equals(header), "Invalid header: " + file);
        List<String[]> result = new ArrayList<>();
        int width = header.split("\t", -1).length;
        for (String line : lines.subList(1, lines.size())) {
            String[] row = line.split("\t", -1);
            require(row.length == width && java.util.Arrays.stream(row).noneMatch(String::isBlank), "Invalid row: " + file + " " + line);
            result.add(row);
        }
        return List.copyOf(result);
    }

    static String pair(String first, String second) { return first + "|" + second; }
    static String digest(String value) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
    }
    static void require(boolean condition, String message) { if (!condition) throw new IllegalArgumentException(message); }
}
