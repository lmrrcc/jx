# Suspended commit ownership — R-27-16

7 December 2026. Fifteen individually assessed `Suspense` contracts are exercised
by independent native React and Java/.jx consumers. Client, hydration and lazy
execution are required. Static mode compares initial controls without granting
interaction credit. Existing Suspense/state, Suspense/layout and Suspense/Effect
Event witnesses remain unchanged and add no new count here.

## Controlled selection and committed resources

`combined-suspense-hooks` mounts two independent parent scopes. Each parent owns
one bounded task lifetime, a pure selection reducer, an urgent controlled amount
draft and a transition. No child exists until an actual mount command allocates
its controlled resource. This avoids an unresolved server render: hydration and
client mode begin from the same initial controls and exercise the same mounting
sequence. Task gates reuse the existing `SnapshotTasks` fixture without changing
its semantics. Commands, transport allocation and completion remain outside render
and reducer functions.

Each scene calls the same composed hook twice, in a stable order, before its
controlled `use` read. The hooks declare Context consumption, independent counter
reducers, external-store readers, memoized quotes, cached observer callbacks,
insertion sheets, layout measurements and committed diagnostic refs. Initially
suspended attempts acquire none of those child resources. The audit distinguishes
the two mounted parent task owners from the zero uncommitted child subscriptions.

Both scopes mount pending. Publishing the store before either release changes it
to `2@1`; reverse release reveals beta's own delta 5/amount 10, then alpha's delta
2/amount 1. Each first commit reads the current store. Four independent hook calls
then own four readers, four passive observers and four stylesheets, with balanced
open/close counters. Two official DevTools labels per scene describe committed
quotes without changing markup, logs or starting additional work.

Alpha receives one urgent counter increment before selecting SUPERSEDED in a
transition, then another actual click while its previous scene remains usable.
The retained DOM, attributes, notifications, diagnostics and exact stylesheet keep
their committed policy. A real form submit prevents navigation and captures
REPLACEMENT with delta 6 and amount 3. The controlled draft subsequently becomes 4.
Replacing selection cancels only SUPERSEDED's local consumer; its independent
transport remains pending. Releasing that transport is logged as ignored and
cannot publish any old memo, callback, effect or stylesheet. REPLACEMENT alone
reveals delta 6/amount 3 with both urgent increments and draft 4 intact, on the
same scene node. No command repeats during retries.

An urgent UPDATED selection hides the established alpha scene with native
`display: none` and shows its accessible fallback. The authored display changes
to `grid` while hidden, and source publication changes beta to `3@2` while alpha's
committed quote remains old. Native layout cleanup is observed; pending alpha
work installs no new resources. Releasing UPDATED restores the current authored
grid on the exact retained node, with count 2 and current store `3@2`. This is a
real urgent hide/reveal check in addition to transitioned content retention.

Removing alpha during REMOVED cancels its consumer and disposes its child
resources, leaving only beta and the intentionally independent old transport.
A restored parent starts FRESH; late REMOVED completion is ignored while FRESH
still waits, then the fresh scene reveals with new local count 0. FAILED follows
the native error boundary and console route, whereas pending resources produce no
errors. The scoped boundary releases alpha's child resources, retains beta's
actual DOM and resets with RECOVER. Final closure requires zero owners, consumers,
transports, readers, observers and styles, exactly nine commands and starts, and
exactly the two ignored transports SUPERSEDED and REMOVED.

## Combined observations

| Witness suffix | Observable relationship |
| --- | --- |
| `custom` | Initial attempts and abandoned work acquire nothing; two calls per scope retain independent counters and dispose only their owner. |
| `create-context`, `context` | Reverse release preserves separate providers; transitioned policy remains uncommitted until selected reveal and retained local state survives. |
| `callback` | Only current committed quotes reach subscribed observers, including during obsolete completion and urgent hiding. |
| `debug` | Official inspection sees retained committed labels while replacement waits, then selected and recovered labels without external work. |
| `effect` | No passive resources exist before reveal; abandoned requests never subscribe and rejected/removed scenes release their observers. |
| `insertion` | Pending attempts install no CSS; the exact old sheet survives pending replacement, disconnects at selected commitment and final styles balance to zero. |
| `memo` | Selected immutable request/policy combines with retained counts and current store; discarded calculations never reach committed observers. |
| `reducer` | Selection retains prior content until ready, ignores obsolete completion and preserves accumulated urgent counter updates. |
| `store` | Publication before first reveal is read at commitment with one reader per hook; later hidden reveal uses the current snapshot. |
| `attributes` | Accessible fallback, selected descriptions and urgent busy status belong to the actual committed view. |
| `error` | Suspension produces loading without errors; actual rejection reports its original failure and recovers within its owning scope. |
| `submit` | Native submit cancellation captures request/amount once and preserves the newer draft through delayed reveal. |
| `mouse` | Actual retained-scene clicks remain responsive during suspended replacement and neither readiness nor retry replays them. |
| `style` | Native urgent hiding preserves the exact scene; reveal restores the current authored grid rather than an obsolete display. |

Every suffix uses the `suspense-hook-` prefix and maps to its own reviewed inventory
pair. Merely sharing this scenario does not grant other pair credit.

## Executed checks

The primitive native probe initially exposed overlapping click targets from narrow
measured panels in adjacent inline-block scenes. Giving each scene a 280px minimum
width fixed the consumer layout; the original actual clicks and five-second
assertions then passed. The failed log and partial JSON remain in
`jx-r27-suspense-native-probe-first-failure.*`; successful observations are in
`jx-r27-suspense-native-probe.json`. No forced clicks, timeout increase or retry was
used to hide the layout defect.

The first full native Strict Mode variant passed in 4.9 seconds, with a 3.7-second
body, reusing the existing independently disposable snapshot consumer/transport
fixture. Its nine-command scenario differs from the seven-command primitive probe.
Two later source alignment edits add the insertion helper's guarded data-width
selector and the public boundary API's keyed wrapper. Final native confirmation
passes in **5.1 seconds**, with a **3.9-second** body. The eight-module Maven
reactor passes through javac and TeaVM in **43.095 seconds**, and focused comparison
passes **all sixteen outcomes in 29.8 seconds** across React/JX client, hydration,
static and lazy, including the preceding optimistic projection consumer. No Java
compilation or focused test attempt failed. Individual tests retain their
20-second deadline, two configured workers and zero retries.

Logs: `jx-r27-suspense-native-full-confirmation.log`, `jx-r27-suspense-build.log`,
`jx-r27-suspense-assets.log` and `jx-r27-suspense-focused.log`. The fixed inventory
check passes with digest
`537b3540e8a42665e8dce66433686d6b4e2151864f80e1f93b23eab8235971ff`.
Before full execution, CheckBaseline correctly rejects the fifteen registrations
whose result rows do not yet exist; no rows are inserted to bypass that check.
The refined stylesheet assertion also passes all eight React/JX outcomes in
**18.8 seconds**, recorded in `jx-r27-suspense-focused-refinement.log`. Focused
success is not a complete-matrix qualification receipt.

## Mutation observations

The first complete JX baseline passes **628 checks and 112 declared mode exclusions /
740 outcomes in 3.2 minutes**. Seven compiled mutations fail explicit assertions in
client, hydration and lazy while static passes. Full unmutated restoration passes
the same **628 checks and 112 exclusions in 3.3 minutes**.

| Mutant | Observed counterexample |
| --- | --- |
| `suspense-hook-early-sheet` | Initially pending scenes leave ten stylesheets where zero are required. |
| `suspense-hook-stale-selection` | Selected REPLACEMENT expects alpha 6/amount 3, but the memo retains FIRST alpha 2/amount 1 with the current count 2. |
| `suspense-hook-stale-callback` | Notification during pending replacement still reports count 0 instead of the committed urgent count 1. |
| `suspense-hook-lost-reducer` | The second actual urgent click leaves count 1 instead of accumulating count 2. |
| `suspense-hook-hidden-style` | Selected urgent reveal restores inline-block instead of the grid authored while hidden. |
| `suspense-hook-consumer-retained` | Replacement leaves two pending local consumers instead of one, separately from the two intentionally independent transports. |
| `suspense-hook-wrong-provider` | Reverse beta release reads alpha 2 instead of its own beta 5. |

The initial campaign exits one: it reports seven killed, one survived and one
unusable, despite successful complete baseline/restoration. Neither rejected
candidate receives mutation credit. The attempted speculative diagnostic mutation
passes all four modes. Inspection of the pinned DevTools backend shows why:
`inspectHooksImpl` invokes the component with committed fiber props, `useMemo`
returns the committed memo and `useRef` returns the same ref. The injected render
write therefore restores the committed quote before its formatter is evaluated.
It does not expose the nominated diagnostic error. The replacement mutation
`suspense-hook-stale-debug` instead leaves the layout-owned diagnostic ref at its
initial value through later commits.

The original retained-sheet mutation fails on an ambiguous `elementHandle` lookup:
both the old 25px rule and its 26px replacement remain connected. The runner
correctly rejects that failure because it is not an explicit assertion. The shared
spec now asserts exactly one sheet for that owner before obtaining its handle,
making the invariant explicit.

Initial log: `jx-r27-suspense-mutations.log`; scratch:
`jx-mutation-5616423352751910505`. All seven accepted failures were manually
reviewed; no startup error or whole-test deadline is counted as detection.

The corrected two-mutant campaign exits zero with **two killed, zero survived and
zero unusable**. Both compile and fail explicit assertions in client, hydration
and lazy; static passes. `suspense-hook-stale-debug` reports initial count 0 where
the retained committed diagnostic must show urgent count 1.
`suspense-hook-sheet-retained` now fails the explicit count: two connected sheets
instead of one. Its complete baseline passes **628 checks and 112 exclusions /
740 outcomes in 3.3 minutes**; complete restoration passes the same counts in
**3.2 minutes**. Log: `jx-r27-suspense-mutations-refinement.log`; scratch:
`jx-mutation-9993675115024048090`.

The final nine registered mutations therefore have assertion detections bracketed
by successful complete baseline/restoration runs: seven from the first campaign
and the two corrected candidates from the second. The original survivor and
ambiguous-locator failure remain documented without credit.

## Coherent matrix

After a fresh eight-module build passes in **41.850 seconds**, all eight coherent
shards pass **1,257 checks and 223 mode exclusions / 185 cases / 1,480 outcomes**.
The aggregate reports 6.6 minutes. Coverage reaches **321/6,328 qualified pairs**,
fifteen more than accepted PR111, with **5,205 missing, zero failed and 802
individually excluded**. All 184 preceding case rows and 306 preceding witness
rows remain byte-for-byte unchanged. Only the new case and its fifteen witnesses
are added; static markup gives no interaction credit.

The pre-commit run is `0fd289cb-0619-44a6-9dd1-f062cfbf0028`, based on accepted
merge `20efa755106fe213936e3baa53299b16eae270f5` plus working source digest
`d6ae37772fdaf07c9314cf19a9a671a1685c79cd9c3b24f9771c92b4adc80d51`, including
the preserved user edit. Inventory:
`537b3540e8a42665e8dce66433686d6b4e2151864f80e1f93b23eab8235971ff`; tools:
`95b218cdef0cf837606fe8dcce7be24840451a0fb26bee903f01403d28ca47d1`; build:
`dcd9458d9b8577d43cbea4c4c5eba6e152c2e122b4e58da415f797ea116cca46`.
Receipt: `jx-r27-suspense-matrix.log`; preservation audit:
`jx-r27-suspense-golden-audit.java`.

Exact-commit local and CI delivery gates remain required. The user's unrelated
`App.jx` edit remains outside delivery. R-27, the fixed 6,202 target and broader
GA gates remain open.

## Delivery verification and protocol cancellation correction

Initial delivery commit `61369136185c1220e4863f9d228e63765712eed5` passes all
**41 local Verify steps in 1,271 seconds**, including eight coherent shards and
321 qualified pairs. Explicit `aggregate --qualify` rejects 321 against 6,202,
with zero failed pairs. Run `7fdff7ac-71b4-4447-a488-b8c0c177e65a` records source
`3bf7630435d85a8f65d69e11c0a224f3c80d79fb7d72daf8ad07cb48910aab55` and build
`67aa429784a2ae8df82d26b5efd4620120c1f48d707cccce50ace3ec22e3e361`.

PR112's push workflow `47815030303` exposes an existing race in
`LanguageServerTest.realProtocolSharesTypesNavigationAndOriginalSourceDiagnostics`:
line 88 assumes a completion future is still pending when cancellation occurs.
A fast already completed response makes `cancel(true)` return false, so asserting
`isCancelled()` is invalid without controlling the ordering. This is an assertion
failure, not a timeout. The local language-server source was unchanged by the
interaction consumer.

The corrected protocol test temporarily holds the actual analysis worker with
an entered/release latch, sends the real protocol request while work is blocked,
requires successful cancellation, releases the barrier in `finally`, and checks
that a subsequent real completion still returns the typed `initial` property.
The server owns the injected executor; no compiler or protocol implementation is
mocked. Existing worker cancellation regression checks remain active. All eleven
tests in `LanguageServerTest` and `CancellationRegressionTest` pass in a
**3.561-second Maven run**, recorded in `jx-r27-suspense-lsp-cancellation.log`.
No timeout or retry is added. The updated delivery requires fresh exact-commit
local and CI gates; the earlier green local receipt cannot authorize its merge.

## Acceptance

[PR112](https://github.com/lmrrcc/jx/pull/112) merged as
`28a6c4d1b3d3eeae464173cecc056f97970687d0` at 14:59:05 UTC on the corrected head
`35d26d2203a3d3bf99673249ccda177a2c91f22f`. Both exact-head CI workflows pass,
including build, all eight shards and `framework`:
[push 47823630247](https://github.com/lmrrcc/jx/actions/runs/47823630247) and
[PR 47823641988](https://github.com/lmrrcc/jx/actions/runs/47823641988). The merged
tree and tested head are identical: `2f1cf00b0830dc9645f6748749a00be0d8fe8eef`.
**321 is the accepted baseline.** R-27, the fixed 6,202 target and broader GA gates
remain open.
