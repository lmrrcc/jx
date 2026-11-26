# React event dispatch metadata

R-31-EVENT-DISPATCH exposes six common SyntheticEvent capabilities through the
existing Java handler interface: `bubbles`, `cancelable`, `eventPhase`,
`isTrusted`, `isDefaultPrevented` and `isPropagationStopped`. This completes a
bounded common-event gap; it does not claim the entire native DOM event surface.

The implementation reads the current React event object. Its two predicate
methods call React's own methods rather than inferring their state from a native
event or maintaining another mutable flag. Existing custom adapters inherit the
default-prevention alias; other additive methods fail explicitly until those
adapters implement the capability. The handler lifetime remains unchanged.

The contract follows [React's event object](https://react.dev/reference/react-dom/components/common#react-event-object).
The public API distinguishes cancellation from propagation. In particular, React
records a preventDefault call on a noncancelable event even though the native
default action is not canceled. Capture and bubble can use different dispatch
objects, and a noncancelable native event does not carry that synthetic prevention
into the later bubble object. Browser `isTrusted` is metadata, not authorization.

## Compiling consumer and native comparison

`EventDispatch.jx` is an ordinary functional component. Five buttons use Java
methods as handlers and record values immediately. The independent React JSX
reference uses the native event properties and methods; neither side substitutes
an event implementation. A shared spec observes:

- A real Chrome pointer click with trusted provenance versus script dispatch.
- Exact capture/bubble ordering, phase, target and current target.
- Stop in capture or bubble, observable true propagation state and absent later handlers.
- Default prevention in both phases on cancelable and noncancelable events,
  including the original native event's cancellation result.
- Nonbubbling native events still reaching delegated capture handlers.
- A subsequent event with fresh cancellation and propagation state.

The missing API first fails Java compilation with six diagnostics mapped to
`EventDispatch.jx:49–51`, in **23.419 s** (source `e23b54d`). The independent native
reference passes **1/1 in 2.1 s** before production changes. The implemented
reactor passes **213 JVM checks** (104 core, 17 React, 73 compiler and 19 plugin)
and the actual browser/lazy TeaVM compilations in **40.431 s**. The initial
sandboxed reactor cannot bind the existing plugin tests' HTTP sockets; the same
unmodified tests pass with loopback permission. No test is disabled.

The new shared case passes **8/8 projects in 13.8 s**: direct client, hydrated and
lazy applications run the full interactive journey on both sides; static mode
compares initial HTML. Independent source review finds no concrete remaining
contract or lifetime defect. No feature-pair credit is added.

The complete conformance run on source `9e604a8` passes **1,113 checks, with 223
mode exclusions across 167 cases, in 5.3 minutes**. Client totals are 165 reference
and 164 JX; hydration 125, static HTML 131 and lazy 136 per side. The golden diff
adds exactly one `event-dispatch` row, with all prior results and the existing
**77/6,328** interaction witnesses unchanged on this combined source stack.

Selected predicate mutants, publication integration, push gate and Verify remain
pending. The two curated predicate mutations are registered; registration alone
is not evidence that a test detects them.

Logs: `/private/tmp/jx-event-dispatch-red.log`,
`/private/tmp/jx-event-dispatch-native.log`,
`/private/tmp/jx-event-dispatch-package-final.log`, and
`/private/tmp/jx-event-dispatch-focused.log`, and
`/private/tmp/jx-event-dispatch-full.log`.
