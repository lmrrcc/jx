# Retained View construction in the development runtime

26 November 2026. **Partial local implementation.** This work corrects native
element identity and checkpoint positions in the existing hot runtime. It does
not implement the planned persistent compiler, editor buffer protocol or latency
milestones. The preceding ordinary-runtime qualification is recorded in
[View creation evidence](forwarded-view-creation.md).

## Reproductions

Fixture `063b52a` passes all four plain React checks, but the old hot conversion
fails three of four corresponding JX checks: forwarded DOM/portal elements name
the forwarder as creator, and a parent pulse renders memoized DOM children again.
The actual eight-check run reports **three failures, five passes, 4.6 seconds**.
The runtime reactor passes 116 JVM tests and TeaVM compilation in 5.506 seconds.

The independent [hidden/abandoned reproduction](hot-retained-lifecycle-reproduction.md)
adds two native React passes and two JX failures. A newly memoized child inside a
hidden Activity renders again on each parent pulse. A retained description from
an abandoned render can be mounted later, but another pulse unnecessarily renders
its child again. These are construction-identity assertions, not evidence that a
hidden class checkpoint can be captured safely.

Fixture `90c5d19` then tests the same retained keyed siblings directly, without a
forwarding component between the owner and siblings. A normal parent pulse passes
on both sides with the first binder. Swapping siblings produces four extra JX
render calls while native React produces none: **one pass, one failure in 1.4
seconds**. Cache identity must use the effective key's canonical position rather
than the sibling's current numeric index. The existing native child path already
uses that canonical key.

## Construction and ownership

The cache stores immutable completed native values, never mounted state,
checkpoints or unfinished instruction plans. The ordinary neutral native element
retains its actual creator and resolved props snapshot. A receiving hot position
uses public native cloning to replace only framework paths and recursively bound
children/fallbacks. It does not reapply changed class defaults or replace refs.

Each actual JX root owns a WeakMap keyed by Java View identity; each value maps
complete receiving positions to completed native values. Root close marks its
token closed and drops the entire namespace. A new root with the same DOM id has
a different token. Hidden Activity commits require no layout-effect publication:
successful immutable construction can be reused independently of whether a render
eventually commits. Cache success never publishes or approves checkpoint state.

Pending slots belong to one NativeTree. They enter the root's position map only
after native construction succeeds. Per-plan deduplication uses binding-slot
identity, so simultaneous uses of one View at different positions stay distinct.
Portal bindings have their own native portal slots and receiving child paths;
the ordinary portal's single retained slot cannot stand in for several hot uses.

Functional native wrappers read the existing root context through one stable,
development-only native `useContext`, passing the actual token into the Java
frame. There is no extra reconciliation component or fabricated diagnostic owner.
Class checkpoint bindings cache only the outer owner element. Its actual React
invocation still allocates a fresh attempt token where its update policy requires
one and clones the original native
class element, preserving creation-time defaults, ref and owner. No inner attempt
or journal is cached by the construction layer.

Protocol **3** introduced roots with this namespace. The subsequent
[protocol-4 integration](class-checkpoint-hot-integration.md) adds candidate-decoder
preflight and preserves those root checks. The compiled attestation and development
guard reject incompatible generations before replacement.

## Executed checks so far

Source `1829041` passes the original eight React/JX checks in 3.6 seconds.
After completed-only publication, protocol 3 and the hidden/abandoned fixtures,
the selected reactor passes **116 JVM tests** and TeaVM compilation in 16.567
seconds. The first protocol-bump build caught an outdated JVM assertion expecting
version 2; its expectation was updated to the new declared protocol.

The runtime run then reports **47 passes and one failure in 12.1 seconds**.
The sole failure is the browser attestation assertion still expecting version 2;
its unchanged initialization/DOM checks pass after updating that expectation to 3
and rerunning the single check (**one pass, 1.9 seconds**). The other 47 include
hidden/abandoned identity, both independent-generation DOM/portal replacements,
five distinct checkpoint paths, exact restored state per path, old namespace
release, and all preceding class/root/portal rejection checks. This is not a claim
that the later keyed correction has already passed the complete runtime suite.

The keyed cache identity is now canonicalized to the effective reconciliation
key. The selected reactor passes all 116 JVM tests and TeaVM compilation in
9.139 seconds; log `/private/tmp/jx-hot-keyed-reorder-green-build.log`. After
rebundling that exact output, **all 50 runtime checks pass in one run, 10.6
seconds**. The direct keyed sibling regression is green alongside the previous
hidden, abandoned, two-position, independent-generation and class journal checks.
No full conformance run, mutation result or publication gate is claimed by this
runtime qualification.

## Deliberate bounds and remaining work

A retained View/root admits at most 4,096 distinct completed receiving positions;
the encoded position identity is limited to 32,768 characters. No active or
suspended position is evicted on an abandoned render. Weak View keys and root
disposal provide retirement. Direct [capacity/failure/retry and same-id-remount
checks](hot-binding-limits.md) now pass in the combined 71-check runtime run;
no global exact live allocation count
or performance claim is inferred from a WeakMap.

Complete combined conformance, focused mutants, push gate and Verify remain
pending. Nullable/Pure checkpoints and candidate preflight now pass the
protocol-4 integration qualification linked above. Frame-less exported components and
opaque native/Flight children do not yet have a qualified recursive checkpoint
binding contract. Authored diagnostic locations remain open. These limitations
must not be marked as completed React parity, G0 or new fast autoreload work.
