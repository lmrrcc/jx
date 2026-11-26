# Native DOM identity in Java event targets

R-31-EVENT-TARGET repairs reference identity in the built-in React adapter.
Previously every `target()`, `currentTarget()` or `relatedTarget()` access created
another Java wrapper, so even `event.target() == event.target()` was false.
That prevents ordinary Java handlers from distinguishing a direct event from one
received through delegation by comparing its target and current target.

Source `8fcea27` stores one typed `BrowserTarget` per native DOM object in a private
WeakMap. The native node is the key; no HTML id, path or application lookup key is
used. Capture and bubble wrappers, subsequent events and related focus targets
therefore share the same Java identity within one TeaVM generation. A replaced
node gets another identity even when its HTML id is unchanged. This does not
preserve handles across separately compiled or hot-reloaded generations.

The cache has weak native keys. A Java reference retained by application code
still retains the native node, so its owner must release that reference when no
longer needed. The API remains a borrowed read-only event view; attributes are
read inside handlers, and it is not a general DOM API or portable checkpoint.
This repair adds no public method and changes no custom EventTarget adapter.

## Observable regression

The ordinary functional `EventTargetIdentity.jx` consumer and independent React
reference compare repeated getters, target/currentTarget, capture-to-bubble
identity and a later click on the same node. The test then replaces the button
through a React key, proves actual DOM replacement while retaining the same HTML
id, and requires a distinct identity. Alternating focus between two inputs proves
relatedTarget identity against the previous focus target.

The regression source `1897f4c` builds with **213 JVM tests and TeaVM in 34.228 s**.
Its browser comparison then fails in all three interactive JX modes, while all
five reference/static projects pass, in **13.4 s**. The visible Java trace reports
false for repeated target/currentTarget queries and capture ownership; the native
reference reports true. This is a runtime regression, not a missing-symbol error.

After the fix, **213 JVM checks** (104 core, 17 React, 73 compiler and 19 plugin)
and browser/lazy TeaVM compilation pass in **38.200 s**. All **24 focused projects
pass in 24.3 s**: target identity, dispatch metadata and file snapshots on both
sides in all four modes. Static mode compares initial HTML rather than event
behavior. Independent source review finds no remaining concrete contract or
ownership defect. No GC measurement, cross-browser or feature-pair result follows
from these checks.

The complete run on `3dd7920` passes **1,121 checks, with 223 mode exclusions
across 168 cases, in 5.0 minutes**. Client totals are 166 reference and 165 JX;
hydration 126, static HTML 132 and lazy 137 per side. The golden diff adds exactly
the `event-target-identity` row; all previous results and the existing **77/6,328**
interaction witnesses remain unchanged on this combined source stack.

The functional interaction follow-up `99f1358` wraps the existing observations in
two named assertion steps: `dom:event-payload` with `react:useRef`, and with
`jsx:key`. The first retains a target through distinct click/focus dispatches;
the second proves actual keyed DOM replacement before comparing the next target
against the previous one. This is more than co-occurrence in the fixture. The
focused run passes **8/8 in 12.8 s**, then complete conformance passes **1,121
checks / 223 exclusions / 168 cases in 5.2 minutes**, with **79/6,328** witnessed
pairs on this source stack. The case table is unchanged and the interaction table
adds exactly these two rows; static HTML earns no interaction credit. This
follow-up changes no production code and adds no mutation claim.

The selected `event-target-identity-recreated` mutant is killed on `3dd7920` in
an isolated campaign. The unmodified target and dispatch cases pass **16/16 in
19.8 s** first. Recreating a wrapper on a cache hit then builds through Java and
TeaVM in **16.754 s**. After rebuilding server/lazy bundles, the browser run fails
in exactly the three interactive JX projects, with **13 passing controls, in
18.0 s**: repeated target/currentTarget identity and capture ownership become
false while React remains true. The dispatch case still passes in every mode.

That is **one killed, zero surviving, zero unusable identity mutant**; the same
campaign's two predicate mutations belong to the dispatch slice. After removing
all mutations, the source diff is empty, the actual TeaVM package rebuilds in
**16.379 s**, server/lazy bundles are rebuilt, and **16/16** Chrome checks pass
again in **19.4 s**. Mutation builds skip JVM tests and add no JVM-test claim.
Selected publication integration, the push gate and Verify remain pending.

Logs: `/private/tmp/jx-event-target-identity-red-build.log`,
`/private/tmp/jx-event-target-identity-red.log`,
`/private/tmp/jx-event-target-identity-green-build.log`,
`/private/tmp/jx-event-target-identity-green.log`,
`/private/tmp/jx-event-target-identity-full.log`, and the
`/private/tmp/jx-event-target-identity-pairs.log` and
`/private/tmp/jx-event-target-identity-pairs-full.log` follow-up logs, plus the
`/private/tmp/jx-event-contract-mutants-{baseline,target-build,target-test,restore-build,restore-test}.log`
campaign logs.
