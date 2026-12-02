package jx.maven;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import jx.compiler.DevelopmentTextPlan;

/** Coordinator-owned baseline. Only a successfully published, compiled structure can be patched. */
final class DevelopmentTextUpdates {
    record Candidate(DevelopmentSnapshot snapshot, DevelopmentTextPlan plan) {}
    private final Path root;
    private Candidate accepted;
    DevelopmentTextUpdates(Path root) { this.root = root.toAbsolutePath().normalize(); }

    Candidate read(DevelopmentSnapshot snapshot) throws IOException {
        try { return read(snapshot, GenerationService.readSources(root)); }
        catch (NoSuchFileException atomicSave) { return null; }
    }
    Candidate read(DevelopmentSnapshot snapshot, List<jx.compiler.SourceFile> sources) throws IOException {
        var expected = snapshot.files().keySet().stream().filter(this::source).collect(java.util.stream.Collectors.toSet());
        if (!expected.equals(sources.stream().map(s -> s.path()).collect(java.util.stream.Collectors.toSet()))) return null;
        for (var file : sources) if (!Objects.equals(snapshot.files().get(file.path()),
                DevelopmentSnapshot.hash(file.content().getBytes(StandardCharsets.UTF_8)))) return null;
        return DevelopmentTextPlan.analyze(sources).map(plan -> new Candidate(snapshot, plan)).orElse(null);
    }
    boolean compatible(Candidate next) {
        if (accepted == null || next == null || !accepted.plan().structure().equals(next.plan().structure())) return false;
        var previousOther = new HashMap<>(accepted.snapshot().files()); previousOther.keySet().removeIf(this::source);
        var nextOther = new HashMap<>(next.snapshot().files()); nextOther.keySet().removeIf(this::source);
        return previousOther.equals(nextOther);
    }
    void accept(Candidate candidate) { accepted = candidate; }
    private boolean source(Path path) { return path.startsWith(root) && path.toString().endsWith(".jx"); }
}
