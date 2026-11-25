# R28-04 checkpoint ownership probe — 25 November 2026

Status: reproduced defect; production unchanged. Worktree `/private/tmp/jx-hot-activity`, branch `fix/hot-activity-checkpoints`, base `a7a3f6205dcc754ee1a8af8c1929c3f893488e68`. React and React DOM are pinned to 19.3.1.

## Evidence

The runtime-browser Maven package and `npm run build:runtime` completed successfully. The focused Chrome run used:

```sh
env RUNTIME_PORT=59186 node_modules/.bin/playwright test -c tests/runtime-browser/playwright.config.js tests/runtime-browser/tests/hot-activity.spec.js --workers=2
```

Four tests ran: three passed and the hidden Activity case failed. The preserved failure is `test-results/hot-activity-hidden-Activi-d18b7-shown-in-the-new-generation/error-context.md`.

| Case | Observed result |
| --- | --- |
| Visible Activity, count 2, independent TeaVM module replacement | Pass: count 2 restored. |
| Hide/show in the same generation | Pass within the failing test: the original DOM node and count 2 survive. |
| Hide, capture, independent module replacement, show | Fail: the saved child frame disappears; restored count is 0. |
| Actually remove the child, capture, replace, remount | Pass: no child checkpoint; new count 0. |
| Render state 99 suspends, urgent sibling commits, capture and replace | Pass: no commit of 99; checkpoint and restored state remain 1. |

The hidden frame before hiding was:

```json
{"path":"root:root/component:hot.ActivityApplication/v0/element/7/activity/fragment/key:kept/component:hot.ActivityCounter","signature":"activity-counter:state,effect:1","hooks":[{"kind":"state","schema":"jx:int:1","payload":"12"},{"kind":"effect","schema":"","payload":null}]}
```

After hiding, looking up that frame returns `undefined`. The second assertion observes actual DOM text `Counter 0` rather than `Counter 2`; this is not only an internal registry mismatch. All replacement tests prove the imported `main` function differs from the old module's function. No opaque Java state is reused.

## Cause and constraints

`HotReload.commitNative` currently registers and removes frames in a layout effect. Activity destroys layout and passive effects when hiding, while preserving component state and DOM. Treating layout-effect cleanup as final component deletion loses the checkpoint. Separately, the root's first layout commit removes all remaining descendant incoming checkpoints, which can erase saved hidden descendants before their lower-priority mount.

The passing suspended-render case is an acceptance constraint for any fix: a captured frame must come from a committed render. Reading a current class peer or render-time ref from a root observer would not establish that invariant. Native React can update class instance props/state during a render that subsequently suspends.

## Narrow candidate to investigate before class checkpoint work

The installed React implementation offers a potential public hook boundary, `useInsertionEffect`. This is a hypothesis, not verified JX behavior or a promise of support:

- In `react-dom-client.development.js`, function mutation commits run insertion cleanup/setup at lines 15821–15828 without the hidden layout guard.
- Actual deletion runs insertion cleanup at lines 15562–15566, including when the subtree was already hidden.
- `disappearLayoutEffects` at line 16485 removes Layout effects and class/ref lifecycle visibility; it does not remove insertion effects.

Thus an insertion effect could publish the completed functional render's frame and remove it only on real deletion/update, avoiding reads from a live peer and preserving the existing bounded typed checkpoint format. Readiness still belongs after the root's layout/paint work. Merely swapping the existing hook is insufficient: incoming hidden checkpoints need a bounded ownership policy rather than blanket first-root pruning.

The [official insertion-effect contract](https://react.dev/reference/react/useInsertionEffect) is aimed at CSS-in-JS libraries and forbids state updates or assumptions about refs and DOM timing. The [Activity contract](https://react.dev/reference/react/Activity) documents effect disconnection and retained state. Using insertion effects for framework checkpoint bookkeeping would therefore need an explicit ADR justification, pinned compatibility tests and a deliberate upgrade qualification policy. This is preferable to silently depending on private Fiber fields, but is not qualified yet.

## Required next experiments

1. Retain the four current tests, especially the discarded-render and actual-deletion controls.
2. Add a hidden committed update through a retained setter; prove the snapshot contains the new committed value while no ordinary effects run.
3. Delete while hidden and re-add the same key; prove old checkpoint ownership is removed rather than resurrected.
4. Begin hidden in a replacement generation, replace again while still hidden, then reveal; prove deferred restoration survives multiple generations without retaining old Java objects.
5. Change/remove hidden children before their first background commit, and include an initially suspended hidden child. Any unconsumed checkpoint policy must be bounded and must not restore a removed identity on later insertion.
6. Cover nested Activities, keyed moves, root close and failed candidate recovery before claiming a general solution.

Class state checkpoints remain a separate problem: insertion hooks in an outer wrapper cannot automatically observe class-owned updates or prove the class snapshot was committed. Do not extend a functional fix into a class parity claim without the class commit journal and SCU/hidden/derived-state acceptance matrix.
