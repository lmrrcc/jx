# R-28-04b4 Pure class checkpoint contract

26 November 2026. Locally implemented and qualified on `d2bc44c`, following the
source-first design from nullable checkpoint baseline `7a4fafc`. Candidate decoder
preflight, hidden own updates and complete discarded/incoming ownership remain
separate. Scoped mutation, complete integration, push gate and Verify are pending.

React's default PureComponent shallowly compares props/state and still responds
to changed consumed context. Its public rendering contract requires unchanged
inputs to produce unchanged output. A custom shouldComponentUpdate overrides
that default and React reports its development warning.
[PureComponent reference](https://react.dev/reference/react/PureComponent),
[class update policy](https://react.dev/reference/react/Component#shouldcomponentupdate).

## Actual current blocker

In this baseline `ReactClasses.constructor` enables should-update only when the
descriptor declares that lifecycle/policy. Checkpointing does not itself force a
should-update override. The actual default-Pure blocker is instead the fresh
enumerable `__jxCheckpointAttempt` object added by each owner render: React sees
a changed prop and cannot perform its ordinary equal-fields bailout.

The root Context token and owner registration do not depend on that attempt.
They remain required for both Pure variants, including portal/external-root
validation, lifetime/disconnection, incoming ownership and bounds.

## Bounded implementation contract

- Admit the already explicit typed StateCodec for Pure descriptors, preserving
  nullable/Presence/schema validation. No implicit serializer is added.
- A Pure descriptor with no explicit should-update policy gets no changing
  attempt prop and no skipped-attempt promotion. React's native PureComponent
  implementation remains the only shallow comparator; no Java/JS clone of its
  comparison, artificial lifecycle or forced render is introduced.
- Own renders/commit lifecycles and queued-update/force callbacks publish their
  existing committed snapshots. An ordinary Pure props-only bailout has unchanged
  shallow state fields, so its existing payload remains valid under the required
  immutable state/codec contract. Codecs must encode declared state values, not
  object identity, mutable resources or ambient state; nested referenced values
  must not be mutated in place and then treated as a Pure update.
- A Pure descriptor with an explicit native should-update lifecycle or typed
  policy keeps the exact-attempt path already used for normal classes. Only this
  explicit variant may emit the same custom-policy warning as actual React.
- An abandoned derived/render attempt remains in the journal until a matching
  own commit or lifetime removal. Equal-props bailouts, another owner commit or
  descendant commits must not clear it or publish a speculative live value.
- Hidden/disconnected owners, unresolved pending updates and unmatched candidates
  continue rejecting capture. The absence of the Pure attempt prop must not
  disable root ownership, bounded journal admission or incoming validation.

## Observable acceptance contract

1. Reproduce old Pure admission rejection. Then run a diagnostic admission-only
   candidate with the old changing-token behavior to expose the real equal-props
   bailout failure; a constructor rejection is not that rendering reproduction.
2. Compare actual native React Pure controls and JX: equal props, empty/same state
   patches, queued updates, callbacks, forceUpdate and consumed context changes.
   Equal-input cases retain DOM and Java ref identity with zero extra renders,
   commit callbacks or descendant effect lifecycles, and no default-Pure warning.
3. Preserve state through an independent TeaVM generation whose constructor has a
   different initial value; verify the old ref/DOM before replacement and fresh
   instances with continued interaction afterward.
4. Exercise derived props, an explicit custom Pure policy with native warning,
   and an abandoned derived attempt followed by an urgent committed equal-props
   or retained-descendant update. The latter must reject before dispose.
5. Exercise a hidden own update and deletion/reappearance boundaries; do not
   reinterpret an existing rejection as support. Run the unchanged runtime
   regressions after focused GREEN. Full integration/mutation/gate/Verify are
   separate coordinated checks, with no conformance pair credit in this slice.

## Actual RED/GREEN evidence

The unchanged core rejected both new Pure descriptor tests with `Pure class
checkpoints are not qualified` (2 errors, 1.809 s). The diagnostic admission-only
change preserved the descriptor's Pure kind but kept the old changing owner token.
Its package used `-DskipTests` solely to build this intentional browser RED; it is
not credited as a passing test run. The default-Pure browser case then compared
actual native React events `[]` for equal props with JX's two StrictMode renders
and one commit. That 5.6 s failing test established the rendering defect independently
of the original constructor rejection.

The final implementation keeps owner registration/root Context validation
unconditional, omits the variable prop only for default Pure, and disables only
the corresponding skipped-attempt promotion. Explicit custom policies retain
their existing token path. It does not add a shallow comparator or native SCU.

| Check | Actual result |
| --- | --- |
| Core and runtime reactor, including actual TeaVM compilation | 86 core + 17 React + 7 Elm tests passed; 5.344 s |
| First four focused Pure browser cases | 4 passed; 2.7 s |
| Final package including external-root counterexample | Same 110 JVM checks plus TeaVM passed; 4.363 s |
| Final focused Pure browser cases | 5 passed; 3.1 s |
| All preceding runtime-browser specs | 39 passed; 9.6 s |

The two disjoint final browser groups cover all 44 runtime tests on Chrome.
`PureCheckpointNativeProbe` uses an actual React.PureComponent and explicit-policy
subclass in a temporary native root under StrictMode. It runs equal-props, empty
patch, same-state patch, three queued functional updates, forceUpdate, context
change and props derivation. The JX test compares the complete per-step event
arrays, state, DOM output, DOM identity and class-ref identity to that control.
Default Pure produces no custom-policy warning; the explicit policy produces the
same exact warning. Warnings are collected and compared, not filtered.

Both variants restore into an independent TeaVM module with constructor count41
while the saved value is5, clear the old ref, use fresh DOM and continue updating
to8. An abandoned derived count99 followed by urgent retained-descendant and
equal-props commits still rejects capture before disposal. Hidden queued updates
also remain rejected; deleting and remounting that owner produces fresh state.
A default Pure in a separate native React root is registered even without an
attempt prop and rejects capture before disposal. Both DOM trees remain live;
removing the external owner restores capture of the owned root alone.

The prior admission browser check now retains strict null props/state and
metadata failures without touching the live root. Existing nullable/Presence,
normal-class, portal, runtime-attestation, hook/Elm and async regressions all pass.
No feature denominator, conformance result table or interaction credit changes.

Commands used Maven Wrapper with private `.cache/maven-repository`, actual
`npm run build:runtime`, and the configured runtime Playwright runner with
`RUNTIME_PORT=59192`. Logs use
`/private/tmp/jx-pure-class-checkpoint-{red-core,admission-build,green-build,final-build}.log`;
browser artifacts use the same prefix with `red-results`, `green-results`,
`final-results` and `runtime-results`. An initial anchored grep selected no test;
only the corrected selection's actual failing case is counted as browser RED.
Durations are local execution evidence, not performance claims.

Independent source review of the three production files found no concrete blocker
in policy preservation, root ownership or conservative candidate handling. The
originally prepared `pure-checkpoint-attempt-leaked` hot mutation forces
`trackSkipped=true` in `ReactClasses.prepare`. Its later execution and replacement
are recorded below. Full integration/gate/Verify remain pending, and R-28-04
remains partial.

## Mutation qualification after retained-view integration

On source `89e71df`, the unchanged runtime reactor passed **126 JVM checks**
(102 core, 17 React, 7 Elm) and actual TeaVM compilation in 5.588 s. The five Pure
and five candidate-preflight checks then passed together in Chrome in 3.9 s.

The originally prepared `ReactClasses.prepare` mutation **survived**: all five
Pure checks passed in 3.2 s. The later retained-view integration constructs a
neutral native element first, then binds its checkpoint owner through
`ReactCreations`; forcing the old prepare-path flag no longer changes the tested
owner's props. The compiled output was inspected to confirm the mutation was
present. This result is not reported as a killed mutant.

The replacement `pure-checkpoint-owner-attempt-leaked` changes the actual shared
owner in `ClassCheckpoints` from
`var attempt = input.trackSkipped ? {} : null` to `var attempt = {}`. It compiled
and was **killed**: one failure and four passes in 10.0 s. For the equal-props
update, the native React control recorded no events while mutated JX recorded two
StrictMode renders and a commit. The original assertion detected the regression;
no test or production behavior was changed to obtain this result.

The mutation was removed, TeaVM and the browser bundle rebuilt, and the combined
Pure/preflight selection passed again: **10 checks in 3.4 s**. The scratch source
was clean, and its compiled bundle was restored, before releasing the mutation
window. These are focused runtime checks, outside the conformance mutation
catalog: no historical campaign total, interaction pair, full bench or release
gate credit is added. Hidden and incoming ownership limits remain open.

Logs use `/private/tmp/jx-checkpoint-mutants-` with `baseline-build.log`,
`initial.log`, `pure-owner-build.log`, `pure-owner.log`, `restored-build.log`, and
`baseline.log` (final restored run). The original survived run's console result
is recorded above; its log was overwritten by the replacement run. Test builds
for the intentional mutants used `-DskipTests`; only the unchanged baseline's
JVM execution is counted.
