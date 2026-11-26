# Typed ViewTransition options and callbacks

This local R-31 slice extends `React.viewTransition` through the actual pinned
React 19.3.1 runtime. It does not introduce a renderer or call the browser's
`startViewTransition` in application code. Combined integration passes 1,041 full bench and 32 runtime checks; all four
scoped mutants are killed after a passing baseline at `4dcaf41`. Publication
gates and Verify remain pending; see [combined evidence](react-options-integration.md).

## Contract

The original six-string `React.ViewTransitionOptions` constructor and convenience
methods remain available. The additive `ViewTransitions.Options` overload provides:

- A string name or a reusable `IdentityName` token. One token maps to one native
  object per TeaVM generation; equal text does not merge distinct tokens.
- All five class props (`default`, `enter`, `exit`, `update`, `share`) as literal
  strings or immutable, duplicate-checked transition-type entries. `default` is
  the map fallback; `auto` and `none` keep native React semantics. Native maps have
  no prototype, so explicitly supplied keys cannot mutate a prototype.
- `onEnter`, `onExit`, `onUpdate` and `onShare`, receiving the stable typed instance
  and an immutable ordered snapshot of active types. Returning null supplies no
  cleanup; a returned `Runnable` executes on React's native transition completion.
  Cleanup is not a component-unmount effect.
- An optional `Ref<Instance>`, with the same handle that callbacks receive and
  native ref attachment/detachment timing.

One source-compatibility edge is explicit: a bare `viewTransition(null, child)` is
ambiguous between the two unrelated option types. It previously compiled and then
rejected null at runtime. Use the no-options overload or a typed `defaults()` value.

`Instance` exposes the public name and group/image-pair/old-image/new-image handles.
These delegate to React's public `animate`, `getAnimations` and `getComputedStyle`
methods. No private React pseudo-selector, scope, Fiber or scheduling field is used.

The animation binding is deliberately a **time-based WAAPI subset**, not complete
Web Animations parity: typed keyframe property values, offset/easing/composite,
duration/delay/endDelay/iterations/iterationStart/direction/fill/easing/composite/id,
pause/play/reverse/finish/cancel, play state, ready and finished. The browser validates
CSS/easing support and keyframe ordering. Native promises preserve animation identity
on fulfillment and their original foreign value on rejection through `ReactError`;
cancel rejects with the browser's `AbortError`. Scroll timelines, animation ranges,
arbitrary effect editing and the rest of the WAAPI surface remain outside this binding.

Options and collection values are immutable snapshots. Ref cells, instances and
animation handles belong to the single browser thread and one TeaVM generation.
Weak native associations preserve identity without a permanent strong registry.
An animation created through `animate` is owned by its caller; handles discovered
through `animations()` are borrowed. Cancel owned work in the callback's cleanup.
Infinite iteration counts are allowed but require explicit cancellation. Nothing
here is a serializable hot checkpoint or an animation recreation protocol.

## Executable consumers and acceptance

`tests/conformance/src/main/jx/jx/conformance/cases/` contains real Java consumers;
the matching `reference/cases/view-transition-*.jsx` use native React. One shared
spec drives both implementations, under client, hydrate, static and lazy modes.
Static mode compares exact server HTML; it does not claim server animation execution.

| Case | Observable behavior |
| --- | --- |
| `view-transition-lifecycle` | Enter/update/exit callbacks; combined active types and fallback; all relevant class props; actual public pseudo computed styles; same ref/instance and retained DOM on update; owned animation enumeration, pause/play/reverse, ready/finished/cancel, cleanup after native skip; normal rendering without browser view transitions. |
| `view-transition-shared` | Independently keyed boundaries paired by the same name token; only native outgoing `onShare`; actual replaced DOM; real Animation effects demonstrate the share class; a matching `none` suppresses the next shared callback/animation. |
| `view-transition-errors` | Both a callback and its cleanup throw the same Java Throwable. The browser's real `unhandledrejection` listener receives that exact Throwable once per throw, as the reference receives its exact Error. Unexpected errors are not tolerated. |

Tests observe the actual native transition returned by the browser and call its
public `skipTransition` to finish deterministically; no fabricated event callbacks
or fixed sleeps stand in for completion. The fixture-owned rejection listener
prevents the default only for the exact expected error and is removed by effect cleanup.

## Pinned native limitation

React 19.3.1 accepts object names and pairs them by identity. However, its DOM name
normalization changes an object's string to an escaped CSS name while its public
pseudo-element helpers retain the raw string. In the differential object-name case,
both React and JX return `auto` for the helper's group z-index, while the actual
native Animation effect has the requested z-index 11. This is recorded, not hidden
by accessing private fields or substituting a JX implementation. Use `TextName` with
a valid CSS identifier when driving pseudo-element animations. Automatic names are
preferred when a shared-element pairing name is unnecessary.

Primary contract: [React ViewTransition reference](https://react.dev/reference/react/ViewTransition).
The pinned implementation was inspected at `react-dom/cjs/react-dom-client.development.js`
(`getViewTransitionClassName`, `scheduleViewTransitionEvent`, native completion,
`applyViewTransitionName`, and the public pseudo-element methods). Native animation
ownership and promises follow the [Web Animations API](https://developer.mozilla.org/en-US/docs/Web/API/Animation).

## Qualification

Source revision: `70d5494`. The production boundary passed the package (47 core,
8 React including 6 new contract tests, 52 compiler, 15 Maven plugin tests) and
**32/32 focused browser checks** across the four ViewTransition cases and eight
projects. This includes the final lifecycle consumer with all offered native timing
fields and observed keyframe data: delay, end delay, duration, iterations, iteration
start, direction, fill, easing, composite, ID and numeric CSS conversion are checked
on the real native animation. The final package and focused rerun both passed.

Local logs: `/private/tmp/jx-view-transition-final-build.log` and
`/private/tmp/jx-view-transition-final-focused.log`. The first run of the object-name
case failed identically on React and JX because it expected the public helper to
resolve the transformed CSS name; the final shared case records the native limitation
and separately asserts the actual animation's class through the public browser API.
`CheckBaseline`, `CheckAgentSetup` and `git diff --check` passed after the final
fixture-only timing extension.

All four curated regressions were killed in the second isolated campaign on
combined production `cc929bb`: lost update callback, lost types, lost cleanup
and lost name-token identity. The unmodified baseline passed first. The combined
full bench passes 1,041 checks; no new interaction pair, local push gate or Verify
credit is added by this option-level evidence.
