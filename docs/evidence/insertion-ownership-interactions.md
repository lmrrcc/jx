# Committed insertion ownership — R-27-09

5 December 2026. This behavioral slice follows the complete applicability census
and the accepted 193-pair baseline. It registers 29 individually selected pairs
without changing their assessed contracts, required modes or the fixed 6,328-pair
denominator. Registration alone does not qualify a pair.

`combined-insertion-ownership` mounts three keyed owners, each calling one custom
styling hook twice. Every call owns a numeric draft, reducer queue, generated ID,
DOM ref, memoized immutable rule, callback factory and exact stylesheet handle.
Independent Context providers select policy and external-store snapshots. The
plain React reference and Java/.jx consumer implement their own hook composition;
the Java browser boundary only installs/removes CSS and reads native computed
style. React owns all rendering, hook queues and commit phases.

The shared assertions cover:

- Queued state/reducer changes preserve the event's old snapshot and install
  only the final rule. The committed `data-width` selector, controlled value and
  computed CSS agree before layout, although layout is declared first in source.
- Passive effects clean the previous snapshot and read the current rule. Strict
  replay balances layout/passive resources without duplicating insertion sheets.
- Policy and typed bias changes replace only the relevant rules. Unrelated label
  and audit updates preserve memo/callback dependencies and exact stylesheet nodes.
- Insertion effect events read current labels/rules. Separate stable layout
  subscriptions invoke the current measurement callback after policy changes,
  without reconnecting. Source transfer closes only the old source's listeners.
- Independent calls and sibling providers retain separate drafts, queues, IDs,
  rules and subscriptions. Real input editing and forwarded button callbacks
  drive the rule changes.
- Reorder retains every node and sheet. Removing the middle row cleans only its
  rules; key replacement gives the selected owner fresh state and ID scopes.
  Conditional remount uses a store snapshot published while absent. Final removal
  leaves no sheets or subscribers, and later notifications produce no callbacks.

All 29 pairs require native React and JX in client, hydration and lazy modes.
Static mode compares initial serialization and supplies no lifecycle credit.
Each witness names a concrete assertion block in the shared spec; a later case
failure invalidates all of that case's pair evidence.

Validation on the working source:

- The selected Maven reactor passes through `.jx`, generated Java, javac and the
  client/server/lazy TeaVM builds in 37.350 seconds.
- Native React passes first in all four projects. The subsequent focused run
  passes all eight React/JX projects in 12.0 seconds, with two workers, zero
  retries and the existing deadlines.
- Eight coherent shards pass **1,201 checks / 223 exclusions / 178 cases**.
  The executed report qualifies **222/6,328 pairs**, an increase of **29**,
  with **5,304 missing, zero failed and 802 non-applicable**. The golden diff is
  exactly one case row and 29 witness rows; all preceding outcomes are unchanged.
- The complete run is `d8db91a6-3f8b-4e78-8bff-1b52e4aa0856`, based on
  `0f861034c766fcb18c652fa789626b0ceeec3b41` plus the working source digest
  `b9db5cbe2912a3b4e73f2a2d560b0ffa8f590b8dc35d66206df752213dbfdd6b`.
  Its inventory digest is
  `031ee42ba5e110c19a543dc000bf25b2848c4928ab575e4fc675d0c951599c9e`.
  This is pre-commit evidence; it does not replace the delivery commit's Verify.

The complete scoped mutation campaign now **passes**, using both supervisor
corrections described below. The unmutated baseline and the complete restored
suite pass across all four JX projects. The restored run accounts for all 712
declared outcomes: **600 passing checks and 112 mode exclusions**. All three
mutants compile and are detected by explicit assertions, with **zero survivors
and zero unusable outcomes**:

| Mutant | Detecting cases |
| --- | --- |
| `insertion-stale-rule-factory` | `combined-insertion-ownership` |
| `insertion-owned-sheet-leak` | `combined-insertion-ownership` |
| `insertion-as-layout` | `combined-insertion-ownership`, `insertion-effect` |

The successful scratch receipt is
`jx-mutation-674882869258298607/mutation.log`. Its summary records successful
baseline, three assertion kills and successful restoration, and the command exits
zero. This JX-only fault campaign does not award pair credit by itself; the
preceding complete differential matrix supplies the 29 new pairs. The exact
delivery commit's acceptance is recorded below.

The first delivery gate on `2de39fa` stops at step 7 before pushing: the isolated
evidence-mutation workspace does not copy `Verify.java`, now needed by the shared
build deadline. Its copy list is corrected. The focused evidence campaign then
passes all eight assertion mutations with successful baseline/restoration and
zero survivors or unusable outcomes. A fresh complete gate on the corrected
commit subsequently passes as recorded below.

The first scoped mutation campaign is **not accepted**. Its unmutated baseline
passes and all three defects compile and fail explicit assertions:
`insertion-stale-rule-factory` and `insertion-owned-sheet-leak` are detected by
this case; `insertion-as-layout` is detected by this case and `insertion-effect`.
However, the complete restored suite exceeds the mutation runner's unchanged
six-minute process limit while the host load average rises to about 59. The new
case passes in every restored JX project before that deadline, but those partial
results cannot replace a completed restored baseline. The scratch log is retained
at `jx-mutation-13338404641725113787/mutation.log`.

This failure reproduced a separate supervisor defect: the same six-minute
process deadline covered a short build command and an entire 712-result suite.
The mutation runner now treats six minutes as a limit on **lack of test
completion**, using append-only receipts from Playwright's native lifecycle.
Only a newly completed, declared test advances the watchdog. Unknown or duplicate
results, retries, rewritten receipts and incomplete process exits are rejected;
console output cannot keep a stuck suite alive. A separate total budget derives
from the declared test/teardown timeouts and worker count, plus startup and
finalization grace. Each browser test retains its 20-second deadline, two workers
and zero retries.

Deterministic clock checks prove that a slowly advancing suite outlives one
inactivity interval while a stalled suite, duplicate progress and the total
budget remain bounded. Real child-process checks prove passing/failing
classification, stall termination and retained diagnostics. All **20 reporter
checks** pass, including a native-callback regression that records a timed-out
result as failed evidence and refuses to overwrite a previous run's receipt.
The supervisor change is committed separately as `8c04d8b`.

A four-project JX probe confirms the native progress format: static and lazy pass,
while client and hydration reach their unchanged 20-second test deadlines during
host load above 100. The reporter rejects that run and changes no golden results.
Its completed-test receipts retain the two `timedOut` statuses, so progress cannot
convert those failures into success. The fresh complete campaign recorded above
passes with the corrected supervisor; the earlier campaign remains unaccepted.

The second campaign stops before running tests: the unchanged Maven reactor
exceeds the mutation tool's separate six-minute build limit while host load is
around 150. That attempt supplies no mutation evidence; its log is retained at
`jx-mutation-4104646410880321952/mutation.log`. The reactor's process bound is now
shared with the existing **20-minute Verify command limit**, eliminating the
shorter mutation-only build limit, committed as `9f01b8b`. Maven's phase output is
retained in the scratch log so an interruption identifies the last active module
and goal. Other build commands and browser deadlines are unchanged. The fresh
complete campaign recorded above passes with this shared bound.

Final delivery: all **41 local Verify steps pass in 1,121 seconds** on
`2fd6818513ca957329c20495eab69b00db731701`, including the complete Maven reactor,
92 runtime browser checks, application/starter/hot-reload consumers and all eight
coherent shards. The push gate passes without bypass. Both
[push Verify](https://github.com/lmrrcc/jx/actions/runs/47519209500) and
[PR Verify](https://github.com/lmrrcc/jx/actions/runs/47519268049) pass all eight
shards and `framework`. The PR workflow's first attempt fails downloading Maven
before compilation; its failed jobs pass on unchanged source after a rerun.
[PR106](https://github.com/lmrrcc/jx/pull/106) merges as
`9de3d4892df884249bd5059cc889df661fea69ab` at 16:27:49 UTC on 5 December 2026.
The merged tree is identical to the verified head and the work branch is retired.

The explicit `aggregate --qualify` gate on the same sealed head fails as expected:
222 qualified, 5,304 missing, zero failed and 802 non-applicable remain below the
6,202 target. Its run is `784665ef-eeb3-49eb-a177-d173dd5eebf7`, with source digest
`77444bc00d3ba4252092ca3f284f4c77f1eb9c4cd4139e681d90f2d8809b7546`.

This slice does not complete R-27, the first 1,582-pair checkpoint, the 98% gate,
broader browser/platform parity or the GA roadmap. Native hook inspection for
`useDebugValue` remains a separate evidence gap.
