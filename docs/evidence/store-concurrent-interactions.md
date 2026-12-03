# External stores and concurrent search — R-27-07

3 December 2026. This slice follows the accepted 114-pair baseline on `266b0bd`
([PR #101](https://github.com/lmrrcc/jx/pull/101)). Two differential application
scenarios exercise external stores, Context, effect events, Suspense and deferred
updates. They introduce 43 named pair witnesses: 28 for store/event ownership and
15 for concurrent search. They do not change the runtime or add a public API.
The active feature universe remains 113 IDs and 6,328 candidate pairs. No
applicability exclusion or denominator reduction is introduced.

`combined-store-events` mounts two readers with independent controlled drafts,
generated IDs, memoized quotes and ref-owned notification counters. Immutable
external snapshots update both readers. Each reader also owns an effect-managed
notification subscription whose effect event reads current committed state,
props and Context without resubscribing. A provider transition suspends after
rendering the new callback: notifications must still use the previous committed
callback until the explicit promise gate resolves. Changing only one provider's
source transfers its subscriptions without disturbing the sibling. Replacing a
key or unmounting releases both subscriptions; remount reads a snapshot published
while absent and starts a fresh local owner. Strict replay has exact setup/cleanup
counts and must leave one delivery per owner. Independent sibling notification
order is intentionally unspecified; cardinality and each owner's data are exact.

`combined-deferred-search` keeps urgent query controls outside a keyed deferred
result owner. That owner memoizes a composite request/policy selection before
calling `useDeferredValue`. Manual promise gates are created in input handlers,
never during rendering. A bounded request book permits out-of-order completion,
rejection and completion after the result owner has unmounted. Pending work keeps
the committed result interactive: its counter, uncontrolled notes, native node
and generated ID survive the selected update. A Context change joins the deferred
selection; no mixed policy/data result or suspended-render effect is committed.
Resolving the newer request first commits only that request, while resolving the
older request has no effect. Rejection reaches the result boundary, runs cleanup
and preserves the query controls. Keyed reset recovers fresh local state. Late
completion after hide/remount cannot change the replacement owner.

Completion assertions wait for an observable promise-settlement audit; they do
not use fixed sleeps. All expected rejection reports are checked for the exact
fixture failure, and unexpected console errors or page errors fail the case.
The page owns at most eight search requests and settles outstanding promises on
disposal. Each store bounds both listener collections at eight; component cleanup
owns listener removal. These fixtures do not claim network transport cancellation.

Every pair is tied to an `interaction(...)` assertion block in the shared spec.
The same assertions run against independent native React and compiled Java/.jx
consumers in client, hydration and lazy modes. Static HTML equality adds no
interactive-pair credit. A failed case cancels all its pair markers.

## Qualification

JDK 25, javac and TeaVM compile both consumers, and the selected Maven reactor's
tests pass. Before registering the witnesses, each consumer passed all four
native React modes and all four JX modes: 16 focused checks in total. The complete
matrix passes **1,185 checks**, with **223 declared mode exclusions** across 176
cases, in 6.4 minutes. All 174 previous case rows and 114 previous interaction
rows are unchanged. The new total is **157/6,328 pairs** (about **2.48%**), with
**6,171** active pairs still open. Every new witness passes on both sides in all
three declared interactive modes.

The isolated, unmutated four-mode JX matrix passed before the three selected
mutations were applied. All three were detected: **three killed, zero survived,
zero unusable**. Both fixture defects fail their new consumer; the core stale
effect-event callback fails `combined-store-events` and the existing `effect-event`
case. In the new consumer, all three interactive modes expected
`Reader a|light:2|alpha|1` but received the initial closure's
`Reader a|light:1||1`. The three modified source files were then restored and
compared byte-for-byte with the working tree before rebuilding the control.
The restored javac/TeaVM application and server, lazy and production bundles
compiled successfully. Both consumers then passed all eight React/JX projects:
**16 restored-control checks in 46.7 seconds** with the final assertion markers.

Three curated probes target distinct defects:

| Mutation | Required observation |
| --- | --- |
| `effect-event-first-callback` | Notifications must read current committed drafts, quotes and labels rather than the initial closure. |
| `store-observer-cleanup-lost` | Strict replay and owner replacement must dispose the previous observer and leave one live subscription. |
| `deferred-search-urgent-selection` | Urgent query edits must retain usable committed results while the replacement is suspended. |

The mutation runner requires a passing unmutated four-mode JX matrix. Build
failures, incomplete reports, infrastructure failures and timeouts cannot earn
mutation credit. A scoped campaign does not qualify the whole mutation registry.

After the ordinary Maven build and bench bundles:

```sh
npx playwright test -c tests/conformance/playwright.config.js -g 'combined-(store-events|deferred-search)'
java tools/MutateBench.java --only effect-event-first-callback,store-observer-cleanup-lost,deferred-search-urgent-selection --keep
```

The complete local push gate and protected-main Verify acceptance are recorded
with the delivery PR. R-27 remains open. Further work includes store publication
during pending transitions, nested providers/effect ordering and additional
Suspense, hydration and lazy-boundary interactions. Advanced class-state
preservation stays deferred. This slice makes no latency, broader browser or GA
completion claim.
