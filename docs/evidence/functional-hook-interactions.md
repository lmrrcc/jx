# Functional callback and state interactions

R-27-FUNCTIONAL-HOOKS, source `8d98bcc` on published main `99bb84c`,
26 November 2026. Focused and complete local qualification pass; selected-main
integration and publication remain pending.

Integration rechecked on 2 December 2026 with the fast-development/editor stack:
the selected Maven package passed, and the complete browser matrix matched the
recorded golden results and all four new interaction witnesses. The combined
tree retains 66/6,328 witnessed pairs; integration introduces no extra credit.
Logs: `/private/tmp/jx-consolidated-hooks-package.log` and
`/private/tmp/jx-consolidated-hooks-browser.log`. The required push/CI gates remain
separate from this focused integration evidence.

Three ordinary `@Component` classes with static render methods author the Java
consumer. A parent provides a numeric context and unrelated props; its worker
owns reducer state, a callback, a memoized immutable derived value and two effects.
A memoized child receives the callback. The independent JSX reference uses the
same native React hooks and observable DOM/log contract.

## Four executed interactions

| Pair | Observable contract |
| --- | --- |
| `memo` / `useCallback` | A real parent update changes the worker's noise display without rendering its memoized child or replacing effects. The retained child callback still dispatches a reducer update. |
| `useReducer` / `useMemo` | Two queued actions change count from 1 to 3, with one committed derived value and its corresponding effect replacement. A subsequent unrelated render preserves the derived object's identity and leaves its effect alone. |
| `useContext` / `useCallback` | Changing context step from 1 to 2 keeps count at 3 and replaces the callback. Its memoized child and its committed consumer then each use the new step, producing 5 and 7. |
| `useCallback` / `useEffect` | Stable identity keeps the callback registration; a changed dependency cleans the old registration before installing the new closure. Unmount cleans the current effects, and a remount gets fresh reducer state and a callback using the current context. |

The effect-owned callback reference is hook-local. It is a bounded observation
of committed callback registration, not an external subscription service. The
derived object's effect makes memo identity observable without comparing hidden
React internals. Render logging is test instrumentation only. There are no
timers, requests or timing sleeps. Assertions require exact traces, state values
and absence of unrelated effect/render work.

Each pair has a named assertion step on both implementations in client, hydrated
and lazy modes. Static mode compares initial HTML and earns no interaction credit.
The parent source files, runtime descriptors and mounted owners remain functional;
the Java class syntax does not create a native React class component.

## Qualification

The native reference passes first, **1/1 in 1.6 seconds**. The selected reactor
then passes **190 JVM tests** (84 core, 11 React, 73 compiler and 22 plugin) and
both real TeaVM entry compilations in **1 minute 7 seconds**.

The initial eight-project browser run finds an incorrect expectation in the new
test: both native React and JX render the memoized child twice under the lazy
host's StrictMode, while the test expected once. Correcting that expectation to
the same two calls in every interactive mode changes no implementation or
consumer. The final focused comparison passes **8/8 in 20.1 seconds**, with all
four interaction markers complete.

The first complete run exits unsuccessfully: **1,024 pass / 223 exclusions / one
failure**. An existing reference-lazy `batched-updates` page closes while the
fixture is clicking Open route, before the case loads or its state assertions
execute. No application failure is inferred from that browser-close message;
the full run is nevertheless not accepted. The unchanged batching and new hook
scenarios then pass **16/16 in 22.7 seconds**.

The unchanged complete rerun passes **1,025 checks, with 223 mode exclusions
across 156 cases, in 4.1 minutes**. Client totals are 154 reference and 153 JX;
hydration 114, static HTML 120 and lazy 125 per side. The reviewed golden diff
adds exactly one case and four interaction rows, leaving every earlier result
unchanged. This source stack records **66/6,328** witnessed pairs, up from its
published parent's 62; no pair count is inherited from another unpublished stack.
The browser-close run remains a failed attempt, not additional passing evidence.

Independent source review finds no concrete remaining assertion/consumer defect.
The four new witnesses do not establish all hook options, cross-browser behavior,
or development-update performance. They do not complete R-27 or the starter/hot
reload milestones. No production code or mutation catalog changes are part of
this slice. The selected publication gate and CI Verify have not run for it.

Commands from the repository root:

```sh
./mvnw -B -ntp -Dmaven.repo.local=.cache/maven-repository \
  -pl jx-maven-plugin,tests/conformance -am package
npm run build:bench
npm run build:bench-server
npm run build:bench-lazy
BENCH_PORT=59195 node_modules/.bin/playwright test \
  -c tests/conformance/playwright.config.js \
  tests/conformance/specs/functional-hook-interactions.spec.js --workers=1
BENCH_PORT=59195 BENCH_UPDATE=1 npm run test:bench
```

Logs are `/private/tmp/jx-functional-hook-interactions-native.log`,
`/private/tmp/jx-functional-hook-interactions-package.log`,
`/private/tmp/jx-functional-hook-interactions-expectation-red.log`,
`/private/tmp/jx-functional-hook-interactions-focused.log`,
`/private/tmp/jx-functional-hook-interactions-full-browser-closed.log`,
`/private/tmp/jx-functional-hook-interactions-browser-recheck.log` and
`/private/tmp/jx-functional-hook-interactions-full.log`.
