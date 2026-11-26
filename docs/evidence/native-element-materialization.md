# Native element materialization qualification

26 November 2026. Source `d2c7497`, based on combined runtime `cc929bb`.
[ADR 0008](../decisions/0008-native-element-materialization.md) defines the private
instruction boundary and its remaining ownership/source-location requirements.
This is partial R-29-04 work, not a completed diagnostics or React parity claim.

## Reproduction and correction

The stronger ordinary-owner assertion failed against the old runtime in client,
hydration and lazy projects: React returned a stack containing `RuntimeUtilities`,
while JX returned the empty string. All three corresponding React checks and both
static HTML checks passed. The isolated RED run had three failures and five passes.

Java now prepares an invocation-owned instruction sequence. After the Java callback
returns, the same native React component constructs actual elements through public
React APIs. Construction is iterative, including deeply nested DOM descriptions;
React continues to invoke components, reconcile and commit. The sequence cannot
escape through public `React.element`, arbitrary props or caches. No private React
owner fields, synthetic stack strings or global error hooks are used.

The focused direct-owner suite passes 12 checks with 12 inapplicable cells. It
covers ordinary and 48-level-deep functional/class creators, the existing native
React-to-exported-Java boundary, production absence and actual runtime versions.
The production assertions inspect the esbuild input manifest for real production
React modules, not a changed global environment after importing development React.

## Wider execution and a discovered regression

The final Maven package passes 82 core, 17 React, 7 Elm, 59 compiler and 15 plugin
tests and compiles both TeaVM applications. An initial sandboxed repetition failed
to bind the Maven tests' local sockets; the permitted rerun passes. This is not a
runtime failure or mutation result.

The first runtime pass found a portal regression: generated TeaVM output retained
the first import alias but left `ReactDOM.createPortal` unresolved when two
`JSBodyImport` entries were used in one method. The correction imports the actual
public portal function separately and passes it to the materializer. The final
runtime suite passes all **32 checks** in 9.1 seconds, including external-root
rejection and state restoration through an actual portal outside the root DOM.

The complete comparison executes **1,041 passing checks, 223 inapplicable cells**
across 158 cases in 4.6 minutes: client 156 React/155 JX, hydration 116 per side,
static HTML 122 per side and lazy 127 per side. All 64 registered interaction
pairs retain complete evidence; no pair is added. The reporter exits 1 because
this branch inherited `cc929bb` before its eleven new result rows were recorded.
The result table is now copied from qualified integration `e296d4a`, whose rows
match every reported difference. This correction is not a fresh successful gate;
the next full run must verify the corrected record.

Logs: `/private/tmp/jx-owner-stack-red-focused.log`,
`/private/tmp/jx-owner-stack-native-focused.log`,
`/private/tmp/jx-owner-stack-native-build-fixed.log`,
`/private/tmp/jx-owner-stack-native-runtime-fixed.log` and
`/private/tmp/jx-owner-stack-native-full.log`.

## Open work

Source review identified a separate memoized-portal identity regression: delaying
construction recreated a reused portal's child elements. The regression was
reproduced in all three JX interactive modes while the native React reference
passed. Source `6c5e03c` preserves the completed native portal; eight differential
projects and all 32 runtime checks now pass. See the
[portal evidence](memoized-portal.md). This correction still needs the integrated
full comparison and its scoped mutation; the earlier full pass predates it.

Seven existing mutant anchors moved with construction code; their old results do
not qualify the new anchors. Those and the new owner-depth mutant remain unrun.
The actual rebuild hot workflow, focused publication gate and Verify remain pending.

Forwarded Java views still need a creation-ownership design: a component forwarding
a view must not acquire ownership of the element that another component created.
Source mapping to an authored Java/`.jx` location is also unfinished. Native
materializer locations and visible parent names alone do not close either task.
No production latency, complete hot reload or additional-browser claim is made.
