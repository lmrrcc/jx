# Action queue ownership — R-27-14

7 December 2026. This consumer targets eighteen individually assessed
`useActionState` relationships. Client, hydration and lazy execution are required;
static mode compares initial markup and earns no interaction credit. Registration
and focused execution do not replace the complete coherent matrix.

## Consumer and native behavior

`combined-action-hooks` has independent native React and Java/.jx implementations.
Two Context scopes each call one custom hook twice. Each call owns an action
queue, a controlled amount draft, an urgent reducer counter and a live immutable
store snapshot. Actual form submitters supply distinct request names and captured
amounts. A cached action captures the current provider, reducer and store values
when the submission enters React's queue.

The first controlled action captures alpha2, amount1, counter2 and store1@0. It
returns6. A second submission captures alpha4, amount2, counter5 and store2@1,
then waits for the first body; it receives previous6 and returns19. Later urgent
amount3 and store3@2 remain current without changing either submitted receipt.
A peer queue captures beta5, amount10, counter20 and store3@2 and returns38.

Native characterization establishes that these overlapping asynchronous actions
are entangled: completing the peer transport or the first action does not yet
publish their result panels. Both pending receipts retain the initial committed
result until the second action finishes. Assertions separately verify action-body
inputs, preceding results and committed DOM, observers, diagnostic labels and CSS.
They do not infer a commit from transport completion.

The fixture-only `QueueTasks` has eleven bounded request identifiers, at most
four active owners and one executing body per owner period. Operations allocate
in invoked actions, never rendering or a reducer. An owner disposes its consumer
independently from the transport and invalidates the period first. React may drain
a queued callback after unmount; its ownership guard returns the previous result
without starting external work. A later old transport cannot publish into a new
owner. No framework public API changes are needed for this consumer.

## Shared observations

| Witness | Combined assertion |
| --- | --- |
| `action-hook-custom` | Four stable calls retain distinct queues, pending states and urgent drafts through completion, removal and recovery. |
| `action-hook-create-context` | Separate alpha/beta providers supply captured policies; replacing alpha affects later submissions without changing existing requests or beta. |
| `action-hook-context` | FIRST retains alpha2 and SECOND retains alpha4 throughout their ordered execution. |
| `action-hook-callback` | A queued action retains its dispatch-time cached callback, including policy, counter and immutable source captures. |
| `action-hook-debug` | Official inspection reads both calls' committed pending/result labels and changes neither resources nor markup. |
| `action-hook-effect` | Passive observers follow committed receipts, clean up their preceding snapshot and never observe rejected or unpublished work as success. |
| `action-hook-event` | Stable subscribed Effect Events read current committed pending/result values before and after settlement and reset. |
| `action-hook-insertion` | The exact committed stylesheet survives pending work, is replaced at commitment and is released on rejection or removal. |
| `action-hook-layout` | Layout measures actual receipt CSS after insertion and never measures an unpublished intermediate result as committed. |
| `action-hook-memo` | Urgent draft, provider and store edits retain the derived receipt and observer; a committed action result invalidates them. |
| `action-hook-reducer` | Submitted reducer snapshots remain captured while subsequent urgent reducer edits survive result commitment. |
| `action-hook-state` | Captured native FormData remains unchanged by later input edits, which persist after action settlement. |
| `action-hook-store` | Three submitted actions retain distinct immutable store snapshots while live readers display the newer publication. |
| `action-hook-attributes` | Pending and returned validation update busy, invalid, described-by and disabled policies; a later valid result clears validation on the same control. |
| `action-hook-error` | Controlled rejection reaches the owning boundary and native report, prevents later queued bodies, and permits successful scoped reset. |
| `action-hook-submit` | Different actual submit buttons provide distinct request values and captured amounts in queue order. |
| `action-hook-mouse` | Repeated submit clicks leave later bodies uncalled until release while urgent reducer clicks remain responsive. |
| `action-hook-style` | Pending actions retain committed computed margin; invalidity removes the property and later success re-adds it on the retained DOM node. |

Returned invalidity preserves confirmed total 19 while reporting a negative amount.
Its width becomes 46px and the existing margin property disappears. A later valid
submission on the same form returns 34, clears its validation attributes and
restores margin 34px. Disabled export clicks dispatch no handler; the peer form
remains independently enabled.

Removal occurs with an executing and a queued action. The resource audit runs
before waiting for the drained callback so an unclosed consumer is visible
directly. Remount starts fresh state, late removed transport is ignored, and the
peer DOM/result survives. A separate rejected action cancels its queued successor
before that body starts. Reset permits a new successful queue while newer urgent
draft/reducer edits survive. Final audits require zero owners, consumers,
transports, readers, observers and styles, with nine actual transports and no
transport for either discarded queued body.

## Verification recorded so far

The primitive native probe passes dispatch-time captures, ordered prior results,
official committed labels and complete disposal. Its incremental observations are
`jx-r27-action-native-probe.json`; output is `jx-r27-action-native-probe.log`.
The full shared native scenario passes under Strict Mode in **4.4 seconds**
(3.0 seconds for the test). Its isolated harness grants no pair credit. Output:
`jx-r27-action-native-full.log`.

The eight-module Maven reactor passes through javac and TeaVM in **1 minute
13 seconds** (`jx-r27-action-build.log`). The first integrated run detects a
fixture authoring mistake: Java `Style` requires camelCase `marginLeft`, whereas
the draft supplied `margin-left` and correctly raised `Invalid style name`.
The failure and browser contexts are retained separately. Correcting the consumer
and its style mutation preserves the public contract and all browser assertions.
The conformance module then compiles successfully in **18.739 seconds**.

All **16 focused outcomes pass in 25.9 seconds** across native React and JX
client, hydration, static and lazy, including the preceding deferred consumer.
Output: `jx-r27-action-focused-confirmation.log`. The individual 20-second deadline,
two-worker configuration and zero retries are unchanged.

Inventory generation/checks pass. Before coherent execution, the baseline ledger
check correctly identified the eighteen absent result rows. Only the complete
matrix below supplies those rows; none was manually marked passed.

Eight targeted mutation candidates cover stale action captures, discarded prior
results, stale Effect Events, stale memoized receipts, a retained consumer,
retained invalid inline styling, stale passive observers and retained insertion
sheets. The full JX baseline passes **620 checks and 112 declared mode exclusions /
732 outcomes in 3.4 minutes**. All eight mutants compile and fail the intended
assertion in client, hydration and lazy; static markup passes. Manual review
confirms these concrete observations:

| Mutant | Observed assertion failure |
| --- | --- |
| `action-hook-stale-callback` | PEER captures initial store `1@0` instead of its current dispatch-time store `3@2`. |
| `action-hook-prior-result` | SECOND commits total 13 instead of 19 after dropping the preceding result 6. |
| `action-hook-stale-event` | Stable Effect Event notifications still report pending false for two active queues, while passive status reports true. |
| `action-hook-stale-memo` | The visible derived receipt stays initial after SECOND commits. |
| `action-hook-consumer-retained` | Removal reports `owners=2;consumers=1;transports=1` instead of zero consumers; the remaining two readers and four observers are balanced. |
| `action-hook-invalid-style` | The invalid result retains computed margin `19px` instead of removing it to `0px`. |
| `action-hook-stale-status` | Passive status observers report pending false while the current Effect Events correctly report true. |
| `action-hook-sheet-retained` | The original insertion sheet remains connected after final action commitment. |

The runner reports **eight killed, zero survived and zero unusable**. Full
unmutated restoration then passes **620 checks and 112 declared mode exclusions /
732 outcomes in 3.5 minutes**, and the campaign exits zero. All eight meaningful
detections are accepted with complete baseline/restoration.
Compilation errors, fixture initialization errors and test deadlines cannot
establish a meaningful kill. Output: `jx-r27-action-mutations.log`, scratch
`jx-mutation-3789618092610074634`, with separate baseline, per-mutant and restored logs.

## Coherent matrix

After a fresh eight-module build in **51.960 seconds**, all eight coherent shards
pass **1,241 checks and 223 declared mode exclusions / 183 cases / 1,464 outcomes**.
The result is **289/6,328 qualified pairs**, eighteen more than PR109's accepted
271, with **5,237 missing, zero failed and 802 individually excluded**. Comparison
against the accepted merge confirms all 182 previous case rows and all 271
previous witness rows are byte-for-byte unchanged. The only additions are this
one case and eighteen witnesses. Static markup earns no interaction credit.

This pre-commit run is `cb05293a-b4a6-4d08-a8e3-78d76b1ae5b6`, based on
`ec7ff0fbc456102f496fd06aad05af515de25239` plus working source digest
`7d228690f2dd2ebbaf83c01dc8418a927197086681da8b01ecc55a5c089760a2`, including
the preserved user edit. Its inventory digest is
`a1d06984375f35f019b6abd8ad6f6d61cd4e9296e1d6268b092c7225e212873a`, tools
`95b218cdef0cf837606fe8dcce7be24840451a0fb26bee903f01403d28ca47d1`, and build
`e28eb0c04adecc9e3a106f2c9cabf803c94bed84c5e521384d460e6a220612cd`.
Receipt: `jx-r27-action-matrix.log`; preservation audit:
`jx-r27-action-golden-audit.java`.

Exact-commit local and CI delivery gates remain required. The unrelated `App.jx`
edit stays outside the delivery commit. R-27, the explicit 98% target and broader
GA gates remain open.
