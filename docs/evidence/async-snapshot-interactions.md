# Async render snapshots — R-27-11

This tranche exercises twelve assessed relationships between `jsx:async-functions`
and custom hooks, Context descriptors/readers, state, reducers, memoized values and
callbacks, external stores, Effect Events, insertion/layout effects and native
debug labels. It follows the native inspection tranche. The inventory contracts
and required client/hydration/lazy modes are unchanged; static rendering compares
initial markup and supplies no interaction credit.

## Consumer and ownership

`combined-async-snapshots` has independent React and Java/.jx implementations.
Two mounted owners each call one custom hook twice, with distinct initial state
and reducer values. Their scopes have different immutable Context policies and
share an immutable external store. Java uses actual `Async.run`/`Async.await` and
`Promise`; the reference uses native async functions and promises.

Each invocation captures its state, reducer value, Context policy, store snapshot
and memoized quote before awaiting a controlled gate. Urgent edits continue while
three operations wait, and the test releases those operations in reverse order.
The old receipt remains immutable while functional state/reducer/store updates
apply to the current mounted owner. The receipt reads the original render's state
and reducer handles after the await, proving they still expose their old snapshots.
Completion notifies an effect-owned listener
whose Effect Event reads the current committed policy. Owned insertion rules and
layout measurements follow the new committed values.

The fixture owns its cancellation protocol; it does not advertise a new framework
cancellation API. Ten enum-named transports are bounded to one operation each, and
at most four hook owners are active. A separate local consumer promise lets
disposal or replacement settle the old await while its independent transport can
still finish. Object identity and active ownership prevent late publication into
a replacement hook call. Cleanup removes listeners and styles. No asynchronous
work starts during rendering or during DevTools inspection.

## Observable pair contracts

| Witness | Joint observation |
| --- | --- |
| `async-snapshot-custom` | Repeated hook calls retain distinct captures through reverse completion; replacement and disposal invalidate only their own pending consumer. |
| `async-snapshot-provider` | Alpha and beta provider scopes produce different original receipts even after alpha's live policy changes. |
| `async-snapshot-context` | A continuation reports its consumed policy from before the await while the live UI and later invocation use the updated policy. |
| `async-snapshot-state` | Two urgent edits survive an older continuation's functional update; its receipt still contains the original value. |
| `async-snapshot-reducer` | An urgent reducer action remains in the current result when the continuation dispatches its captured payload. |
| `async-snapshot-memo` | Pending and failed work retain the cached quote without recalculation; changed inputs replace it while the old receipt keeps its original derivation. |
| `async-snapshot-callback` | One invocation keeps its capture through await; the next invocation uses changed callback dependencies. |
| `async-snapshot-store` | Publications during the wait remain in the store when completion increments it; the recorded old snapshot remains unchanged. |
| `async-snapshot-event` | An actual completion notification combines the original receipt with current committed policy; disconnected listeners receive no later notification. |
| `async-snapshot-insertion` | Real computed CSS follows selected completion before layout; rejection and obsolete transport completion cannot install rules. |
| `async-snapshot-layout` | Measured geometry follows the committed DOM, and obsolete or disposed work cannot reacquire a target. |
| `async-snapshot-debug` | The unmodified native inspector labels committed success/failure receipts without settling gates, restarting work or changing resources. |

The scenario also rejects one operation and successfully runs new work on the
same owner. A final operation replaces another still-pending operation; after the
replacement commits, the older transport completes without changing markup,
notifications, resource logs or current state. All owners, local awaits,
transports, subscribers and notification listeners are accounted for at teardown.

## Verification status

The independent reference passes all four modes in **8.6 seconds**. The selected
eight-module Maven reactor passes Java/.jx compilation, tests and TeaVM generation
in **52.336 seconds**. All **eight focused React/JX outcomes pass in 12.5 seconds**
with the configured two workers, 20-second test deadlines and zero retries.
Receipts are `jx-r27-async-{native,maven,focused}.log`.

The generated inventory passes its structural checks and all **41 reporter checks**
pass. Before the complete run, the baseline checker correctly rejected the twelve
absent execution rows; none were filled manually. Four scoped mutations
are registered: restoring a captured state value over urgent edits, retaining the
initial callback dependencies, retaining the initial memoized quote and leaking a
disposed local consumer.

The initial campaign in `jx-mutation-14101732791273368704` passed its complete JX
baseline and detected all four compiling mutants through explicit assertions in
`combined-async-snapshots`. Its final restoration run failed three pre-existing
lazy cases: `dom-events` exceeded its individual 20-second deadline while opening
the native reference page, `form-files` lost its pending locator, and
`functional-owner-call-sites` reported that its page/context/browser had closed.
The command correctly exited nonzero and accepted no mutation result. Restoration
had 605 passes and 112 mode exclusions; the new consumer passed in every JX mode.

The original log and error contexts are retained. A diagnostic run of those three
cases on both native React and JX passes all **six outcomes in 20.6 seconds**, with
browser process logging, traces, the same two workers and unchanged deadlines.
The two mutated Java files match the working source exactly. System load was
about 44 and Chrome's version was unchanged; these observations do not establish
the cause of the browser closure. The initial campaign is not accepted evidence.
Receipts are `jx-r27-async-mutations.log`,
`jx-r27-async-restoration-diagnosis.log` and
`jx-r27-async-restoration-failure/`.

The new complete campaign in `jx-mutation-10213431907712791680` **passes**, with
browser process logging enabled. All four mutants compile and are detected by
explicit assertions in `combined-async-snapshots`; there are zero survivors and
zero unusable results. Both the full JX baseline and restored-source runs pass.
Restoration has **608 passing checks and 112 declared mode exclusions** across
all **720 outcomes**, completing in **4.7 minutes**. The command exits zero after
successful restoration; its receipt is `jx-r27-async-mutations-confirmation.log`.

| Mutant | Violated invariant |
| --- | --- |
| `async-snapshot-stale-update` | A captured assignment overwrites urgent state edits. |
| `async-snapshot-stale-callback` | A later invocation retains the initial policy and inputs. |
| `async-snapshot-stale-quote` | The derived quote fails to follow changed inputs. |
| `async-snapshot-consumer-leak` | Disposal leaves the owned local await pending. |

Neither run changes the configured two workers, individual deadlines or zero
retries. The progress supervisor permits a suite to exceed six minutes while
declared tests continue to complete, and keeps finite inactivity/overall bounds.
These JX-only mutation checks supply no feature-pair credit by themselves.

The complete matrix now passes all **eight coherent shards**, with **1,217 passing
checks and 223 declared mode exclusions** across **180 cases / 1,440 outcomes**.
The executed report qualifies **246/6,328 pairs**, an increase of **twelve** over
R-27-10, with **5,280 missing, zero failed and 802 non-applicable**. The generated
golden diff contains exactly one new case and twelve witness rows; every previous
outcome is unchanged. Static markup supplies no async interaction credit.

This pre-commit run is `bf610b23-1b45-4c1c-83a3-a267cbbce510`, based on
`6d188d21679d28b34548091a08e726bbd64c13a8` plus working source digest
`706f0c279bdc58f96b3edba768529004a128781719101397d13fa6ae1410182b`.
Its inventory digest is
`5146e6c9f23b8e111fc884568a2af338248550e02c52e9667cc443981541b13f`, tool digest
`95b218cdef0cf837606fe8dcce7be24840451a0fb26bee903f01403d28ca47d1`, and build digest
`3045c4bc45abd8fcbbb2e0d1e94af3b65bfeaed6ca4191773bd4ceece0b38a1b`.
The receipt is `jx-r27-async-matrix.log`.

[PR107](https://github.com/lmrrcc/jx/pull/107) combines this tranche with R-27-10
and the delivery-gate regressions documented there. All **41 local Verify steps
pass in 1,447 seconds** on `10e674c52832d2ce94fdd12150b132876f12afa7`; the push
succeeds. Both [push Verify](https://github.com/lmrrcc/jx/actions/runs/47646600185)
and [PR Verify](https://github.com/lmrrcc/jx/actions/runs/47646603485) pass every
shard and `framework`. The PR merged as `512b59fd7dd5bdf60eae459bd95b60460c403a12`.
Both tested and merged trees are `1f66c2a438038b8d0c7dca222890512ac2e0591c`.

The final local run is `b7686153-5bd1-4faa-818c-64ad74fa2111`, source digest
`8728cd8f4a27771000f4dcbae61689f902bd76ffb3b0b90df18bb1d7f8296ff3`, and build digest
`5f75088912c7bd67265c1799efcb5c9d5892505f790d350e7b457195e2913e38`, with the same
inventory and local tool digests above. The PR CI report uses GitHub's test-merge
commit `7cca68c8baca7132bbb63b761e71ffc24094c025`, run
`9aae9f5d-66d3-4df1-92c0-277a5de73fdb`, and the identical source digest. Both
reports qualify **246 pairs**, with 5,280 missing, zero failed and 802 excluded.
The explicit final `Conformance aggregate --qualify` fails solely because 246 is
below 6,202. Receipts: `jx-r27-combined-push-confirmation.log`,
`jx-r27-combined-98-gate.log`, and the CI `interaction-qualification` artifact.

An earlier complete local attempt failed the fresh consumer's 15-second Java
hot-edit assertion; an unchanged diagnostic invocation reproduced it. The worker
was running in javac, and no deadlock or source defect was established. Separate
measurements completed that edit in 1.82 and 1.35 seconds. The final complete gate
passes the original cold/warm/offline/packaged proof without source, deadline,
worker-count or retry changes. The earlier failed attempts receive no gate credit;
their records remain in `jx-r27-combined-push.log` and
`jx-r27-fresh-diagnosis.md`.

Relative to PR106, the accepted combined delivery adds 24 qualified pairs. The
98% target and the remaining applicable contracts stay open.
