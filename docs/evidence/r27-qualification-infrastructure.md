# R-27 fixed interaction inventory and execution gates

The approved target is **6,202 qualified pairs out of 6,328**, from a frozen
113-feature baseline. This change adds **zero feature-pair claims**. It does not
complete R-27 or its applicability census: 157 pairs have existing observable
contracts and 6,171 still need individual review and executable evidence.

## Inventory and obligations

`tests/conformance/baseline-features.tsv` freezes the feature IDs and their scenario
families. Its checked digest prevents accidental substitution. New features need
a separate matrix; changing the live conformance ledger does not change this target.

`tools/GenerateInteractions.java` deterministically enumerates every unordered pair
in `tests/conformance/pair-inventory.tsv`. It combines the manually reviewed
`pair-assessments.tsv` with the executable witness register `interactions.tsv`.
The 157 existing assessments retain their behavioral claims and add concrete
counterexamples and separate mode-exclusion reasons. Generation creates no new
equivalence, exclusion or qualified status.

Unreviewed pairs are `unassessed`, not `not-applicable`. Both stay in the fixed
denominator and earn no credit. A non-applicable pair must have an individual
reason, no witness and no execution-mode claims. An applicable pair requires an
observable contract, a counterexample and a requirement or exclusion reason for
every mode. All registered witnesses are mandatory, including multiple witnesses
for the same pair. Required pair modes cannot be weakened by a witness declaring
fewer modes.

Regenerate after reviewing assessments or adding witnesses:

```sh
java tools/GenerateInteractions.java --write
java tools/GenerateInteractions.java --check
```

## Evidence accounting

The reporter requires a successful named interaction step containing a completed
Playwright `expect` assertion, its attempt-local marker, and a passing enclosing
test. Empty blocks, skipped assertion phases, caught failed expectations, missing
markers, unknown markers, duplicate results, retries and later test failures
cannot earn credit. Multiple assertion phases for one witness still execute;
the helper emits one marker per witness per attempt. Each pair is counted once
and requires every witness on both React and JX in all of its required modes.

The report always separates qualified, missing, failed and not-applicable pairs.
The runtime-generated residual list and summary are written under
`tests/conformance/target/qualification/`. Versioned result tables remain golden
execution records; `BENCH_UPDATE=1` can update them only after a complete successful
run. It does not waive assertions, completeness or the qualification threshold.

```sh
npm run test:bench
npm run qualify:interactions
```

The first command builds and verifies the current registered evidence. The second
additionally requires at least 6,202 qualified pairs and no unassessed pairs. It is
expected to fail while the campaign remains incomplete. A passing ordinary Verify
run is not a claim that the 98% target has been met.

## Shared verification and sharding

`tools/verify-steps.tsv` is the single command definition for CI and the local push
gate. `tools/Verify.java` dispatches its prepare, checks, shard and aggregate phases.
The existing Maven, runtime, application, RSC, Server Function, hot-update, packaging
and fresh-consumer checks remain required. Local execution runs all eight shards
sequentially with two workers each. CI permits at most four concurrent shards and
retains `framework` as the final required check over all jobs.

Before compilation, `Conformance begin` records the commit, the source-tree content
digest (including local modifications), inventory, lockfile, version manifest,
installed package versions, Java, Node, OS and Chrome versions. `seal` rejects changed
inputs, hashes the artifact file set and packages one build archive. Every shard
verifies that archive's provenance and content before use. No test shard rebuilds
the Java or browser artifacts.

Each shard writes a Playwright blob and a receipt listing selected tests, actual
outcomes, run ID, shard index and provenance. The Java aggregator independently
collects the complete suite, requires exactly eight matching receipts and blobs,
rejects missing/duplicate tests and changed blobs, then uses Playwright's supported
`merge-reports` command. The merged reporter also compares blob outcomes with the
receipts and enforces the full golden matrix. Missing, cancelled, stale or mixed
results fail the protected check.

The implementation uses Playwright's public
[sharding and blob merge workflow](https://playwright.dev/docs/test-sharding),
not a custom test scheduler. Assertions survive blob merging as public test-result
steps. Since the merge command may exit zero after a custom reporter rejects the
run, aggregation also requires a fresh successful reporter verdict tied to the
run and build. A successful bounded polling expectation is one assertion; its
unsuccessful internal samples are not separate test failures. Shard receipts are
consistency checks within the trusted CI run, not a
cryptographic attestation against a malicious runner.

## Regression and mutation checks

Reporter tests cover artificial marker credit, multiple witnesses, failures after
markers, stale retry annotations, omitted modes and qualification-gate bypasses.
Java checks exercise the actual inventory and receipt parsers with replaced
baselines, duplicate assessments, improper exclusions, stale provenance,
modified blobs, missing shards, duplicates and incomplete suite unions.

```sh
node --test tests/conformance/report.test.js tests/conformance/interaction-report.test.js tests/conformance/shard-report.test.js
java tools/Conformance.java --check
java tools/MutateInteractionEvidence.java
java tools/MutateBench.java --check
```

Eight evidence mutations remove mandatory-witness conjunction, assertion-step proof,
enclosing-case success, required-mode checks, shard provenance or the baseline
fingerprint, or accept a failed merge verdict or a test deadline as a kill.
Each must fail via assertions after a passing baseline and must pass
again after restoration. Their machine-readable results include target source
digests in `target/interaction-evidence-mutations.tsv`.

The browser mutation runner also now rejects test/operation timeouts and plain
fixture exceptions as kills, requires explicit assertion failures, and rebuilds
and checks restored sources before accepting its campaign results.

The initial unsharded validation exposed two 20-second hydration timeouts (1,183
passing cells, 223 exclusions). Both cases then passed with the same settings in
the focused diagnostic run. The repeated-marker scenarios passed all 16 cells
with the stricter assertion-step reporter. These diagnostic runs do not replace
the final complete sharded run or Verify on the delivered commit.

The eight-shard integration subsequently executed all **1,185 checks with 223
declared mode exclusions across 176 cases** successfully. Diagnostic replay with
the corrected polling-step interpretation preserves **157/6,328 pairs** and both
golden result tables exactly. It also reproduced the merge CLI's zero exit after
reporter rejection, now guarded by the explicit verdict and its mutation check.
These are infrastructure validation results; final acceptance still requires the
complete shared Verify gate and CI on the delivered commit.
