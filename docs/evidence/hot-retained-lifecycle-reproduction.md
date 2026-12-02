# Retained Views during hidden and abandoned rendering

This is a fixture-only regression on the hot-enabled runtime at `c6f3556`,
including the earlier view-binding witnesses from `063b52a`. It does not change
runtime behavior or qualify a checkpoint implementation.

## Observable contract

Both sides run real React StrictMode. The Java side uses `Hooks.useMemo`,
`React.activity`, `React.suspense`, and a typed Java `Promise` gate. The native
reference uses the corresponding React APIs. Test controls dispatch actual
button clicks inside public `React.act` to drain hidden work; there are no sleeps
or private scheduler calls.

1. A mounted child is incremented twice, then hidden by Activity. Its owner
   replaces its memoized child description while hidden, retaining component
   state. Two subsequent owner updates reuse the new description. React skips
   the child on those updates. Showing the Activity must retain the actual DOM
   node and count, with effects disconnected during hidden work.
2. A retained child renders in a transition whose sibling suspends. The pending
   tree has no committed child effects or child DOM. An urgent update cancels
   it; resolving the gate does not mount it. A later update mounts the same
   retained description, its local state updates normally, and a subsequent
   owner update must skip it while retaining its actual node and state.

The second case concerns reuse of an immutable native description. It makes no
claim that a speculative state value is committed, serializable, or eligible
for a checkpoint. Neither case captures or restores hot state, and neither
tests a second TeaVM generation.

## Reproduction

On 2026-11-26:

```sh
./mvnw -B -ntp -Dmaven.repo.local=.cache/maven-repository \
  -pl tests/runtime-browser -am package \
  -l /private/tmp/jx-hot-retained-lifecycle-build.log
npm run build:runtime
env RUNTIME_PORT=59194 node_modules/.bin/playwright test \
  -c tests/runtime-browser/playwright.config.js \
  tests/runtime-browser/tests/hot-retained-lifecycle.spec.js --workers=1
```

Maven passed in 7.921 seconds and the runtime bundle built successfully. The
four Chrome checks produced two passes (native React) and two failures (JX):

| Case | Native React | JX with hot enabled |
| --- | --- | --- |
| Hidden memo replacement followed by two owner pulses | Pass; no child render during the pulses | Fail; four `child:render:1:2` events |
| Abandoned render, later mount, then owner pulse | Pass; no child render during the final pulse | Fail; two `child:render:7:1` events |

JX reached the intended hidden state and the cancelled transition had no child
layout effects. Both failures occur at the explicit bailout assertions. The
assertions after those failures (including final node identity) are qualified
for the passing reference only until JX is rerun against a runtime correction.
No full regression, mutation campaign, gate, or interaction-pair credit is
claimed by this reproduction.
