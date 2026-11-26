# Forwarded View creation ownership: reproduced mismatch

26 November 2026. This is a reproduced defect, **not a completed implementation**.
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
