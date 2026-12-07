# Optimistic projection ownership — R-27-15

7 December 2026. Seventeen individually assessed `useOptimistic` contracts are
exercised by independent native React and Java/.jx consumers. Client, hydration
and lazy execution are required. Static mode compares initial markup without
granting interaction credit. The existing optimistic/store and optimistic/transition
scenarios are retained and provide no additional pair count in this tranche.

## Authoritative inputs and controlled actions

`combined-optimistic-hooks` mounts two Context scopes, each with two stable custom
hook calls. Every call owns a controlled amount draft, confirmed state, confirmed
reducer state, an immutable list of accepted receipts and a pure optimistic
projection. The authoritative base combines current Context, both confirmed local
inputs and accepted receipts. Optimistic reduction deduplicates receipts already
in that base; replay performs no commands or other external side effects.

Actual submit handlers prevent navigation and capture the selected typed request
and current controlled amount. Cached callbacks capture the policy current at
submission. FIRST captures alpha delta 2 and amount 1, producing an optimistic
addition of 3. After provider replacement, SECOND captures delta 4 and amount 2,
producing an addition of 6. Urgent confirmed-state +5 and reducer +3 updates rebase the
current authoritative total to 31 and projected total to 40. A later amount draft 3
does not change those captures or reinstall the derived-view resources. The
second beta call independently projects 145 over base 130 using amount 10/delta 5.

Native characterization distinguishes authoritative publication from action
completion. SECOND and PEER settle before FIRST. Their post-await urgent state
updates publish base 37 and 145; the projections remain 40 and 145, and the overlapping
transition pending flags remain true until FIRST settles. The current projected
order becomes SECOND 6, FIRST 3. The pure reducer must avoid counting SECOND a second
time. Final confirmation produces exactly 40 and 145, retaining draft 3 and the
original FIRST row. No test infers pending-state clearance from transport completion.

A handled request captures amount 4/delta 4, adding 8. A newer alpha Context base 30
raises the current confirmed total to 50 and projection to 58. Rejection removes the
overlay and restores 50, preserving urgent draft 5, confirmed state 6, reducer 5 and
both successful receipts on the same form. This handled failure produces no native
error report. A separate unhandled FAILED request reaches its native scoped boundary
and console error route. Reset reads current Context base 30, naturally remounts local
state, excludes failed receipts and permits successful RECOVER while beta's DOM and
confirmed receipt remain intact.

The fixture-only `OptimisticTasks` has eight enumerated requests, at most four
mounted owners and two active operations per owner period. Work allocates only
inside invoked actions. Independent consumers and transport gates allow removal
to cancel local awaits before the old transport finishes. Invalidation precedes
cancellation. A late REMOVED response is ignored while a fresh owner successfully
confirms FRESH. Final audits require zero owners, consumers, transports and
subscriptions, eight actual command starts and five successful confirmations.
No public framework API changes are introduced.

## Combined observations

| Witness suffix | Observable relationship |
| --- | --- |
| `custom` | Four hook calls isolate pending and confirmed values through reverse completion, rejection, removal and reset. |
| `create-context`, `context` | Alpha's current authoritative provider rebases only alpha; rollback and recovery use its latest value while beta remains independent. |
| `callback` | Later requests capture the changed policy without changing earlier receipts; rejection removes only the new overlay. |
| `debug` | Official DevTools inspection reads both committed projection labels without changing markup, logs or operations. |
| `effect` | Passive subscriptions replace old projection snapshots and clean up the rejected view before reporting recovery. |
| `event` | Stable Effect Event listeners report current committed projections, successful bases and rollback through the same subscription. |
| `insertion` | Current projection CSS is installed before layout; exact obsolete and rejected stylesheet handles disconnect. |
| `layout` | Layout measures actual provisional rows, retains the confirmed FIRST row, removes HANDLED's real target and measures recovered FIRST geometry. |
| `memo` | Projection derivations rebase on current inputs, remain stable across unrelated draft edits and converge without duplicated confirmations. |
| `reducer`, `state` | Confirmed local updates contribute to the rebased projection and survive rollback; the newer controlled draft remains intact. |
| `attributes` | Aria projection text, pending status and export eligibility track projected/current totals, including recovered total 50. |
| `error` | Unhandled rejection follows the native boundary/report route, releases owned resources and recovers against current Context without affecting beta. |
| `submit` | Actual submit cancellation and typed captures issue one command; later edits survive rejection and navigation never occurs. |
| `mouse` | Repeated native clicks start distinct operations; reverse settlement and reducer replay cannot duplicate commands or totals. |
| `style` | Margin follows projection and current authority; rollback keeps margin 50px and removes the pending-only padding property. |

Every suffix uses the `optimistic-hook-` prefix and maps to its own inventory pair.
The selected provisional HANDLED row measures 78px; rollback detaches that exact
row and its sheet, then measures the recovered FIRST row at 70px. Separate passive
and stable-event notifications account for eight live observers; final cleanup
balances all opens and closes. Export buttons use both pending state and an explicit
projection limit 55, making restored eligibility observable after rollback.

## Executed checks

The primitive native characterization passes in actual Chrome/React Strict Mode,
including official DevTools inspection, current state/Context rebasing, reversed
confirmation, handled rollback and disposal. Its six captured phases are retained
in `jx-r27-optimistic-native-probe.json`; source and runner are the sibling `.jsx`
and `.mjs` files. This probe uses native submitter FormData. The complete consumer
uses selected typed requests and controlled amount snapshots through public JX
event APIs, with equivalent independent native submit handling.

The complete native shared scenario passes in **3.4 seconds**, with a **2.3-second**
test body, in Strict Mode. The eight-module Maven reactor passes through javac and
TeaVM in **41.767 seconds**. The focused comparison passes **all sixteen outcomes
in 29.6 seconds** across React/JX client, hydration, static and lazy, including the
preceding action queue consumer. There were no failed native, compilation or focused
attempts and no timeout or retry changes. Individual tests retain their 20-second
deadline, two configured workers and zero retries.

Logs: `jx-r27-optimistic-native-full.log`, `jx-r27-optimistic-build.log`,
`jx-r27-optimistic-assets.log` and `jx-r27-optimistic-focused.log`.

## Mutation observations

The full unmutated JX baseline passes **624 checks and 112 declared mode exclusions /
736 outcomes in 3.3 minutes**. All eight mutations compile and fail explicit
assertions in client, hydration and lazy, while static markup passes. Manual review
of every log identifies the actual first failure:

| Mutant | Observed counterexample |
| --- | --- |
| `optimistic-hook-stale-base` | Provider replacement leaves FIRST's projection at 16 instead of 26. |
| `optimistic-hook-stale-callback` | SECOND uses delta 2, producing receipt 4 and total 38 instead of receipt 6 and total 40. |
| `optimistic-hook-duplicate-overlay` | SECOND's authoritative publication is counted again during replay, producing total 46 instead of 40. |
| `optimistic-hook-stale-event` | Three stable listeners retain initial diagnostics while passive subscriptions correctly report current pending projections and provider values. |
| `optimistic-hook-consumer-retained` | Removal leaves one consumer pending instead of zero, separately from the one intentionally pending independent transport. |
| `optimistic-hook-rollback-style` | Handled rejection leaves padding 7px instead of removing it to 0px. |
| `optimistic-hook-stale-view` | The first optimistic addition leaves the derived view at initial 13 instead of 16/FIRST3. |
| `optimistic-hook-sheet-retained` | The exact initial stylesheet remains connected after FIRST's projection installs its replacement. |

The runner reports **eight killed, zero survived and zero unusable**. Complete
unmutated restoration passes **624 checks and 112 declared mode exclusions /
736 outcomes in 3.3 minutes**; the campaign exits zero and all eight detections
are accepted with passing full baseline/restoration. Each mutant log contains three actual assertion failures and
one static pass, with no startup failure or test deadline used as detection.
Output: `jx-r27-optimistic-mutations.log`, scratch `jx-mutation-10930174072141810886`,
with separate baseline, per-mutant and restoration logs.

## Coherent matrix

After the eight-module build passes in **43.814 seconds**, all eight coherent
shards pass **1,249 checks and 223 mode exclusions / 184 cases / 1,472 outcomes**.
The result is **306/6,328 qualified pairs**, seventeen more than PR110's tested
289, with **5,220 missing, zero failed and 802 individually excluded**. Comparison
against that tested head confirms that all 183 previous case rows and all 289
previous witness rows remain byte-for-byte unchanged. Only this case and its
seventeen witnesses are added. Static markup supplies no interaction credit.

The pre-commit run is `3150b823-5753-44a5-bfb8-fc48a76974b9`, based on
`17d7abd076b5ca96a26486582b6159508fb22572` plus working source digest
`8878537a040adcbc5532609c307b30e425df105a8f316217bf518489bba21903`, including
the preserved user edit. Inventory:
`422e2a31e2b3130e3b2ffefcb779bade7404fc69d1920c2dd13738890c3d5dcf`; tools:
`95b218cdef0cf837606fe8dcce7be24840451a0fb26bee903f01403d28ca47d1`; build:
`d989ddb41cb941a278843ddee6c1d8cbbb7547d3db9ada5f3bd6b44449dffaa0`.
Receipt: `jx-r27-optimistic-matrix.log`; preservation audit:
`jx-r27-optimistic-golden-audit.java`.

The exact delivery commit `94ff91e717d1fd0af5bb7ed0d0b6f898a5b5c46a` passes all
**41 local Verify steps in 1,257 seconds** in a clean detached worktree; its gated
push succeeds. The eight coherent shards confirm all 1,472 outcomes and the same
**306 qualified, 5,220 missing, zero failed and 802 individually excluded** pairs.
Explicit `Conformance.java aggregate --qualify` fails solely because 306 is below
the fixed target 6,202. Logs: `jx-r27-optimistic-push.log` and
`jx-r27-optimistic-98-gate.log`.

Exact local receipt: run `70df934b-b738-4773-9469-aaa0d15e7782`, source
`4b7ea0ffb3648d6e5c7447edc684c001e3a1210353bd913d6551d834884f5d33`, inventory
`422e2a31e2b3130e3b2ffefcb779bade7404fc69d1920c2dd13738890c3d5dcf`, tools
`95b218cdef0cf837606fe8dcce7be24840451a0fb26bee903f01403d28ca47d1`, build
`ef8e2de4906048f2ce2a53bb3bd56ac4b9eaa86c5374cddba15e501de58463ce`.
[PR111](https://github.com/lmrrcc/jx/pull/111) merged as
`20efa755106fe213936e3baa53299b16eae270f5` at 10:38:19 UTC. Both exact-head CI
workflows pass, including build, all eight shards and `framework`:
[push 47796315055](https://github.com/lmrrcc/jx/actions/runs/47796315055) and
[PR 47796424470](https://github.com/lmrrcc/jx/actions/runs/47796424470). The downloaded
PR receipt matches the local source digest, inventory and every count. Its run is
`859b4655-ec93-438b-b91f-6b0b7dcf0af5`, test merge
`f3405bfad126fb593e7dc4724c4f4450d059ad6e`, tools
`f2bf4ad9269d56e16d13f0ef64e0eef66528f16fc988244e22c2d3dc90984eaf` and build
`76ce3ad25ae9c85eef0747f27e2b6917b6a9bb2c3956264c05cfed642a9ea37a`.

The merged tree and tested head are identical:
`78062a8f92f1647a6bba0d4f079e14dc6a00264c`. Both ancestry checks and the empty
tree diff pass. All sixteen current edits, including the next Suspense consumer
and the user's unrelated `App.jx`, retain their SHA-256 through branch handoff.
Only main and the next work branch remain locally. R-27, the fixed 6,202 target
and broader GA gates remain open.
