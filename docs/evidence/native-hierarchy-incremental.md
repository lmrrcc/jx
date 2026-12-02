# Incremental native hierarchy candidate maintenance

R-28-02b follow-up on `398db36`, measured on 26 November 2026 with
IntelliJ `IU-261.25134.95`, JBR `25.0.3+9-b329.124`, macOS `26.5.1`, ARM64.
This removes repeated declaration scans of unchanged JX files from hierarchy
candidate maintenance. It does not make the compiler projection incremental or
close the remaining native Java editing categories.

## Reproduction and change

The prior project-wide candidate cache depended on every PSI modification.
After each of five one-file unsaved JX edits, and each of five unrelated Java
edits, a completed native `DirectClassInheritorsSearch` scanned all **100 JX
declaration trees**. The two regression tests failed on the exact scan counts;
their native query results already remained correct.

`JxHierarchyCandidates` is a project-owned service. Each file summary retains
only its immutable authored source, lexical superclass names and declaration
count. It retains no PSI or resolved Java relationship. On JX, VFS, project-root
or indexing-state invalidation, the aggregate compares current source snapshots,
scans changed/new files and removes deleted/out-of-scope files. An unrelated Java
edit does not invalidate the lexical candidate keys. A completed query always
reacquires the original injected Java declarations in the matching files and
calls native `PsiClass.isInheritor`; cached names are not evidence of inheritance.
An authored sibling's regenerated projection cannot leave a retained stale PSI
pointer or source offset.

The existing projection bounds still apply: 10,000 files, 4 Mi characters per
file and 64 Mi source characters per project snapshot. Candidate summaries have
a separate 100,000-declaration bound; exceeding it logs a warning and leaves the
remaining files outside discovery. Publication replaces the project-owned map
only after a completed rebuild. Cancellation or failure does not publish a
partial map. There is no global project registry, listener or background job;
project disposal releases the service and its caches. Read actions own access;
short publication locks do not cover PSI traversal or callbacks.

The service still enumerates the bounded snapshot when the aggregate invalidates.
The compiler's existing module projection can still reproject unchanged siblings
after a JX edit. The scan counter specifically counts candidate-maintenance
visits to original injected Java declaration trees, not all internal SDK parses,
source comparisons, compiler passes or the matching-file traversal required for
the final native relationship check. This distinction is part of the evidence.

## Executable evidence

The six new SDK tests prove:

- All five one-file JX edits scan exactly that file (**100 → 1**); all five
  unrelated Java edits scan no JX files (**100 → 0**). Each query asserts its
  actual original Java/JX class results, not just the instrumentation.
- Changing a Java base's package while retaining its simple name invalidates the
  native relationship without rescanning JX summaries; reverting restores it.
- File rename, deletion and addition update discovery without rescanning peers.
- A cancelled scan propagates cancellation; the next query retries the changed
  file and sees the new relationship.
- The executor contributes no results while indexing; a source edit made during
  that interval is discovered on return to smart mode.

The complete SDK run passes **152 tests in 30 suites**, zero failures/errors/skips.
It includes the original native Java/JX hierarchy controls, exact PSI identity,
real gutter clicks/caret positions and two-module visibility before/after adding
a dependency. No gutter option, inspection or verifier criterion was disabled.

The combined SDK/build/Plugin Verifier command completed in **1 minute 30 seconds**.
Plugin Verifier **1.411** reports compatibility with `IU-261.25134.95`, no internal
API usages, and the unchanged **16 deprecated / 19 experimental** usages. These
warnings and the exact IDE pin remain compatibility constraints. Package
verification confirms that the ZIP bundles the existing qualified compiler and
language-server JARs byte-for-byte; no Maven rebuild was needed for this adapter
change. The ZIP SHA-256 is
`8a7e696f09915e6439f1c761afbc04386317064805845cff8293fcff86bebe44`.

`CheckBaseline`, `CheckAgentSetup` and `git diff --check` also pass. They are
structural checks, not additional runtime evidence.

## Measurements and limits

Raw query samples include both timing and scan count:
[JX before](native-hierarchy-jx-before.tsv),
[JX after](native-hierarchy-jx-after.tsv),
[Java before](native-hierarchy-java-before.tsv),
[Java after](native-hierarchy-java-after.tsv).
Times are completed native queries after committing an unsaved editor document;
they exclude the edit itself. The before run is the isolated RED test; the after
run is the complete SDK suite, with different JVM warmup and shared-machine load.

| Edit | Before scans per sample | After scans per sample | Before observed range | After observed range |
| --- | ---: | ---: | ---: | ---: |
| One of 100 JX files | 100 | 1 | 68.6–129.0 ms | 40.4–64.5 ms |
| Unrelated Java file | 100 | 0 | 47.0–104.6 ms | 31.3–40.3 ms |

These five-sample ranges are not a controlled latency speedup, a GA percentile
budget or cold IDE startup evidence. The reduction in declaration scans is the
deterministic regression assertion. Remaining full-query latency and module
projection work require separate profiling; the reported values are not hidden
behind warm-cache samples.

The unchanged [30-sample warm probe](native-hierarchy-incremental-warm.tsv) also
passes: native query with no matching JX child p50/p95 **0.0053/0.0126 ms**;
with a real JX child **0.0358/0.0454 ms**. The latter is slightly more work than
the prior pointer cache because it reacquires and checks current PSI. First
queries after projection and adding a JX child were **37.5 ms** and **41.0 ms**.
These are one-machine SDK micro-measurements, not product responsiveness claims.

Reproduce from `tooling/intellij`:

```sh
./gradlew --no-daemon '-PideaLocalPath=/Applications/IntelliJ IDEA.app' \
  test --tests jx.intellij.JxIncrementalHierarchyTest \
  --tests jx.intellij.JxInheritanceTest --tests jx.intellij.JxJavaGutterModuleTest
./gradlew --no-daemon '-PideaLocalPath=/Applications/IntelliJ IDEA.app' \
  test buildPlugin verifyPlugin
```

The full publication gate and CI Verify remain separate. R-28-02b stays partial;
this slice changes no VS Code, framework runtime or browser hot-reload behavior.
