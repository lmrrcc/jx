# Native hook inspection — R-27-10

5 December 2026. This tranche follows PR106's accepted 222-pair baseline. It
registers twelve individual `useDebugValue` relationships with custom hooks,
Context descriptors/readers, state, reducers, memoized values/callbacks, effects,
effect events, insertion/layout effects and external stores. Their existing
contracts and required client/hydration/lazy modes remain unchanged. Registration
does not award pair credit; static mode only compares initial HTML.

The old `debug-value` case proved the counter still rendered but never inspected
its label. The new test connects the unmodified official `react-devtools-core`
8.0.0 backend before React starts, selects the mounted component through a real
host node, and sends its native `inspectElement` request. It neither supplies a
hook tree nor invokes formatters itself. The backend is an exact, test-only npm
dependency; build receipts bind its installed bytes as well as the lockfile and
version. It is not bundled into application artifacts or connected to a server.

## Reproduced bridge defect

At V8's normal ten-frame stack limit, native React reports `value: 1` and then
`value: 2`. The JX counter renders and updates, but the official inspector loses
the labels: its stack cannot reach the component through the Java/TeaVM hook
bridge. The strengthened `debug-value` test fails on the unmodified JX artifact
at the label assertion. No timeout or launch failure supplies that reproduction.

`ReactHooks.debugNative` now allows 128 frames for the native `useDebugValue`
call when DevTools is present and the host has a smaller positive, writable
numeric bound. It restores that bound before invoking the application formatter
and in `finally` if no formatter runs. It respects a larger bound and a zero
opt-out. No public API, renderer, hook dispatcher or inspection result is replaced.
Browser assertions cover default/larger/zero bounds, plain and formatted labels,
and a throwing formatter followed by a successful inspection and normal updates.

Native characterization also corrected two proposed test assumptions. DevTools
returns a fresh candidate from `useCallback` while replaying hooks, even though
its internal hook record contains the committed callback. The consumer therefore
labels the action published by its real layout commit, through a retained ref.
Actual callback calls and commit logs verify identity retention and dependency
replacement. A read-only `Error.stackTraceLimit` breaks React's own development
element creation; that unsupported host configuration is not a JX parity claim.

## Observable pair contracts

`combined-debug-inspection` has independent native React and Java/.jx owners.
Each calls the same custom hook twice, with distinct initial state/reducer values.
Separate owners use independent Context scopes and share a bounded external store.
The assertions inspect the actual backend's labels while preserving exact DOM and
stylesheet nodes, resource counts, hook calculations and callback/effect logs.

| Witness | Shared observable behavior |
| --- | --- |
| `debug-custom` | Two calls retain distinct labels and state; updating one leaves the other unchanged. |
| `debug-provider`, `debug-context` | Equal-default Context descriptors remain distinct; nearest, null and changed provider values appear in labels while the sibling retains defaults. |
| `debug-state`, `debug-reducer` | Inspection reports committed values without initialization or dispatch; real updates change both labels and rendered snapshots. |
| `debug-memo` | Inspection reports the cached derivation without recalculation; real state, reducer, policy and store changes update it. |
| `debug-callback` | Inspection formats the published action without invoking it; unrelated state changes preserve its identity and policy replacement changes the labelled callable. |
| `debug-effect`, `debug-store` | Labels follow committed source/snapshot changes without reopening subscriptions; transfer and final unmount close the correct listeners. |
| `debug-event` | Labels reflect actual notifications with current policy; inspection itself delivers none and disconnected owners receive no later events. |
| `debug-insertion`, `debug-layout` | Labels match real CSS and measured geometry; inspection retains exact stylesheet nodes and runs no insertion/layout setup or cleanup. |

A deliberately throwing formatter produces the official inspector's user-error
response. The test checks both expected diagnostics, unchanged resources and host
configuration, then recovery. An unrelated failure is never ignored. Closing the
owners removes every owned stylesheet, subscriber and notification listener.

## Verification status

The native characterization passes all four React modes. The finalized integrated
run passes **sixteen focused outcomes in 18.1 seconds** for the combined consumer
and the existing regression, including both plain and formatted labels, across all
eight React/JX projects. It uses the configured two workers, 20-second test
deadlines and zero retries. Selected Maven compilation/tests pass through `.jx`,
Java, javac and TeaVM in 61 seconds. All **41 reporter checks** and the aggregation
provenance checks pass.

The final scoped mutation campaign **passes**: all three mutants compile and fail
explicit assertions, with zero survivors and zero unusable outcomes. Complete
baseline and restored-source runs pass all four JX projects; restoration accounts
for **604 passing checks and 112 mode exclusions**, all 716 declared outcomes.

| Mutant | Detecting cases |
| --- | --- |
| `debug-stack-truncated` | `combined-debug-inspection`, `debug-value` |
| `debug-formatter-dropped` | `combined-debug-inspection`, `debug-value` |
| `debug-formatter-host-policy` | `combined-debug-inspection` |

The retained scratch receipt is `jx-mutation-6420304085200450115/mutation.log`.
The command exits zero after reporting successful restoration. These JX-only
mutations supply no pair credit by themselves. An initial campaign was stopped during
consumer review to finalize the plain-label regression and assertion reporting;
it supplies no accepted mutation evidence.

Eight coherent shards pass **1,209 checks / 223 mode exclusions / 179 cases**,
covering all 1,432 declared React/JX outcomes. The executed report qualifies
**234/6,328 pairs**, an increase of **twelve**, with **5,292 missing, zero failed
and 802 non-applicable**. The generated golden diff is exactly one case row and
twelve witness rows; every preceding outcome remains unchanged. Static passes
award no inspection/lifecycle pair credit.

The pre-commit run is `8996c566-bd02-429b-9f01-2b0930a9ab7a`, based on
`9de3d4892df884249bd5059cc889df661fea69ab` plus working source digest
`4e92192912127ec14ef6e79d4a6c1c33604ee28330eb8a2fab58e8d1a3284bc1`.
Its inventory digest is
`bac839fda5169ee7026ed7529fb426c21371b4a79725ea167d656cbcd1b8b8be`, and its
tool digest, including the installed official inspector bytes, is
`95b218cdef0cf837606fe8dcce7be24840451a0fb26bee903f01403d28ca47d1`.

## Delivery-gate regression

The first exact-commit gate on `118d2037` stopped at conformance initialization:
the independent verification checkout still had its preceding npm dependencies.
Installing its committed lockfile with `npm ci` corrected that setup. The next
gate passed steps 1–26, then one of 17 hot-reload tests failed after completing
the 105 Java edits: the heading remained `Constant 7` instead of `Renamed 3`.
The retained development log shows the server exited with `NoSuchFileException`
for the removed `Label.java`; the other 16 hot-reload tests passed. This was a
watcher race, not a slow build or justification for a larger timeout.

`Files.walk` can wrap errors encountered during lazy directory iteration in
`UncheckedIOException`. That wrapper bypassed the watcher's existing handling
of atomic-save races. `DevelopmentSnapshot` now preserves the original checked
I/O exception, so a vanished entry discards the entire scan and the next poll
captures the replacement. Persistent errors such as access denial retain their
own type and cause; no incomplete or successful-empty snapshot is returned.

Two deterministic tests inject a failed lazy traversal after a real first file.
They verify disposal, rejection of partial snapshots, preservation of the prior
immutable generation, correct subsequent rename detection and access-denial
propagation. Both assertions fail before the fix. The seven-module Maven reactor
passes after it (29.310 seconds). A scoped mutation restoring the unchecked
wrapper compiles and fails both assertions with zero test errors; restored-source
tests pass again (2.304 seconds). The receipts are
`jx-r27-hot-snapshot-{red,baseline,mutant,restored}.log`. An earlier sandbox run
could not bind the local sockets; it is not accepted test evidence.
The previously failing real-browser sequence then passes in 59.4 seconds,
including all 105 generations, compiler-error recovery, deletion and final class
rename with retained counter state. It uses the fixed installed plugin and the
unchanged test in the isolated verification checkout; the receipt is
`jx-r27-hot-snapshot-browser.log`.

All **41 local Verify steps pass in 1,139 seconds** on published commit
`a26cba1af46fe87b620bd0293533f1267c398780`, including all 17 hot-reload tests.
The exact-commit matrix passes **1,209 checks / 223 exclusions / 179 cases**, all
1,432 declared outcomes, and qualifies **234/6,328** with zero failed pairs.
The run is `bd2a92af-4dc7-49f3-ba9d-df4f53f99e04`, source
`fdaa2c6f11761256235884705ef6a9fc43eae17c4b3dffeef7fb5c1c52810e33` and build
`d9ccaa62a97d34ee9897b23f8374dcd0cc5c8854b171457825ac0ac2717b9847`.
The explicit 98% gate evaluated that complete receipt and correctly failed at
234 rather than 6,202. [Push CI](https://github.com/lmrrcc/jx/actions/runs/47577907780)
also passed on that commit.

The initial [PR107 CI](https://github.com/lmrrcc/jx/actions/runs/47578022163)
exposed a separate qualification-test defect. The 100-component browser scenario
completed its 35 Java edits with correct state and DOM, but counted 36 timing
entries. Its attached development log explicitly records one superseded javac
attempt at version 17, with no TeaVM compilation, no bundling and no publication.
The next valid revision advances to version 18. A discarded attempt is valid
watcher behavior, not another measured browser update.

Qualification now retains every attempt and its costs while matching only actual
publications against the exact browser-observed version sequence. A discarded
attempt must have a matching revision receipt, preserve the published version and
have zero publication time. Unexplained failures, duplicate/skipped versions,
missing compiler receipts and incomplete logs are rejected. Compiler work from
discarded attempts still participates in the memory checks and output report.
The browser harness gives stdout and stderr the same owned file descriptor so
compiler and parent receipts retain their causal order rather than racing through
separate Node pipe drains. The descriptor is closed when the development session ends.

Six deterministic evidence checks pass and now run within `npm run test:hot`.
Replaying the actual failing CI artifact yields 36 attempts, 35 publications and
36 compiler receipts including startup. A scoped mutation counting discarded
attempts as publications fails assertions; baseline and restored-source checks
pass. Receipts are `jx-r27-hot-evidence-{baseline,mutant,restored,ci-replay}.log`.
All three real browser qualification scenarios pass with the ordered log in
**2.1 minutes**: counter, Todo and 100 components, each retaining state through
35 Java and 35 CSS saves. The receipt is `jx-r27-hot-evidence-browser-ordered.log`.
The combined delivery with the async-snapshot tranche passes all 41 local steps
in 1,447 seconds on `10e674c52832d2ce94fdd12150b132876f12afa7`, including all
17 hot-reload tests, the full fresh-consumer proof and eight coherent shards.
Both [push Verify](https://github.com/lmrrcc/jx/actions/runs/47646600185) and
[PR Verify](https://github.com/lmrrcc/jx/actions/runs/47646603485) pass, including
every shard and `framework`. PR107 merged as `512b59fd`; its tree is identical to
the tested head. The [async delivery receipt](async-snapshot-interactions.md)
records the exact provenance, 246 qualified pairs and retained failed diagnostic
attempts. The explicit 98% gate remains unmet.

This slice does not reach the first 1,582-pair checkpoint or the 98% gate.
Java source-level DevTools navigation, all possible hook-tree names, other
browsers and wider GA qualification remain separate work.
