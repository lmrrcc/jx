# Deferred hook snapshots — R-27-13

6 December 2026. This consumer targets ten individually assessed relationships
with `useDeferredValue`, retaining their required client, hydration and lazy
modes. Static mode compares initial markup only. Registration and isolated
probes supply no qualification credit; the complete coherent matrix is required.

## Consumer ownership

`combined-deferred-hooks` has independent native React and Java/.jx consumers.
Two scoped owners each call one custom hook twice. Each call owns urgent state,
reducer edits and a selected controlled request. An immutable selection includes
that request, current Context policy and current external store snapshot. Its
deferred preview can retain the preceding committed selection while urgent inputs
remain responsive.

Request allocation happens in an event, never rendering. The existing bounded
`SnapshotTasks` helper separates disposable consumers from controlled transports.
The hook reads the deferred consumer promise through real `use`/`Hooks.use`,
finishes it in a committed effect and disposes its lifetime on removal. No new
public scheduling or cancellation API is introduced.

The native characterization initially rejected an assumption that the resolved
peer preview would commit while FIRST remained blocked. Actual native behavior
retains the old previews until FIRST also resolves. The revised probe asserts
this coordination, then verifies that all final previews use the latest inputs,
not the inputs captured when their request began. The first failed assumption is
retained in `jx-r27-deferred-native-probe.log`; the passing primitive confirmation
and incremental receipt are `jx-r27-deferred-native-probe-confirmation.log` and
`jx-r27-deferred-native-probe.json`.

## Observable contracts

| Witness | Shared observation |
| --- | --- |
| `deferred-hook-custom` | Repeated calls preserve distinct urgent drafts and committed previews through blocked readiness, removal, remount and scoped recovery. |
| `deferred-hook-callback` | The visible preview invokes its committed callback until selected readiness commits; late superseded work cannot restore an obsolete action. |
| `deferred-hook-debug` | Official native inspection labels both current input and committed preview for both calls, without settling requests or changing resources. |
| `deferred-hook-event` | An unchanged observer reports current urgent input and the previous preview while blocked, then the selected preview after commitment. |
| `deferred-hook-insertion` | Urgent edits retain the exact committed stylesheet; selected readiness replaces it and obsolete work installs no CSS. |
| `deferred-hook-reducer` | Urgent reducer actions accumulate while preview work waits and survive its commit without crossing call ownership. |
| `deferred-hook-store` | Live readers receive immutable publications while the preview retains its earlier snapshot, then selected release adopts current data. |
| `deferred-hook-attributes` | `aria-busy` follows current/preview inequality while `data-preview` retains committed data; both agree after release. |
| `deferred-hook-mouse` | Actual selection and editing clicks remain urgent and their changes survive deferred commitment. |
| `deferred-hook-style` | Computed inline opacity marks retained old content stale and changes to fresh with the selected committed preview. |

The diagnostic formats a ref populated during layout, independently verified
against DOM, computed CSS and Effect Event notifications. The tests attach the
unmodified official inspector; they do not synthesize labels or invoke formatters.

The complete scenario uses ten controlled requests: three reversed completions,
a later updated request, removal and a fresh owner, rejection and scoped recovery,
then supersession and replacement. Assertions include retained and replaced DOM
and stylesheet identities, stable observer counts, ignored late transports and
final zero owners, consumers, transports, readers, observers and styles.

Six concrete mutation candidates remove deferral, retain an obsolete callback,
replace the Effect Event with a captured callback, omit consumer cancellation, mark old
content fresh, and retain an obsolete insertion sheet. Compilation, relevant
assertion detection, and complete baseline/restoration remain required. A timeout,
compiler error or infrastructure failure is never a successful detection.

## Verification status

The primitive native probe passes with both real custom-hook diagnostic labels
checked in four phases and complete cleanup. The full shared native scenario then
passes in 4.5 seconds (3.1 seconds for the test), using the configured 20-second
deadline and zero retries. Its isolated harness executes the real shared
assertions but has no qualification reporter. Receipt:
`jx-r27-deferred-native-full.log`.

The eight-module Maven reactor passes in 58.827 seconds through actual javac and
TeaVM compilation (`jx-r27-deferred-build.log`). All **16 focused outcomes** then
pass in 29.4 seconds across independent React/JX client, hydration, static and
lazy modes, including the preceding transition consumer. Receipt:
`jx-r27-deferred-focused.log`. Native and integrated checks use two configured
workers and zero retries; each test retains its 20-second deadline.

Inventory and instruction/link checks pass. The baseline ledger check correctly
reported the ten new witness result rows as missing before coherent execution;
they were not manually marked passed. The mutation runner's declaration,
classification and process-boundary checks pass. The initial full JX mutation
baseline passes 616 checks and 112 mode exclusions / 728 outcomes in 3.6 minutes.

Review rejected the initial owner-disposal mutant as teardown evidence: omitting
the entire cleanup prevents Strict Mode's initial setup replay, and the visible
failure is a missing initial control after the fixture's ownership guard rejects
duplicate activation. Although the runner classifies that failed expectation as
an assertion kill, it does not establish the intended pending-consumer invariant.
The replacement mutant omits only `SnapshotTasks` consumer cancellation; normal
activation/disposal counting remains intact so the removed consumer must be
detected directly by the resource audit.

The first campaign completes full restoration: **616 checks and 112 declared
mode exclusions / 728 outcomes in 3.3 minutes**. Five meaningful detections are
accepted from that run; the rejected startup candidate supplies no teardown
credit. Receipt: `jx-r27-deferred-mutations.log`, retained scratch
`jx-mutation-10082461318723435171`, with separate baseline, each mutant and restored
logs. All three interactive modes fail the intended assertions for these five
mutants; static markup passes.

| Accepted mutant | Actual observation |
| --- | --- |
| `deferred-hook-urgent-preview` | The current input remains `initial/alpha:2` when the first selected `FIRST/alpha:2` must already be urgent. |
| `deferred-hook-stale-callback` | The visible action reports its initial snapshot after FIRST commits with the latest alpha policy, edits and store. |
| `deferred-hook-stale-event` | Notifications keep initial urgent values for all four calls while the current inputs have advanced. |
| `deferred-hook-fresh-style` | Computed opacity is `1` while the retained old preview must be marked stale at `0.5`. |
| `deferred-hook-sheet-retained` | The original stylesheet remains attached after selected commitment must have replaced it. |

A repeated supervisor self-check initially cannot enumerate child processes
because sandbox `sysctl` access is denied. The unchanged check passes with the
required process permissions; no timing or source change is made. Receipts:
`jx-r27-deferred-runner-check.log` and
`jx-r27-deferred-runner-check-confirmation.log`.

The replacement campaign's full baseline passes **616 checks and 112 mode
exclusions / 728 outcomes in 3.3 minutes**. The compiled
`deferred-hook-consumer-retained` mutant reaches the actual removal audit in all
three interactive modes: expected `owners=2;consumers=0;transports=1`, observed
`owners=2;consumers=1;transports=1`, with balanced remaining store readers and
observers. Static markup passes. Full restoration then passes **616 checks and
112 mode exclusions / 728 outcomes in 3.6 minutes**, and the process exits zero.
This accepts the sixth relevant assertion detection; the discarded initial
candidate remains excluded. Receipt:
`jx-r27-deferred-consumer-mutation.log`, scratch
`jx-mutation-3565804828556505331`.

All six final registered mutants compile and fail the intended assertions, with
zero survivors or unusable outcomes. Both campaigns retain complete passing JX
baseline/restoration and every baseline mode for each selected mutant. These
JX-only executions add no interaction coverage.

## Coherent matrix

After a fresh eight-module build in 1 minute 39 seconds, all eight coherent shards
pass **1,233 checks and 223 declared mode exclusions / 182 cases / 1,456 outcomes**.
The result is **271/6,328 qualified pairs**, ten more than PR108's accepted 261,
with **5,255 missing, zero failed and 802 individually excluded**. Comparison
against the accepted commit confirms all 181 previous case rows and all 261
previous witness rows are byte-for-byte unchanged; the only additions are this
one case and its ten witnesses. Static markup supplies no interaction credit.

This pre-commit run is `5a40692f-e4fe-4789-91dc-ac44fd8c893e`, based on
`bede6881a41c5e3658fe95e4f5b478db8cf6c348` plus working source digest
`4f5fba34cbdf282fca6eed3f6574158fff033dbcce3e1f1a37f8cdd5f747784a`, including
the preserved user edit. Its inventory digest is
`891e5fabb44e78b97540a7f9b6c7fffddb8776ae4e154232b75b455271e268a5`, tools
`95b218cdef0cf837606fe8dcce7be24840451a0fb26bee903f01403d28ca47d1`, and build
`1a8b2683714167fffd8809aeeefdc849b2d93531e42768434747e2e1ffc2f94d`.
Receipt: `jx-r27-deferred-matrix.log`.

## Accepted delivery

[PR109](https://github.com/lmrrcc/jx/pull/109) merged on 7 December as
`ec7ff0fbc456102f496fd06aad05af515de25239`. The tested head was
`729db5462a02f33b209f696ebf1637c2654030e0`; both trees are
`44da7053af5a9c0a81ee60b954cbdc833b3970b0`. All **41 local Verify steps pass
in 1,231 seconds**, followed by green [push Verify](https://github.com/lmrrcc/jx/actions/runs/47772072106)
and [PR Verify](https://github.com/lmrrcc/jx/actions/runs/47772443953), including
all eight shards and `framework`.

The local exact-commit run is `1ca4072d-eb73-4929-b34f-3552a3157a13`, source
`51a300de9aab0a802cb85baf83fc48948c66523b25527ac5ede34e5f33c8816f`, unchanged
inventory `891e5fabb44e78b97540a7f9b6c7fffddb8776ae4e154232b75b455271e268a5`,
tools `95b218cdef0cf837606fe8dcce7be24840451a0fb26bee903f01403d28ca47d1`
and build `6e5197c6cb8532691a88965fa35eddb56f1f6c75ac89363661b3831d252dd1ce`.
The CI report has the same source, inventory and 271 qualified / 5,255 missing /
zero failed / 802 excluded counts. Its test merge is
`ddac3772dafb1626c5c5cc1fb003cde7f27fd197`, run
`d43849e8-5054-4dd1-80cb-f32d7e9c5bde`, tools
`f2bf4ad9269d56e16d13f0ef64e0eef66528f16fc988244e22c2d3dc90984eaf` and build
`6d6f6d3c2284aa76c9a3f721858ec61b0d775ac316aad3471e7112503e22031f`.

An earlier exact-commit local run failed three existing native lazy tests during
documented macOS suspension. Its artifacts remain separate. All three unchanged
tests subsequently passed in isolation, followed by the complete gate above with
original individual deadlines and zero retries. Receipts:
`jx-r27-deferred-push-confirmation.log` and `jx-r27-deferred-gate-diagnosis.md`.

The explicit 98% aggregation of the successful complete run correctly fails solely
because 271 remains below 6,202 (`jx-r27-deferred-98-gate.log`). The unrelated
`App.jx` edit stays outside the delivered commit. R-27 and broader GA gates remain
open; 271 is the accepted intermediate baseline.
