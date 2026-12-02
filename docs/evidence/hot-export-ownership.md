# Native exported components and hot ownership

This R-28-04b7 slice fixes incomplete checkpoints in `React.exportComponent`.
Source `1557a30` builds on protocol-5 boundary ownership `c06247e`. Its protocol
is **6**: a fresh development page is required when changing runtime generations
from older protocols. Publication, the combined conformance gate and Verify are
still pending.

## Defect and contract

An exported Java component runs as an actual React function. Before this change,
its own hooks had no JX hot frame or committed owner registration. If it returned
only DOM or `null`, the checkpoint could succeed while entirely omitting those
hooks. A nested ordinary JX component sometimes exposed the external owner, so
the earlier external-root fixture did not cover this case.

Every mounted export now registers an opaque native instance identity in an
insertion effect, called before author hooks. Registration occurs only on commit;
throwing or suspended abandoned renders do not register. Activity hiding retains
the identity, and true unmount removes it. The bounded set holds no Java state or
peer. Since no state is being approved for transfer, it does not need a parallel
layout-effect state tracker.

Capture, disposal and incoming restore reject while any export remains mounted.
The existing, more specific class-owner validation retains precedence during
capture. No root is inferred from DOM placement, `useId`, a component name or a
native caller's props. The refusal also applies when a foreign wrapper places
the export inside a JX-owned root: root context alone does not supply a stable,
qualified path through arbitrary native React composition. No old Java object is
reused in a new TeaVM generation.

This is a conservative correctness repair, **not preservation of exported hook
state**. A transferable external owner contract remains open. Ordinary React
rendering, hooks and production exports are unchanged, and a rejected replacement
leaves the current DOM, handlers and state usable.

## Executed evidence — 26 November 2026

- Fixture-only `ad83caf` reproduces two failures: live DOM exports and a `null`
  export both incorrectly allow capture. Suspended and throwing pre-commit
  controls pass. Native public `React.act` is awaited through its thenable and
  synchronous rejection restores the fixture environment flag.
- Final runtime package/install passes **126 JVM tests** (102 core, 17 React,
  7 Elm) and TeaVM in **4.857 seconds**. Private tool installation also passes
  **201 JVM tests** (102 core, 17 React, 67 compiler, 15 plugin) in 17.343 seconds.
- The five export scenarios and three earlier boundary scenarios pass together.
  They cover two instances, Strict Mode, hidden/revealed identity, true unmount,
  a `null` return, closing the owned root while the external instance survives,
  native interop inside an owned root, and abandoned suspend/throw renders.
- The complete runtime suite passes **81 checks in 31.0 seconds**. Existing
  class journals, nullable/Pure state, candidate preflight, retained/keyed Views,
  portals, both interop directions and ordinary hook/MVU behavior remain green.
- Two real development workflow checks pass in **29.8 seconds**: attestation does
  not invoke exports/getters, and Maven/javac/TeaVM rebuild the actual runtime from
  protocol 6 to 5. Drift and a missing attestation reject before old-root teardown;
  restoring the source allows the valid generation to preserve current state.
- An isolated mutation campaign against source `1557a30` passes the unchanged
  five-case baseline, then kills both scoped mutants: removing exported-owner
  registration fails three capture-denial cases; replacing its insertion effect
  with a layout effect fails the hidden-Activity capture assertion. Both mutants
  compile and run: **2 killed, 0 survived, 0 unusable**. Restoring the source,
  rebuilding TeaVM and rebundling restores **5/5 passing checks**. This is scoped
  evidence, not a whole-catalog mutation result.

The first protocol update exposed a stale JVM test expecting version 5; it was
updated to the new declared version before qualification. A browser invocation
after that failed build used stale assets and is not counted as green evidence.
An earlier full runtime run also exposed the changed diagnostic precedence for
an external Pure class; class validation precedence was restored and the complete
suite rerun. No assertion was removed to accept these failures.

Reproduce the scoped package and browser checks from the repository root:

```sh
./mvnw -B -ntp -Dmaven.repo.local=.cache/maven-repository -pl tests/runtime-browser -am package
npm run build:runtime
env RUNTIME_PORT=59191 node_modules/.bin/playwright test -c tests/runtime-browser/playwright.config.js --workers=1
./mvnw -B -ntp -Dmaven.repo.local=.cache/maven-repository -pl jx-maven-plugin,jx-react -am install
npm run test:hot -- --grep 'runtime attestation|compiled runtime drift'
```

The Maven repository is private to this qualification worktree. Runtime logs and
browser artifacts use `/private/tmp/jx-hot-export-`; the real dev test owns its
temporary project under `.cache/hot-reload`. Chrome is the only qualified browser
here. There is no new React feature-pair or whole-catalog mutation credit.

The mutation worktree `/private/tmp/jx-hot-export-mutants` ends source-clean at
`1557a30` with the unmutated browser bundle rebuilt. Each candidate runs the Maven
package and runtime bundle commands above, followed by only `hot-export.spec.js`
on port 59191 with one worker. Logs/artifacts use the
`/private/tmp/jx-hot-export-mutant-` prefix and `baseline`, `untracked`, `hidden`
and `restored` suffixes. The baseline and restored five-case runs both take
2.5 seconds; failing mutants take 3.8 and 2.8 seconds respectively.
