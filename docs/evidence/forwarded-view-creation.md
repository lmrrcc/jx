# Forwarded View creation ownership

26 November 2026. The first section records the reproduced defect; subsequent
sections distinguish implemented behavior, executed checks and remaining work.
The baseline is combined source `5b2b024`; fixtures are in `13bc7f8`, with the
negative matcher subsequently corrected to allow qualified Java component names.

An ordinary component creates a `View.ComponentView` directly, retains it through
`useMemo`, places it in nested typed Java records and passes those records to a
forwarder. The forwarder returns the stored view. A parallel consumer covers
native class creation and forwarding. No reflection inspects the props records.

The selected conformance reactor compiles both Java consumers and the actual
TeaVM browser/server programs in 32.519 seconds. Build log:
`/private/tmp/jx-view-creation-red-build.log`.

The initial negative assertion looked for the unqualified stack text
`at OwnerForwarder`; it missed JX's qualified component names and all eight checks
passed. That run does **not** establish creator equivalence. Matching the
distinctive forwarder name regardless of qualification reproduces the defect:
**three JX interactive failures and five passes**, 30.4 seconds. Native React
passes client, hydration and lazy; exact static HTML passes on both sides.

The JX stack contains `jx.conformance.cases.OwnerForwarder` before
`ForwardedDiagnosticOwner`. The native React stack omits the forwarder. The
failure occurs before the class-specific negative assertion, so the class defect
has not yet been independently observed. No conformance result file was changed
by either focused run.

The [design and acceptance plan](../native-view-creation-plan.md) records creation
registration, successful native-value retention, clone provenance and hot subtree
path binding. Outside-render/static creation still needs an initialization policy;
calling a TeaVM-exported installer is insufficient on the current output because
its wrapper first initializes the application's entry class. The generated
`jr_HotRuntime_version$exported$0` demonstrates that ordering in the existing
runtime fixture. A separate renderer SPI is under investigation; no API or
performance claim is made by this reproduction.

## First renderer implementation

Source `71f5479`, followed by the explicit-null-ref correction `60fb15c`, registers
an optional React provider through the [core construction SPI](view-construction-spi.md).
JVM discovery remains inert; the compiled JavaScript provider observes fully
initialized descriptions, including direct public record constructors. A render
scope collects all descriptions, including those carried in opaque application
props. The native component materializes them after the Java callback unwinds.
Successfully created native values are retained in a generation-local WeakMap
keyed by Java object identity. Application props are never traversed by reflection.

Descriptions created outside rendering materialize synchronously, before a later
forwarder can acquire their ownership. The actual native React oracle returns a
stack naming only the diagnostic component in the static-outside fixture. An
initial assertion incorrectly expected an empty string and failed on both sides;
the corrected assertion excludes both the forwarder and the surrounding runtime
utility component. No stack text is fabricated by the implementation.

Copy notifications preserve the actual original description. Native public
`cloneElement` preserves provenance when the caller keeps the ref; explicit ref
replacement, including null, is passed explicitly. The first renderer candidate
lost null removal for typed class copies. The existing clone-ref test caught it
in all three interactive JX modes; `60fb15c` corrects that defect.

The six selected cases then passed **42 checks with six declared inapplicable
cells in 43.0 seconds**: owner utilities, genuine production utilities, class
defaults, live class defaults, component copies and retained portals. The utility
case checks functional/class creators through nested records, static construction,
and one memoized wrapped View used twice: independent counters survive a parent
pulse without child render/effect work, while a context update reaches both.
This focused run does not replace a complete bench or publication gate.

## Keyed DOM copies: additional reproduced defect

Fixture `1c1d2e0` constructs a keyed button in one component and copies it in
another without replacing its ref. The button's native event handler captures
its owner stack, so the assertion observes the copied DOM element itself rather
than a child whose own original provenance could conceal the defect.

The selected reactor builds in 32.224 seconds. The differential run reports
**three JX interactive failures and five passes in 31.8 seconds**. Native React
omits `KeyedOwnerCloner`; JX incorrectly includes it. Source `8a736b2` removes the
keyed exception from copy provenance. Its selected runtime/conformance reactor
passes **198 JVM tests** and compiles the actual TeaVM programs in 39.685 seconds.
Build log: `/private/tmp/jx-keyed-clone-owner-green-build.log`.

## Combined qualification of 8a736b2

`BENCH_PORT=59190 npm run test:bench` exits 0: all 15 reporter checks and
**1,081 conformance checks pass**, with 223 declared inapplicable cells across
163 cases, in 4.6 minutes. Client totals are 161/161 native React and 160/160 JX;
hydration is 121/121 per side, static HTML 127/127, and lazy routes 132/132.
Both recorded result tables match without modification. This includes the keyed
DOM-copy regression above, all class/default/copy cases, failure and Suspense
cases, server rendering and genuine production owner-stack absence. The existing
64/6,328 complete interaction witnesses remain unchanged; these assertions add
no automatic co-occurrence credit.

After rebuilding the runtime bundle from that same source,
`RUNTIME_PORT=59191 npm run test:runtime` passes **34/34 Chrome checks in 9.2
seconds**, including independent generations, keyed DOM/native wrappers, exact
class commit attempts, foreign-root rejection and logical portal ownership.
These existing hot checks run the deliberately unchanged hot conversion path.
The full push gate and Verify have not run for this creator candidate.

## Current bounds and unfinished work

The collected list is invocation-owned, restored/cleared in `finally`, and rejects
more than 65,536 non-text View constructions in one render. The weak cache stores
completed native values only; completed copies release their Java source-chain
link. This is a deliberate limit requiring R-31 qualification, not a measured
performance guarantee or an accepted reduction in GA requirements.

Hot reload currently bypasses both collection and cache reads/writes. Recursive
position binding, bounded retirement of hot bindings, equal-valued descriptions
from independent creators, explicit throw/suspend scope recovery, authored source
locations and focused mutation execution remain open. The four new construction
mutants are declared but have not run; two existing component-copy anchors were
updated after the SPI refactoring and require new execution. Historical kills do
not qualify changed anchors. No complete ownership, G0 or new autoreload claim is
made by these focused results.

## Focused mutation qualification

Candidate `a517ca5` includes the ordinary creator implementation and the later hot
binder. An isolated copy rebuilt the actual compiler/TeaVM outputs before every
mutation. Its unmutated client baseline passes both `runtime-utilities` and
`component-clones` in 2.0 seconds. Six declared mutations then compile successfully
and fail direct behavioral assertions: **six killed, zero survived, zero unusable**.

| Mutation | Observed assertion failure |
| --- | --- |
| `component-clone-props-ignored` | Functional copy remains `before:1` instead of updating to `after:1`. |
| `component-clone-ref-lost` | The preserving copy no longer retains the original class ref identity. |
| `view-off-root-creation-dropped` | A forwarded element incorrectly names `OwnerForwarder` as its native creator. |
| `view-identity-cache-dropped` | Recreating the native value also loses creator ownership; the same owner assertion fails before the later bailout assertion. |
| `view-keyed-clone-owner-lost` | The keyed button's event observes `KeyedOwnerCloner` in its creator chain. |
| `view-clone-null-ref-lost` | Explicit removal leaves the old class ref attached. |

The selected browser invocation is `BENCH_NO_COMPARE=1 CI=1 BENCH_PORT=4574 npx
playwright test -c tests/conformance/playwright.config.js --project=jx --grep
'runtime-utilities:|component-clones:' --workers=1`. A temporary focused variant
of `tools/MutateBench.java` owns the copied cache, replaces exactly one catalog
anchor at a time, rebuilds, retains separate step logs and restores sources in
`finally`. All three changed production files were compared byte-for-byte to the
candidate after the run. Logs are in
`/private/var/folders/y9/29rtk6bd2dz_xj36rw2jn6g40000gn/T/jx-mutation-17558374152870309277/`:
baseline `step-006-bench.log`, then mutant checks 011, 016, 021, 026, 031 and 036.
The standard `java tools/MutateBench.java --only <these comma-separated ids>` can
reproduce the same faults with the broader complete JX rendering-mode matrix.

This refreshes the two moved component-copy anchors and qualifies the four new
ordinary construction mutations. It does not execute the entire mutation catalog
or qualify mutations of the root-owned hot binder. Publication gates remain open.
