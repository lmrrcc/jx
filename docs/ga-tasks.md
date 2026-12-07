# GA implementation sequence

Revision 52, 7 December 2026. Parent: [GA roadmap](ga-roadmap.md). This file turns
the [work package register](ga-execution.md) into an ordered list of tasks, grouped
by the roadmap's milestones. Work proceeds down this list, one task at a time.

Current execution order follows the [approved fast-development plan](approved-fast-dev-plan.md):
saved-source qualification, the canonical starter and Maven generator, Spring
orchestration, editor integration and fresh-project onboarding, then remaining
React parity and GA qualification. This supersedes the historical ordering below.
The starter/development stack is merged through [PR98](https://github.com/lmrrcc/jx/pull/98)
at `e43f97a`. The remaining implementation branches merged through
[PR99](https://github.com/lmrrcc/jx/pull/99) at `8b67e09`, with the complete local
gate and both Verify runs passing. All branch refs were then retired except main; the
[consolidation record](evidence/branch-consolidation.md) distinguishes current
combined checks from older branch-local evidence. Broad parity and release gates
remain open.

Priority confirmed by Luca after consolidation: focus the next implementation
slices on **R-27 interaction coverage**. R-27-06 raised the accepted baseline
from 83 to 114/6,328 pairs and merged in [PR101](https://github.com/lmrrcc/jx/pull/101)
as `266b0bd`, after the complete local gate and both Verify runs passed. R-27-07
merged in PR102 as `dd7e31f`, covering external-store/Context/effect-event ownership,
suspended provider transitions and deferred search with rejection and recovery.
PR103 then delivered the fixed inventory and strict execution gate. R-27-08 merged
in PR104 as `bce7b0b` after all 41 local Verify steps and both CI runs passed,
adding 36 composed-hook pairs and bringing accepted coverage to 193/6,328.
The completed census merged in PR105 as `373ac7d` after all 41 local steps and
both Verify workflows passed. It contains all 6,328 assessed pairs, including 802
justified exclusions that remain in the denominator, and zero new witnesses.
R-27-09 merged in PR106 as `9de3d48`, adding 29 insertion-ownership pairs and
raising accepted coverage to 222/6,328. All 41 local Verify steps, both CI workflows
and three scoped mutants with complete baseline/restoration pass.
R-27-10 adds twelve native hook-inspection pairs and R-27-11 adds twelve async
snapshot pairs. Their combined accepted matrix reaches **246/6,328**, with
1,217 passing checks, 223 mode exclusions and all previous outcomes preserved.
All seven scoped mutants are detected between passing complete baseline/restoration
runs. Their combined [PR107](https://github.com/lmrrcc/jx/pull/107) merged as
`512b59fd` after all 41 local steps passed in 1,447 seconds and both CI workflows,
including all eight shards and `framework`, passed on `10e674c5`. The merged tree
is identical to that tested head. Its accepted report qualifies all 78 pairs
internal to the state/Context/store/effects family; cross-family contracts remain.
R-27-12 adds fifteen transition ownership pairs. Its complete local matrix reaches
**261/6,328**, with 1,225 passing checks, 223 mode exclusions and every preceding
outcome preserved. All six compiled mutants are assertion-detected between full
passing JX baseline/restoration runs. The [transition evidence](evidence/transition-hook-interactions.md)
records accepted [PR108](https://github.com/lmrrcc/jx/pull/108), merged as `bede6881`
after all 41 local steps passed in 1,360 seconds and both exact-head CI workflows
passed, including all eight shards and `framework`. R-27-13 adds ten deferred hook
contracts. Its complete local matrix reaches **271/6,328**, with 1,233 passing
checks, 223 mode exclusions and every preceding result unchanged. All 16 focused
outcomes and six meaningful compiled mutations pass with full baseline/restoration.
[PR109](https://github.com/lmrrcc/jx/pull/109) accepts that matrix, merged as
`ec7ff0fb` after all 41 local steps passed in 1,231 seconds and both exact-head CI
workflows passed on `729db546`, including all shards and `framework`. R-27-14's
[action queue consumer](evidence/action-hook-interactions.md) adds eighteen
contracts. Its complete local matrix reaches **289/6,328**, with 1,241 passing
checks, 223 mode exclusions and every previous result unchanged. All sixteen
focused outcomes and eight compiled mutations pass with full baseline/restoration.
[PR110](https://github.com/lmrrcc/jx/pull/110) accepts that matrix, merged as
`c4d3e771` after all 41 local Verify steps passed in 1,320 seconds and both CI
workflows passed on `17d7abd0`, including all shards and `framework`. R-27-15's
[optimistic projection consumer](evidence/optimistic-hook-interactions.md) adds
seventeen assessed contracts. Its complete local matrix reaches **306/6,328**,
with 1,249 passing checks, 223 mode exclusions and every previous result unchanged.
All sixteen focused outcomes and eight meaningful compiled mutations pass with
full baseline/restoration. [PR111](https://github.com/lmrrcc/jx/pull/111) accepts
that matrix, merged as `20efa755` after all 41 local Verify steps passed in 1,257
seconds and both CI workflows passed on `94ff91e7`, including all shards and
`framework`. R-27-16's [suspended commitment consumer](evidence/suspense-hook-interactions.md)
adds fifteen assessed contracts. Its complete local matrix reaches **321/6,328**,
with 1,257 passing checks, 223 mode exclusions and every previous result unchanged.
All sixteen initial focused outcomes and eight refined outcomes pass. Nine final
compiled mutants are assertion-detected with complete baseline/restoration; the
initial survivor and unusable candidate remain documented without credit.
[PR112](https://github.com/lmrrcc/jx/pull/112) accepts that matrix, merged as
`28a6c4d1` after both CI workflows passed on `35d26d22`, including all shards and
`framework`. R-27-17's [selected resource and conditional Context consumer](evidence/use-resource-interactions.md)
adds nineteen assessed contracts. Its complete local matrix reaches **340/6,328**,
with 1,273 passing checks, 223 mode exclusions and every previous result unchanged.
All 24 focused outcomes pass. Twelve compiled mutants are assertion-detected with
complete baseline/restoration. Exact-commit local and CI gates remain required
for this tranche.
Continue the approved state/concurrency contracts and cross-family sequence. These exclusions
limit qualification to at most 5,526 pairs, below the 6,202 target; follow the
approved fallback by qualifying every applicable pair and retaining the unmet
98% gate.
Every new pair needs named assertions
on both React and JX in its declared modes; registration, co-occurrence or a
smaller denominator is not progress. Advanced class-state preservation remains
deferred. [PR100](https://github.com/lmrrcc/jx/pull/100), merged as `a5eddd4`,
also makes failed infrastructure unusable as mutation evidence after the complete
26-step local gate and both Verify runs passed.

Historical execution order confirmed by Luca on 24 November 2026, superseded by
the approved development plan and current priority above: continue implementation
through the complete React parity track and the G0 proofs, then deliver the
JX/Spring starter and the new fast hot-reload workflow. Keep one PR per coherent
slice and preserve automated gates. Record outstanding human qualification or
applicability decisions explicitly; the request to continue is not evidence that
an untested capability works.

Latest user clarification, 26 November: the starter, tutorials and fast update
experience use functional `@Component`/static `render`/`Hooks`, with compatible
hook state preserved. Advanced native `ClassComponent`/`PureComponent` checkpoint
preservation moves after ST/HR as an optional extension; R-28-04 remains open and
existing class runtime APIs/proofs remain. Native class remount is the planned
default refresh behavior, not a runtime-parity exemption. The remaining React
runtime parity and G0 order is unchanged. This supersedes the earlier request to
block starter/autoreload on complete class-state preservation.

Functional reload safety follow-up: [atomic checkpoint validation](evidence/functional-checkpoint-validation.md)
is integrated with the current root ownership and typed class preflight guards.
The combined focused Chrome checks reject 23 malformed envelopes atomically,
restore 256 real hooks across independent TeaVM generations, and reject a 257th
hook during rendering. Earlier path-limit probes are retained as historical
evidence; current binding guards reject oversized identities sooner. The complete
combined gate and Verify remain pending. This is checkpoint correctness, not
HR-01–HR-10 completion or general advanced-class qualification.

Plan amendment, 24 November 2026: add a React-style welcome example, a Maven
generator for a complete Java/.jx and Spring application, and a persistent fast
development service integrated with the editors. The
[starter and fast development plan](ga-developer-experience.md) defines the
proposed commands, boundaries, prerequisites and latency targets. ST/HR rows below
are **planned implementation**, not delivered features. Execution order confirmed
by Luca on 25 November, narrowed by the functional-first clarification above:
complete React runtime parity and all G0 proofs first,
then implement the starter and fast development service. This supersedes the
earlier proposal to begin ST/HR slices after an individual parity task.

Progress, 23 November 2026: M1-01 to M1-05 are done. R-01 to R-18 and R-32 were
recorded complete; the audit of that day reopened R-16 because its promised
`useFormState` alias was absent, and the alias with its bench case was added the
same day. That makes 19 complete React tasks; R-19 (root options) followed, also on 23 November, making 20. M1-24 and R-20 (server rendering to a string, in a Node host) followed on 24 November, making 21. M1-25 and R-21 (hydration of Node-rendered HTML) followed the same day, making 22. R-22 (streaming server rendering) followed, making 23. R-23 (static prerender) followed, making 24. R-24 (resume) followed, making 25; no bench case is reference-only any more. R-25 (generated coverage of
elements, attributes and event names) followed on 24 November, making 26. The latest code revision `2667d2c` has
[Verify green](https://github.com/lmrrcc/jx/actions/runs/45015947179).
`main` is protected: a change reaches it only through a pull request whose Verify
check has passed. R-13 added `Async.run`, `Async.await` and `Promise`; R-14 delivered
the `lazy` factory, and M1-22/M1-23 subsequently proved independently compiled
modules across a serialized boundary. R-26 (every case in every applicable
rendering mode) is complete: Luca's try-it run matched all recorded results on
24 November, and code revision `eb5a18a` passed
[Verify](https://github.com/lmrrcc/jx/actions/runs/45372691183).
That makes 27 complete React tasks. R-27-01 and R-27-02a–02c merged with green
Verify, establishing 38 executed pair witnesses. The Promise prerequisite also
merged in [PR #42](https://github.com/lmrrcc/jx/pull/42) with green Verify.
R-27-03a merged in [PR #43](https://github.com/lmrrcc/jx/pull/43) as `1ba8c1d`,
with both Verify checks green. The Pure custom-policy slice merged in PR #62 over
responsive preload and the preceding class policies passes 927 local bench checks
with 54 witnessed pairs among 6,328 active candidates; 6,274 remain without
complete evidence. The optimistic/store, transition and SSR scoped mutants were killed
after their unmutated baselines passed. R-27-03b merged as `3e24edb` in
[PR #44](https://github.com/lmrrcc/jx/pull/44), and R-27-03c as `812a27a` in
[PR #45](https://github.com/lmrrcc/jx/pull/45), with both Verify checks green.
R-27-04 merged in [PR #47](https://github.com/lmrrcc/jx/pull/47) as `7759933`,
with [green push Verify](https://github.com/lmrrcc/jx/actions/runs/45555926188)
and [green PR Verify](https://github.com/lmrrcc/jx/actions/runs/45556004135).
R-28-01 merged as `ccfcb2d` in [PR #48](https://github.com/lmrrcc/jx/pull/48), with
[green push Verify](https://github.com/lmrrcc/jx/actions/runs/45560759038) and
[green PR Verify](https://github.com/lmrrcc/jx/actions/runs/45560907924). R-27 remains
partial; its slice status and the
[interaction evidence record](ga-react-interactions.md) distinguish local results
from outstanding acceptance.
M1-26's bounded protected data-route proof is accepted in PR82. Production SSR
hosting and G0 review publication stay open. See the [dated status review](status.md#progress-review--23-november-2026)
for remaining platform work and evidence limits. Update 1 December: PR90 closes the bounded G0 review; React parity and ST/HR remain open.

The Flight proof merged in [PR #49](https://github.com/lmrrcc/jx/pull/49) as
`5fa53c0`, after the 15-step gate and both Verify checks passed. Direct `.jx`
class authoring merged in [PR #50](https://github.com/lmrrcc/jx/pull/50) as
`3e1db97`, after its 15-step gate and both Verify checks passed. R-29's eight
utility rows merged in [PR #52](https://github.com/lmrrcc/jx/pull/52) as `8fdbed0`:
the 15-step local gate passed in 285 seconds, and both
[push Verify](https://github.com/lmrrcc/jx/actions/runs/45591209626) and
[PR Verify](https://github.com/lmrrcc/jx/actions/runs/45591325376) passed on tested head
`f0b5a5b`. All four scoped mutants were killed after the baseline passed. Its active feature universe
has 113 features and 6,328 candidate pairs, with 54 witnessed and 6,274 open.
The five deferred features contribute a further 575 eventual candidate pairs.

## Rules

1. **One task is one isolated change**: one commit (or pull request) that builds and
   passes the configured checks on its own. A task never depends on a later task.
2. **Every task implements something.** It adds or changes code and adds an
   automated check that exercises the new behavior. Design decisions are written as
   an ADR inside the task that first needs them, not as a task of their own. The
   only exceptions are the gate reviews at the end of a milestone.
3. **Every task has a "try it" command** that Luca runs before the next task starts.
   A task is `done` only after that check and a green Verify workflow.
4. A new public capability comes with a compiling consumer example and a row in the
   [capability ledger](evidence/capabilities.tsv).
5. A task that turns out too large is split here before work starts; a spike that
   fails keeps its test as evidence and records a go/change/stop decision.
6. Tasks in M1 and M2 are specified. Tasks in M3 and later are the intended slices;
   they are re-cut into changes of this size when their milestone starts, and may
   change after the gate reviews.

Status flags: **✅ done · 🟡 partial · ⬜ planned / to do · ➡️ next · ⛔ blocked**.
Every task table, including later milestones, carries an explicit status.

Status values: `done` (approved, committed and green in Verify), `partial`
(delivered behavior with an explicit remaining acceptance gap), `approved`
(Luca approved; not yet committed), `review` (implemented, waiting for Luca's
check), `next`, `planned`, `blocked` (the stated dependency must be resolved).
The "GA" column names the work package the task belongs to. A completed narrow
task does not close its broader milestone or GA package.

## Test bench

Decided by Luca on 21 November 2026: JX is proven first against a purpose-built
test bench, not against the existing products. The products come later, as pilots.

- **A case** is one React behavior in a small scenario. It is written twice: a
  reference in plain React (framework-owned JavaScript, allowed as an interop
  fixture) and the JX version in Java and `.jx`. One Chrome spec states the
  observable outcome and runs unchanged against both.
- **The reference must pass.** That proves the spec describes real React behavior.
  The JX result is `pass`, `fail` or `unsupported`.
- **Isolation:** each case mounts alone on a fresh page load with its own root and
  no shared application state or external backend. Lazy-mode checks control local
  chunk requests. Independent host and route builds keep case code out of the
  initial lazy-mode download.
- **Coverage is enumerated, not guessed.** The list of stable exports of the pinned
  `react` and `react-dom` packages is generated; each export must map to a case or
  to an exclusion with a reason. A React upgrade that adds an export fails the check
  until it is mapped.
- **Two axes:** feature cases, and rendering modes (client-rendered application,
  static HTML, server render with hydration, lazy route). A case declares the modes
  that apply to it.
- **Combinations:** literal "all permutations" is unbounded. The bench has every
  feature alone, every feature in every applicable mode, and a set of combined
  scenarios chosen so that each pair of features meets at least once. More
  combinations are added when a defect shows one was missing.
- **Every feature task turns bench cells from `unsupported` or `fail` to `pass`**,
  in addition to its own tests. The `unsupported` cells are the remaining work, in
  one table.

## React parity track

Decided by Luca on 21 November 2026: JX is to support **all** React features, not a
chosen subset. The measure is the [feature list](evidence/conformance.tsv): 120
rows as of 23 November 2026, covering every export of the pinned `react` and `react-dom` packages
plus markup and DOM features. Each row that is not yet `supported` or `equivalent`
names the task below that closes it; `CheckBaseline` fails if one does not.

Target at the end of the track: no row `unsupported`, no row `untested`. Only two
rows stay excluded, because they are not React features an application can use: the
`react-dom` build marker and the React Compiler (a build tool for JavaScript
sources). Any other exclusion needs Luca's approval, recorded in the row.

Every R task follows the same pattern, as one change: write the reference case
(it must pass), implement the feature in JX with a documented Java API and a
consumer example, turn the JX column to `pass`, and update the row. A feature whose
React shape cannot exist in Java (untyped spread, element introspection) gets a
typed equivalent with the same observable outcome, marked `equivalent`.

| Task | Milestone | Change | Rows closed | Status |
| --- | --- | --- | --- | --- |
| R-01 | M1 | Cases for untested markup features: custom hooks, function and render props, run-time component choice, dotted component names. A case that fails becomes a defect fix in the same task | 4 untested | ✅ done |
| R-02 | M1 | Cases for untested DOM features: radio, select, textarea, uncontrolled inputs, capture-phase handlers, custom elements, document metadata, resource elements, root error callbacks | 7 untested | ✅ done |
| R-03 | M1 | Reference-only cases for every unsupported row; the JX column reports `unsupported`; results written to `evidence/conformance-results.tsv`; Verify fails on any regression | none; gives every later task a waiting test | ✅ done |
| R-04 | M1 | Typed event model: mouse, keyboard with modifiers, focus, pointer, touch, wheel, composition, clipboard, drag, media and animation events, with `currentTarget` | 1 unsupported, 3 untested | ✅ done |
| R-05 | M1 | Mutation runner over the runtime bridge, core hook API and markup lowering; survivors become new cases until none remains | none; proves the bench detects defects | ✅ done |
| R-06 | M2 | `memo`, with custom comparison | 1 | ✅ done |
| R-07 | M2 | Refs: ref as a component prop, callback refs with cleanup, `useImperativeHandle`, the `forwardRef` and `createRef` equivalents | 5 | ✅ done |
| R-08 | M2 | `useInsertionEffect`, `useEffectEvent`, `useDebugValue`, `Profiler`; reducer lazy initializer; nested `StrictMode` | 4 | ✅ done |
| R-09 | M2 | Optional and default props, typed prop forwarding in place of spread, generic components | 3 | ✅ done |
| R-10 | M2 | `createPortal`, `flushSync` | 2 | ✅ done |
| R-11 | M2 | Typed equivalents of `Children`, `cloneElement` and `isValidElement` | 3 | ✅ done |
| R-32 | M2 | Child positions: a null or boolean child and a nested list each keep one position among their siblings, so a later sibling keeps its state. Found by the `child-slots` case on 21 November 2026; `Children.count` then counts empty positions as React does | 1 | ✅ done |
| R-12 | M3 | `useTransition`, `startTransition`, `useDeferredValue` | 3 | ✅ done |
| R-13 | M3 | `Suspense` and `use` for promises and context; `Promise` and async/await in Java | 2 | ✅ done |
| R-14 | M3 | Promise-based `lazy` component factory; separate chunk loading remains M1-22/M1-23 | 1 | ✅ done |
| R-15 | M3 | `Activity`; `ViewTransition` and `addTransitionType` | 3 | ✅ done |
| R-16 | M3 | Actions: form action functions, `useActionState`, `useFormStatus`, `useOptimistic`, `requestFormReset`, and the deprecated `useFormState` alias | 6 | ✅ done |
| R-17 | M3 | Raw HTML through an explicit, named API equal to `dangerouslySetInnerHTML` | 1 | ✅ done |
| R-18 | M3 | Resource hints: `preconnect`, `prefetchDNS`, `preinit`, `preinitModule`, `preload`, `preloadModule` | 6 | ✅ done |
| R-19 | M3 | Root options: caught, uncaught and recoverable error callbacks, identifier prefix | part of `createRoot` | ✅ done |
| R-20 | M4 | `renderToString`, `renderToStaticMarkup`, on the server-render proof from M1 | 2 | ✅ done |
| R-21 | M4 | `hydrateRoot`; server snapshot for external stores; `useId` across server and client | 1 | ✅ done |
| R-22 | M5 | Streaming: `renderToPipeableStream`, `renderToReadableStream`, with Suspense boundaries | 2 | ✅ done |
| R-23 | M5 | Static rendering: `prerender`, `prerenderToNodeStream` | 2 | ✅ done |
| R-24 | M6 | Resume: `resume`, `resumeToPipeableStream`, `resumeAndPrerender`, `resumeAndPrerenderToNodeStream` | 4 | ✅ done |
| R-25 | M4–M6 | Generated coverage of every HTML and SVG element, attribute and event name React accepts | deepens the `dom:` rows | ✅ done |
| R-26 | M6 | Every case run in every rendering mode that applies: client, static HTML, server render with hydration, lazy route | adds the mode axis | ✅ done: Luca's try-it confirms 715 passes and 133 inapplicable cells; Verify green at eb5a18a, 24 November |
| R-27 | M6 | Individually assessed combined scenarios; approved target at least 6,202 of the fixed 6,328 baseline pairs | adds pair coverage | 🟡 priority: PR112 accepts 321/6,328; R-27-17's complete local matrix reaches 340/6,328 with twelve compiled mutants assertion-detected and exact-commit delivery gates pending. 5,186 applicable pairs still need evidence. Census complete: 6,328 assessed, zero unassessed, 802 excluded. Upper bound 5,526; qualify every applicable pair under the approved fallback, keeping 98% unmet. [Current evidence](ga-react-interactions.md) |
| R-28 | M7 | Class components authored in Java: `Component` lifecycle and `PureComponent` | 2 | 🟡 partial: runtime R-28-01 and class authoring R-28-02a merged; native editor qualification and remaining lifecycle/context/options still open |
| R-29 | M7 | Remaining small surface; split into R-29-01 through R-29-04 below | 9 | 🟡 partial: eight rows merged in PR52 after green local gate and both Verify checks; four scoped mutants killed; cache refresh and deep owner diagnostics remain open |
| R-29-01 | M7 | Runtime version getters, development owner stacks and the legacy batching callback/return contract | 7 | ✅ done for the bounded utility contract: PR52 merged as 8fdbed0 with green gate/Verify; deep Java diagnostic chains remain explicitly assigned to R-29-04 |
| R-29-02 | M7 | Awaited asynchronous `act` for Java test consumers, including flushing, nesting, failure recovery and real production-build rejection | 1 | ✅ done for the asynchronous contract: PR52 merged with green gate/Verify; flush-bypass mutant killed after baseline passed; no synchronous or overlapping-scope parity claim |
| R-29-02b | M7 | Synchronous Runnable act scopes with immediate flush observation, awaited completion, original Java errors and production rejection before callback invocation | refines act | ✅ done in PR [#65](https://github.com/lmrrcc/jx/pull/65): package 40 core/48 compiler/15 plugin; four differential development/production checks pass with 12 inapplicable mode cells; existing async/nested/error paths retained; sync-to-async mutant killed after passing baseline in5/5 candidatee63ea76 campaign,0survived/unusable; integrated905pass175skip/135cases, five byte-identical act files; PR65 merged as 65372bc after the 15-step gate passed in 313s and both Verify checks passed on 0d9e7e8; final integrated 929 passed/175 skipped/138 cases, unchanged 54/6328 pairs |
| R-29-03 | M8–M10 | `unstable_useCacheRefresh` with an exercised server cache owner and invalidation contract; depends on R-30 | 1 | ⬜ open; cache/signal proof merged in PR51. The [native boundary oracle](evidence/cache-refresh-boundary.md) passes four Node and two Chrome dev/prod checks: native refresh does not initiate Flight transport or end the pending server cache; an explicit new request does get a fresh cache. Public reader/provider integration, resource/router ownership and stale/cancellation evidence remain open. No JX binding, refetch equivalence or completion credit |
| R-29-04 | M7 | Preserve useful development owner chains through deep Java/TeaVM element conversion without React-private stack mutation or global Error hooks; accepted limit or implementation required by R-31 | diagnostic depth | 🟡 partial source 8a736b2: creator SPI/cache, opaque-props forwarding, static construction and keyed DOM copies pass 198 JVM, 1,081 conformance and 34 runtime checks. Both recorded tables match; 64 interaction witnesses unchanged. Hot binding, authored locations, focused mutants and publication gates remain open; see [creator evidence](evidence/forwarded-view-creation.md) |

R-29-04 hot-binding follow-up: 🟡 partial local implementation. Root-owned
construction caches, per-position portal binding and canonical keyed reuse pass
116 JVM and 50 runtime checks, including hidden/abandoned renders and independent
TeaVM generations. The prior ordinary-runtime conformance result does not qualify
this newer source. Capacity/retry/remount evidence, opaque/export boundaries,
nullable/Pure/preflight integration, full conformance, mutations and publication
remain open. See [hot binding evidence](evidence/hot-view-binding.md). This does
not advance the persistent compiler or fast-reload latency tasks to done.
| R-30 | M8–M10 | React Server Components: `cache`, `cacheSignal`, the client and server directives and the server-component protocol, behind a decision record after a feasibility proof | 4 | 🟡 partial — Flight PR49 and typed cache/signal/Java continuation context PR51 are merged with green local gates and both Verify checks; combined proof 28 Node + 4 Chrome. [ADR 0007](decisions/0007-react-server-components.md) tracks open directives, general references, server functions and production qualification |
| R-30-04a | M8–M10 | Typed Server Functions and native client form actions through actual Flight, explicit codecs, verified request context and a bounded POST adapter | runnable protocol slice | 🟡 local: 60 core/2 React/53 compiler/15 plugin tests; 12 production React/JX browser/HTTP checks and 28 Node+4 Chrome RSC regressions pass; full integration/mutation/gate/Verify pending; [evidence](evidence/server-functions.md); not the final G0 ABI |
| R-30-04b | M8–M10 | Native form POST/permalink, decodeFormState, separate normal-React HTML SSR and hydration adopting the exact submission without a duplicate call | closes formState/permalink gap | 🟡 local runtime35dc66a + identity73745ad: 42 production +8 actual development StrictMode React/JX checks pass; native no-JS POST, exact-DOM hydration through Node/Web Streams, automatic path/explicit permalink and changed-key rejection, no replay, signature mismatch, two users and denied metadata/authority/limits; prior04b 28 Node+4 Chrome RSC regressions pass; buffered fixed-tree proof, integration/mutation/gate/Verify pending; [evidence](evidence/server-form-postback.md) |
| R-30-04b-REPLAY | M8–M10 | React queues client form actions while hydration is suspended, preserving captured fields and previous-result order through actual server invocation | progressive replay vertical | 🟡 local source 1d9d957: 185 JVM + independent TeaVM, 6 Node, 54 production Chrome and 18 actual development checks pass. Four new checks in each build prove two held submissions, zero early writes/navigation, ordered captured data and previous state, exact DOM retention and later usability. Direct ServerFunction POST/permalink remains distinct; no production runtime change or pair credit. Integration/mutation/gate/Verify and broader R-30 remain open; [evidence](evidence/server-form-progressive-replay.md) |
| R-30-04c | M8–M10 | Generated declarations/manifests and broader typed Flight values, file policy, production streaming and rolling protocol compatibility | broader authoring/protocol | 🟡 split into 04c1/04c2; first generated-registry consumer locally qualified, integration pending; Spring authentication and packaged deployment remain G0 work |
| R-30-04c1 | M8–M10 | Class-file verified Java/JAR metadata, deterministic bounded Maven manifests, generated literal module registries and runtime export-contract checks | reusable reference declarations | 🟡 local source304af18: Maven60core/2React/60compiler/20plugin; 5productionNode checks; 42production+8actual-development StrictMode checks pass; integration/mutation/gate/Verify pending; [ADR0009](decisions/0009-java-reference-manifests.md), [evidence](evidence/reference-manifests.md) |
| R-30-04c2 | M8–M10 | Generated typed proxies/bootstrap, broader Flight codecs and file policy, production streaming and rolling protocol compatibility | general authoring/protocol | 🟡 split into 04c2a/04c2b; no automatic server-cache invalidation or G0 ABI claim |
| R-30-04c2a | M8–M10 | Generated typed native Server Function/form companion factories from verified producer JARs, consumed by both Java entries and browser/SSR bindings | typed Java consumer | 🟡 local source4e4bd92: Maven60core/2React/66compiler/25plugin; 5productionNode +42production +8actual-development StrictMode checks pass; six real-javac generator and five output-ownership contracts include dangling-link RED→GREEN; full integration/mutation/gate/Verify pending; [evidence](evidence/reference-java-factories.md) |
| R-30-04c2b | M8–M10 | Shared client-component props contract/JAR, owned codecs and generated client proxies/directives; broader transport/deployment qualification | remaining authoring/protocol | 🟡 data-props 04c2b1 and child/function/form native-slot 04c2b2 slices locally qualified; broader native-value codecs and deployment remain open; no arbitrary Props serializer or production Spring claim |
| R-30-04c2b1 | M8–M10 | Explicit shared props codec/JAR, generated typed client factories and browser/SSR bootstrap with compiled-entry provenance | runnable data-props client component | 🟡 local source782af21: Maven66core/2React/66compiler/26plugin; 6 new client-props Node +28 RSC Node +5 registry Node; 4 Flight Chrome +42 production actions +8 actual-development StrictMode pass; integration/mutation/gate/Verify pending; [evidence](evidence/client-reference-props.md) |
| R-30-04c2b2 | M8–M10 | Typed native Flight values/children/references with explicit codec ownership, broader transport and deployment compatibility | remaining client boundary | 🟡 local source657958f: schema-owned child/function/form slots and shared JAR/generated bootstrap; Maven73core/2React/66compiler/26plugin, 12normalReactNode+6registryFlightNode, 50production+14actual-development Chrome pass; native deferred child RED→GREEN preserves authored Suspense position and real sibling DOM; general Promise/File/temporary-reference props codecs and production transport/deployment remain open; no opaque Java peers, integration/mutation/gate/Verify pending; [evidence](evidence/native-client-props.md) |
| R-30-04c2b3 | M8–M10 | Typed native Promise props with explicit result codec, stable receiving identity and authored Suspense/error boundaries | bounded Promise vertical | 🟡 local source d2ea9ff: 170 JVM and independent TeaVM bundles; 44 Node +10 Chrome pass, including native React/JX pending/success/null/rejection, repeated adapter decoding and separate concurrent requests; three JX browser failures and a production Flight string-boundary failure reproduced then fixed. Production error redaction has a server-side positive control. File/temporary references, producer cancellation, general streaming/rolling ABI and cache/router ownership remain open; integration/mutation/gate/Verify pending; [evidence](evidence/flight-promise-props.md) |
| R-30-04c2b4 | M8–M10 | Typed File props with explicit native metadata, bounded owned reads and stable receiving handles | bounded File vertical | 🟡 local source 3e71461: 176 JVM and independent TeaVM bundles; 52 Node +18 React/JX Chrome pass, including four new File checks. Native Flight transports bytes/type as Blob; filename/timestamp are explicit. The shared host traverses deferred nodes through public React before cloning. No wire allocation budget, Java-only programmatic construction, upload policy, arbitrary Blob graphs or larger/streaming file claim; integration/mutation/gate/Verify pending; [evidence](evidence/flight-file-props.md) |
| R-30-04c2b5 | M8–M10 | Java-only File construction from owned bytes and explicit metadata, with native normalization and exact timestamps | programmatic File vertical | 🟡 local source 914023b:176 JVM+independent TeaVM,54 Node+22 Chrome pass;two new Node/four Chrome tests prove immediate copy, fresh reads, native MIME/name normalization, signed exact times and bounded empty/binary/max-size construction. Real native execution exposed two boundary defects, fixed in1e4864b/914023b;the integer fix is required by FileSlot too. Larger/streaming creation/reads, upload authority and deployment remain open;integration/mutation/gate/Verify pending; [evidence](evidence/java-file-factory.md) |
| R-30-04c2b6 | M8–M10 | Exact native Flight Date to immutable Java Instant with explicit precision/range and receiving identity | bounded Date value vertical | 🟡 local source86ef8d7:178 JVM+independent TeaVM,58 Node+30 Chrome pass;four new Node/eight Chrome checks prove epoch/negative/both range endpoints, no truncation, brand/metadata validation before codec, unchanged-payload identity and mutation rejection. Distinct identity for equal-valued Dates and native mutability remain open, as do temporary references/transport/deployment;integration/mutation/gate/Verify pending; [evidence](evidence/flight-date-props.md) |
| R-30-04c2b7 | M8–M10 | Typed native Date handle identity, local aliases, mutation and explicit invalid-value envelope | Date identity/mutation vertical | 🟡 local source2b8a084:179 JVM+independent TeaVM,62 Node+34 Chrome pass;four new Node/four Chrome checks prove equal-value distinct identity, alias mutations, invalid/recovery, exact setters and rejection-before-mutation. Native oracle proves raw InvalidDate→null and sender aliases become distinct; declared envelope is an extension, not raw parity. Calendar/locale facade, checkpoints, temporary references and transport/deployment remain open;integration/mutation/gate/Verify pending; [evidence](evidence/flight-date-handles.md) |
| R-30-04c2b8 | M8–M10 | Exact typed temporary-reference ownership with private native sets, bounded forwarding and complete-EOF cleanup | temporary-reference lifecycle vertical | 🟡 local source deb9f5e: 181 JVM + independent TeaVM, 65 Node and 42 Chrome checks pass, including eight new native React/JX ownership checks. Wrong-set collision, slow-body release, reader locks and conditional SSR/browser imports have real regressions. Authenticated action-host integration, generated contracts, arbitrary graphs, main integration/mutation/gate/Verify remain open; no pair credit; [evidence](evidence/temporary-reference-design.md) |
| R-30-04c2b9 | M8–M10 | Exact native Flight BigInt values with shared BigInteger slots and scalar hook comparison | bounded integer vertical | 🟡 local source e2ec0b3: 183 JVM + independent TeaVM, 67 Node and 50 Chrome pass, including two new Node and eight native React/JX browser checks. Exact values, arithmetic, symmetric bounds, validation before codec, value-based state/memo/layout semantics and BigInt/Number distinction are exercised. Other native values, main integration/mutation/gate/Verify remain open; no pair credit; [evidence](evidence/flight-bigint-props.md) |
| R-30-04c2b10 | M8–M10 | Typed native ArrayBuffer/Uint8Array spans, Java factories, identities, bounded copies and mutations | bounded binary vertical | 🟡 local source bfd95d9: 185 JVM + independent TeaVM, 71 Node and 52 Chrome pass, including four new Node and two native React/JX browser checks. Exact span/alias behavior, immediate copies, repeated decoding and native validity/bounds before codec are exercised; Node proves resize failure/recovery. Other typed arrays/DataView/nullable fields, main integration/mutation/gate/Verify remain open; no pair credit; [evidence](evidence/flight-binary-values.md) |
| R-30-04c2b11 | M8–M10 | Additional typed-array and DataView Flight kinds with exact bytes, aliases and aligned Java factories | binary-kind vertical | 🟡 local source 21f5f25: 185 JVM + independent TeaVM, 74 Node and 54 Chrome pass, including three new Node and two native React/JX browser checks. Eleven additional kinds preserve exact float/64-bit bits, empty/nonzero-offset spans and aliases; malformed layouts and invalid backing reject before shared decoding. Nullable slots, collection graphs, element convenience APIs and integration/mutation/gate/Verify remain open; no pair credit; [evidence](evidence/flight-binary-kinds.md) |
| R-30-04c3 | M8–M10 | Request-owned stream cancellation with an explicit producer release contract and public React cache lifetime | bounded ownership composition | 🟡 local source 7122ffe: 170 JVM +48 Node +14 Chrome pass; four new Node and four new browser reference/JX checks cover stream abort without host-close, independent requests, late completion/no byte append, failure/pre-render cleanup, browser abort and navigation-away/remount. Existing cacheSignal API, no automatic Promise cancellation or real database/outbound-fetch cancellation claim. Production streaming/backpressure and rolling ABI remain open; integration/mutation/gate/Verify pending; [evidence](evidence/flight-request-cancellation.md) |
| R-31 | M10 | Parity gate: zero `unsupported`, zero `untested`, only approved exclusions, mutation survivors zero, every case green in every applicable mode; all option-level limits implemented or explicitly accepted | closes the track | ⬜ planned |
| R-31-01 | M10 | Responsive image preload options with actual candidate requests, resource identity and referrer-policy evidence | closes an option-level gap | ✅ done: PR #59 merged as a805810; two JVM option tests and eight React/JX projects pass; integrated bench 903 checks/169 skipped/134 cases; both scoped mutants killed after a passing baseline; 15-step local gate passed in 436 seconds and both Verify checks passed on 4af20f2 |
| R-31-02 | M10 | Typed file input, drop and clipboard snapshots with explicit count budgets and retained native handles | closes an option-level gap | 🟡 local qualification3b7957c: mapped missing-API RED, real named-form and timestamp RED corrected;213JVM/TeaVM32.441s,8focusedprojects11.8s and full1105checks223mode exclusions166cases4.8m pass,77interaction witnesses unchanged. [Evidence](evidence/event-file-snapshots.md); two selected count/identity mutants killed after8/8baseline; restored source/TeaVM/bundles pass8/8again12.4s. Selected integration, gate and Verify pending. Native synthetic drop/paste, no OS clipboard/drag permission or protected-store proof; streaming, transfer items and drag effects remain open |

R-31 qualification-tool follow-up, 2 December: the
[mutation runner](evidence/mutation-runner.md) now rejects infrastructure failures
and process timeouts as unusable evidence instead of counting them as killed
mutations. Its classifier and real child-process checks pass locally; the full gate
and Verify remain pending for the tool fix. Separate browser campaigns detected
both selected owner-source mutations after passing baselines; an earlier timed-out
attempt was correctly rejected as unusable. Historical mutation rows are unchanged;
this does not qualify the complete mutation registry.

R-31-EVENT-DISPATCH, 26 November 2026: 🟡 locally qualified on `9e604a8`.
Functional Java handlers expose React's own bubbling, cancellation, phase,
provenance and prevention/propagation predicates. The real native reference passes
before implementation; six missing-API diagnostics map to the original `.jx`.
After implementation, 213 JVM checks, TeaVM, eight focused projects and the full
1,113-check bench (223 mode exclusions, 167 cases, 5.3 minutes) pass. All 77
existing interaction witnesses remain unchanged. Two scoped predicate mutations
are registered but unrun; selected integration, gate and Verify remain pending.
See [the bounded event contract and evidence](evidence/event-dispatch.md).

R-31-EVENT-TARGET, 26 November 2026: 🟡 locally qualified on `8fcea27`.
The built-in adapter preserves Java target identity by native DOM node, across
getters and delegated handlers in one TeaVM generation. The actual runtime
regression fails in all three interactive JX modes before the fix; native and
static controls pass. Afterward 213 JVM tests, TeaVM and 24 focused browser/mode
projects pass. Replacing a node under the same id retains distinct identity, and
related focus targets match the prior target. The complete run passes 1,121
checks with 223 mode exclusions across 168 cases in 5.0 minutes, adding only its
result row and retaining all 77 existing interaction witnesses. The recreated
target mutant is killed after a 16/16 baseline; three interactive JX projects
fail with 13 passing controls. Restored source, TeaVM and bundles pass all 16
again. Selected integration, gate and Verify remain pending.
See [the ownership contract and evidence](evidence/event-target-identity.md).

R-27 target interaction follow-up `99f1358`: 🟡 locally qualified. Named
assertions relate event targets to functional `useRef` retention and actual
keyed DOM replacement. Eight focused projects pass in 12.8 seconds; complete
conformance passes 1,121 checks / 223 exclusions / 168 cases in 5.2 minutes.
Exactly two interaction rows raise this combined source stack from 77 to 79
witnessed pairs; all case results stay unchanged. Selected-main totals and
publication gates remain separate. No production change or new mutation claim.

R-31 functional component contract repair, 25 November 2026: 🟡 implemented
locally, integration pending. `ComponentType.render` now permits intentional null
output while React retains the mounted hook/effect owner; thrown errors still
propagate. Default memo comparison now agrees with native scalar values across
compatible Java boxed types, retains signed-zero distinctions and keeps opaque
objects by identity. Inexact native longs retain exact Java Long equality. The
new JVM regressions first reproduced both defects (one failure, one error, one
pass), then all three passed. The reactor package and 16 focused differential
checks pass across client/hydrate/static/lazy. Integrated over main `a7a3f62`, the
package passes in 21.820 seconds and the complete bench passes 849 checks with
151 inapplicable cells across 125 cases: client 123 React / 122 JX, hydration 95,
static HTML 101 and lazy 106 per side. Only the two new case rows are added to the
recorded results; interaction evidence stays 54/5460.
Both scoped mutants are killed after the unmutated baseline passes:
`component-null-rejected` by `empty-render`, and `memo-boxed-type-equality` by
`memo-scalars`; zero survivors or unusable mutations. The scratch evidence is
`jx-mutation-14936589724776533921`, with source `bab19c3`. Final integration and
publication completed in PR #54, as recorded below. No interaction-
pair credit or general R-31 completion is claimed.

R-31-SERVER-SINK, 25 November 2026: ✅ done in PR #64. The synchronous
Java `HtmlSink` overload of `PipeableStream.pipe` now returns a delivery promise.
Previously a thrown write left the consumer pending: the new differential case
passed on native React/Node and failed on JX before the fix. Delivery now rejects
with the original Java failure for first/late writes or `end`, stops subsequent
callbacks, and is independent of renderer readiness. The case also checks a
second pipe rejection, abort with successful fallback delivery, UTF-8 across
multiple chunks, late data, and an unaffected sibling request. Package passes
40 core, 48 compiler and 15 plugin tests; focused 2/2 Node checks and all 34 SSR
checks pass (102 browser-mode cells inapplicable). Native Node Writable
completion/backpressure/disposal remains host-owned. The pre-GA return descriptor
change requires consumer recompilation; ordinary statement calls remain valid.
The sink-failure mutant was killed by this case after a passing baseline, within
the five-mutant `e63ea76` candidate campaign (5 killed, zero survived/unusable).
That integrated candidate passes 905 checks /175 skipped across 135 cases; all
five sink implementation/consumer files match this slice byte for byte. Scratch:
`jx-mutation-7730846870036546774`. PR [#64](https://github.com/lmrrcc/jx/pull/64)
merged as `ce25b13` after the 15-step local gate passed in 304 seconds and both
Verify checks passed on `8d491d4`. The final integrated bench passes **929 checks
/175 skipped across 138 cases**: client 136 reference /135 JX, hydrate 104, static
110 and lazy 115 per side. All 54/6328 registered pairs remain unchanged. No new
feature-pair credit or general stream-option parity is claimed. The lifecycle follows the public
[React stream contract](https://react.dev/reference/react-dom/server/renderToPipeableStream)
and [Node Writable lifecycle](https://nodejs.org/api/stream.html#class-streamwritable).

Sink integration candidate `256b2d1`, with class lifecycle authoring and responsive
preloads: package **47 core, 2 React, 52 compiler and 15 Maven-plugin tests**
passes in 35.321 seconds. The complete bench passes **905 checks /175 skipped
across 135 cases** in 3.4 minutes: client 133 reference /132 JX, hydrate 101,
static 107 and lazy 112 per side. Its five sink implementation/consumer files
remain byte-identical to the successful mutation candidate `e63ea76`.
All 54/6328 registered interaction pairs remain unchanged. This is the earlier
integration candidate; the final merged qualification is recorded above.

R-31-SERVER-BOOTSTRAP, 25 November 2026: ✅ merged in
PR [#66](https://github.com/lmrrcc/jx/pull/66) as `d683c4d`.
Typed string/separate CSP nonces and trusted inline bootstrap source work through
the native pipeable/readable renderers; both static prerender variants emit
bootstrap source and all four static entry points reject request-specific nonces.
Two JVM option tests and two differential Node-to-Chrome CSP checks pass; the
related SSR suite passes 36 checks with 108 inapplicable mode cells. Exact HTML,
two-response isolation, allowed execution/styles and denial under a mismatched
policy are asserted. A React classic-preload object-nonce defect is explicitly
tested and retained as an upstream limitation. Integrated source `0da2b25`
passes 47 core/4 React/52 compiler/15 Maven-plugin checks and the complete bench:
907 passed, 181 skipped, 136 cases, unchanged 54/6328 interaction pairs. The three
scoped bootstrap mutants are now killed by `server-bootstrap` after a passing
baseline in joint candidate `f49b48f`/source `193181f`: seven total mutants killed,
zero survived/unusable, with 931 passed/181 skipped/139 cases and the same pair
evidence. This branch's bootstrap source is byte-identical. The final 15-step
local gate passed in 335 seconds; both
[PR Verify](https://github.com/lmrrcc/jx/actions/runs/45696891784) and
[push Verify](https://github.com/lmrrcc/jx/actions/runs/45696708415) passed on
`224f6a1`. Final integrated results are 931 passed/181 skipped/139 cases,
unchanged 54/6328 pairs. No new pair credit or general CSP/SSR qualification is added.
See the [bootstrap contract and evidence](evidence/server-bootstrap.md).

R-31-SERVER-RESUME-NONCE, 26 November 2026: ✅ bounded slice merged through
[PR 67](https://github.com/lmrrcc/jx/pull/67) as `5cb1746`; original focused qualification at
`7686627`. Both native resume variants now have a Java/React differential
consumer exercising fresh script/style nonces after a trusted postponed-state
JSON round trip, exact output, two-request isolation, bootstrap preservation and
real Chrome CSP allow/deny behavior. Two focused checks pass with six inapplicable
mode cells; package passes 47 core/4 React/52 compiler/15 plugin. Static fixture
scripts receive only pre-asserted hashes; no general CSP host policy is claimed.
The shared server-option candidate `eb536cd` passes 943 checks/217 skipped/145
cases, including this case, with byte-identical consumer/reference files. Its row
is retained; the later main integration passes 933 checks/187 skipped/140 cases
and the 15-step gate in 353 seconds on `df76df8`. The spec has since been strengthened
to reject an empty second continuation and compare both responses against React;
both focused client checks pass in 6.6 seconds on `ac0a577`. The final 15-step
gate passes in 303 seconds on `5cc8079`, with 933 passed/187 skipped/140 cases
and unchanged 54/6328 pair witnesses. Both
[PR Verify](https://github.com/lmrrcc/jx/actions/runs/45764255030) and
[push Verify](https://github.com/lmrrcc/jx/actions/runs/45764249693) passed on
that exact head. No added pair or mutant credit or general SSR/CSP qualification
is claimed; the broader R-31 task remains open.
Details are in the bootstrap evidence record above.

R-31-SERVER-HEADERS, 26 November 2026: ✅ bounded slice merged through
[PR 68](https://github.com/lmrrcc/jx/pull/68) as `ef7e9d3`.
Typed immutable Link snapshots normalize Node/Web callbacks;
an explicit positive UTF-16 header budget is preserved across builders. Initial
render/prerender supports the options; resume rejects them. Callback failures
remain observable through onError even when React continues the body. Source
tests cover four renderers, request isolation, deduplication, budget/empty cases
and original Java errors. Package passes 47 core/7 React/52 compiler/15 plugin;
the focused run passes two checks with six inapplicable cells, including all
eight marked R-27 header/resource witnesses on both sides. Full bench passes
911 checks, 193 skipped, 138 cases: client 136/135, hydrate 101, static 107, lazy 112.
All eight new witnesses and the 54 prior ones pass, bringing recorded evidence to
62/6328 pairs (6266 open). Both header mutants were killed by this case after a
passing baseline in the five-mutant `eb536cd` campaign, with zero survivors or
unusable mutants. This is the header quota of two, not a full-catalog run.
Final integration over resume PR67 passes 935 checks/193 skipped/141 cases,
client 139/138, hydrate 104/static 110/lazy 115, with both result tables matching and
all 62/6328 pair witnesses passing. The 15-step local gate passed in 346 seconds
on `426cc08`, followed by both
[PR Verify](https://github.com/lmrrcc/jx/actions/runs/45767190940) and
[push Verify](https://github.com/lmrrcc/jx/actions/runs/45766891658).
Production HTTP/103 integration and the broader R-31 gate remain unqualified.
See the [header contract](evidence/server-resource-headers.md).

R-31-SERVER-IMPORT-MAP, 26 November 2026: ✅ bounded slice merged in PR69 as
`b9d8f67`; broader R-31 remains partial. A copied, bounded schema supplies imports, nested scopes and
integrity metadata; native dictionaries preserve special keys and blocked
targets. Four initial renderers accept it, resume rejects it. The browser case
verifies real module resolution, SRI denial, script escaping and nonce propagation.
The focused comparison passes 2 checks (6 inapplicable cells), including strict
integrity-error accounting after independent review. Integrated source `8c5c337`
passes 56 core/10 React/54 compiler/15 Maven package tests and the complete bench:
937 passed, 199 skipped, 142 cases; client 140 reference/139 JX, hydrate 104,
static 110, lazy 115 per side. All 62/6328 existing interaction pairs pass.
Both scope-dropping and integrity-dropping mutations were killed by this case
after a passing baseline in the five-mutant `eb536cd` campaign, with zero
survivors or unusable mutants. This slice's quota is two. Final integration preserves
the same 937/199/142 result and 62/6328 pair witnesses; the 15-step gate passed in
377 seconds on `00d4828`, followed by both
[PR Verify](https://github.com/lmrrcc/jx/actions/runs/45771288979) and
[push Verify](https://github.com/lmrrcc/jx/actions/runs/45771188348).
No new pair credit or cross-browser qualification is claimed. See the
[import-map contract](evidence/server-import-map.md).

R-31-COMPONENT-CLONES, 25 November 2026: 🟡 combined local verification passed;
publication gates pending. Source `cc929bb` passes 180 JVM, 1,041 full bench and
32 runtime checks; both copy mutants are killed after baseline at `e296d4a`.
Typed component factories and props-updater copies preserve descriptor/key/ref
ownership without reflection or a return-descriptor break in the old factories.
The new Java/React consumer exercises functional state, native class peers,
children, refs and key resets; both named interaction assertions pass in all
declared modes, within the combined 64 registered pairs. Markup lowering/editor projection is unchanged;
cloning widened/opaque/fragment/provider values and inferred markup types is not
declared complete. See the [typed copy contract](evidence/component-clones.md).

R-31-NATIVE-WRITABLE, 26 November 2026: ✅ bounded slice merged in PR70 as
`8da61ba`; production HTTP qualification and broader R-31 remain partial.
Package passes 56 core/10 React/54 compiler/15
Maven checks and compiles two additional `.jx` consumers; three differential
cases pass 6 Node checks, with 18 inapplicable cells. Multiple ready Suspense
boundaries pause output until drain, asynchronous write/final errors preserve the
native Error, and a real HTTP client disconnect aborts only its owned render while
another response completes. The host explicitly observes terminal delivery and
owns disconnect cancellation; no hard buffering limit is inferred from a
high-water mark. Integrated source `5643be9` passes the full bench: 943 checks,
217 skipped, 145 cases; client 143/142, hydrate 104, static 110 and lazy 115 per
side. All 62/6328 registered pairs stay green. The native-destination mutant is
killed by four cases after an unmodified full baseline. Final integration preserves
the 943/217/145 result and 62/6328 pairs; the 15-step gate passed in 368 seconds
on `02d2ddf`, followed by both
[PR Verify](https://github.com/lmrrcc/jx/actions/runs/45775162282) and
[push Verify](https://github.com/lmrrcc/jx/actions/runs/45775023854).
No pair credit or production HTTP qualification is added. See the
[native destination evidence](evidence/server-native-writable.md).

Final integration over PR53 (`198c0b8`) preserves the tested functional source
and consumers byte for byte. The package passes 40 core, 48 compiler and 15 Maven
tests. The complete bench passes 871 checks with 169 inapplicable cells across
130 cases: client 128 React / 127 JX, hydration 97, static HTML 103 and lazy 108
per side. Both recorded result tables remain unchanged after the rebase; pair
evidence stays 54/6328. Source is `49c4725`. The two scoped mutants were qualified
on the identical prior source; no full-catalog mutation result is implied.
PR [#54](https://github.com/lmrrcc/jx/pull/54) merged as `adcf22b` after the
15-step local gate passed in 383 seconds and both
[PR Verify](https://github.com/lmrrcc/jx/actions/runs/45605539203) and
[push Verify](https://github.com/lmrrcc/jx/actions/runs/45605222192) passed on
`c6a6dba`.

R-28-SCALAR prerequisite, 25 November 2026: ✅ merged in
[PR #46](https://github.com/lmrrcc/jx/pull/46) as `03d9190`. Class-runtime work
exposed an existing numeric bridge defect: TeaVM's Java-object conversion can
merge signed zeros before React compares them. The isolated repair preserves the
native scalar path and native dependency arrays. The initial three browser
regressions failed before the repair and passed afterward. This standalone
prerequisite also passes 36 runtime-package JVM tests and all 16 Chrome runtime
checks, including strengthened commit/effect assertions. The full 14-step local
push gate and both Verify checks passed:
[push CI](https://github.com/lmrrcc/jx/actions/runs/45553740461) and
[PR CI](https://github.com/lmrrcc/jx/actions/runs/45553791574). See the
[runtime contract and compiling consumer](runtime.md#signed-zero-boundary-regression).
It enables no class-component API and adds no feature-pair coverage; R-28 remains
open.

R-29 contracts, 25 November 2026: version getters read the actual installed React
exports, rather than duplicating a build-time constant. Browser version methods
must not import server-only entry points; server/static versions stay on their
corresponding adapters. `ReactDiagnostics.captureOwnerStack()` returns React's
development owner stack, or null outside an owner/when the production export is
absent. `React.unstableBatchedUpdates(Supplier<T>)` invokes React's legacy export,
preserves the Java return value and propagates callback failures; modern roots
already batch automatically. `ReactTesting.act(Supplier<Promise<T>>)` is an
asynchronous, always-awaited test boundary. It delegates flushing to React,
assimilates the returned thenable immediately and requires the host to configure
the React test environment explicitly. It rejects in production. Synchronous
`act` overloads and Server Components cache refresh are not claimed by this slice.
Completion requires compiling Java consumers and differential assertions for
actual callback return/failure, async DOM/effect flushing, nested awaited scopes,
owner availability and actual development/production React bundles.

The first R-29 run exposed a diagnostic limitation: React bounds each element's
creation stack to ten frames, and its owner formatter discards a stack missing
the React rendering frame. A deep TeaVM conversion chain can therefore produce
an empty owner-stack string during an active development render/effect. Empty is
not null. The adapter preserves that raw result, and an explicit interoperability
fixture checks a real named React owner of a Java component. This does not qualify
full Java owner-chain diagnostics; R-29-04/R-31 remains open. No private React
stack field, fabricated frame or global Error hook is used to hide this limit.
The [owner-stack investigation](evidence/owner-stack-investigation.md) records the
installed-source evidence, why source maps cannot restore discarded frames and
the public-API renderer boundary that a future correction must qualify.

R-29 focused evidence, 25 November 2026: Maven package with compiling consumers
passes (21.129 seconds), then the four new case IDs pass 14 checks with 18
inapplicable cells. Client: 4/4 reference and 4/4 JX. Hydrate, static HTML and lazy:
1/1 per side. The production case bundles the actual production React packages
and verifies null diagnostics and `act` rejection without invoking the callback.
The development `act` case checks completion-time DOM/effect snapshots, including
an effect-triggered second update, a pending gate, Java result identity, awaited
nested scopes, synchronous/asynchronous rejection, subsequent recovery and unmount
cleanup. No full conformance table, mutation campaign or Verify result is claimed
from this focused run. Eight newly supported/equivalent rows expand the current
feature universe from 104 to 112, or 6,216 candidate pairs; they add no R-27 pair
witnesses by merely sharing a fixture.

R-29 full bench, 25 November 2026, on base `1ba8c1d`: **801 passed, 151 skipped**
across 119 case IDs (3.2 minutes). Client: 117 reference / 116 JX; hydrate 89,
static 95 and lazy 100 per side. All applicable cells pass and the case table is
recorded; the unchanged 42 pair witnesses now cover 42/6,216 candidates, leaving
6,174 open on this branch. Production manifests contain actual React and React
DOM production modules and no development modules; production browser versions
match the manifest pins. Four new curated mutants are registered for missing act
flushing, owner stacks, batching return values and runtime versions, but have not
been executed. This is not the local push gate or Verify, and R-29 remains partial.

R-29 integrated evidence, 25 November 2026, code `ab30bef` on merged Flight
`5fa53c0`: Maven package passes in 22.310 seconds; the four utility cases pass
14 focused checks with 18 inapplicable cells. The complete bench passes **839
checks, 169 skipped, across 126 case IDs** (4.5 minutes): client 124 reference /
123 JX, hydrate 93, static 99 and lazy 104 per side. All 54 existing interaction
witnesses pass; the eight utility rows expand the active universe to 113 features
and 6,328 candidate pairs, leaving 6,274 without complete evidence. No new pair
is credited from merely sharing a utility fixture. The four scoped utility
mutants subsequently passed their own qualification: the unmutated scratch bench
passed, then **4 killed, 0 survived, 0 unusable**. `act-utilities` killed
`act-flush-bypassed`; `runtime-utilities` killed `owner-stack-dropped`;
`runtime-utilities` and its production case killed `batch-return-dropped`;
those two plus `server-runtime-versions` killed `runtime-version-stale`.
The source revision was `c65598a` (`ab30bef` utility code), retained in scratch
`jx-mutation-3915892923157282960`; the rebased utility source `52eb29e` is
equivalent. The catalog has 120 entries after including merged class authoring;
the historical full campaign remains 100 and is not rerun or extended by this
scoped campaign. Publication gates remain pending.

After integrating merged `.jx` class authoring (`3e1db97`), the complete R-29
bench passes **847 checks, 169 skipped, across 127 case IDs** (3.9 minutes):
client 125 reference / 124 JX, hydrate 94, static 100 and lazy 105 per side.
Maven package passes 34 core, 48 compiler and 15 Maven-plugin tests in 22.539
seconds. All 54 interaction witnesses remain green among 6,328 active candidate
pairs. This is source `52eb29e`; scoped mutation source equivalence is recorded
above. These checks precede the full push gate and Verify; R-29 remains partial.

Final integration preserves the merged request-cache/continuation changes from
[PR #51](https://github.com/lmrrcc/jx/pull/51), merge `a7a3f62`, whose 15-step gate
passed in 287 seconds and whose [push Verify](https://github.com/lmrrcc/jx/actions/runs/45587877665)
and [PR Verify](https://github.com/lmrrcc/jx/actions/runs/45588054123) are green.
The rebased R-29 utility source is `79b0d28`; utility assertions and the four
mutant targets are unchanged. The final tested head `f0b5a5b` passed the 15-step
local gate in 285 seconds and both Verify checks before [PR #52](https://github.com/lmrrcc/jx/pull/52)
merged as `8fdbed0`. R-29 remains partial because cache refresh and deep owner
diagnostics have their own unfinished slices.

Audit, 23 November 2026: R-16's primary action APIs and browser cases are delivered,
but `useFormState` has no Java API or case and remains excluded in the feature
register. Add the alias and a differential consumer case, or obtain an explicit
scope decision; an exclusion is not completion under the all-features goal.
Resolved the same day: `Hooks.useFormState` and `Hooks.useFormStateAsync` are
deprecated aliases of the action-state hooks, with the differential case
`form-state`; the feature row is `equivalent`.
Other rows marked supported have recorded limits: `useActionState` lacks permalink,
ViewTransition's callback gap is addressed by the local slice below, resource preloads lack
image source-set/sizes, and external stores lack server snapshots (R-21). Include
these in R-31 acceptance; export-name coverage alone is insufficient.

R-30-04b locally exercises explicit Server Function permalinks, automatic component
path keys and the native formState handoff in initial pipeable/readable SSR and
hydration, including actual development StrictMode. Broader wire values and
integration qualification remain open; see the [bounded proof](evidence/server-form-postback.md).
Combined local qualification, 25 November 2026: source `cc929bb` integrates
nullable class state/checkpoints, native defaults, typed copies, legacy callbacks,
ViewTransition, files and native server delivery. **180 JVM tests, 1,041 full bench
checks and 32 runtime checks pass**; all 64 registered interaction witnesses remain
green. Two scoped campaigns at `e296d4a` and `4dcaf41` kill all sixteen selected mutants after their passing baselines, with no survivors or unusable mutations. Journal-specific mutations and focused publication gates remain pending. See
[the exact source boundaries and remaining work](evidence/react-options-integration.md).
This does not complete R-27–R-31 or G0.

Follow-up integration, 26 November 2026: source `5b2b024` combines class
authoring/live defaults, absent configuration, native materialization/portal
identity and exact skipped-owner checkpoints. **192 JVM, 1,081 complete bench
checks and 34 runtime checks pass**; 223 mode exclusions and 64/6,328 pair
witnesses remain unchanged. Five new result rows are recorded. New/retargeted
mutations and focused publication gates remain pending; see
[combined class/owner evidence](evidence/react-class-owner-integration.md).

R-31-VIEW-TRANSITION, 25 November 2026: 🟡 local typed implementation with 32/32
focused checks and package 47 core/8 React/52 compiler/15 plugin tests passed;
combined full bench passes 1,041 checks on `cc929bb`; all four curated mutants
are killed after a passing baseline at `4dcaf41`. Publication gates remain open.
The old options constructor is preserved. The new options expose all five class
props as strings/type maps, name tokens, refs and all four callbacks with native
cleanup. Actual Java consumers exercise shared identity, classes, callback and
animation lifetimes, and original Java errors at the browser reporting boundary.
The time-based animation binding is an explicit WAAPI subset. React 19.3.1's
object-name pseudo-selector mismatch is retained and documented rather than
advertised as fixed. See [scope and evidence](evidence/view-transition-options.md).

R-31-FORM-FILES, 25 November 2026: 🟡 focused and combined local qualification passed; publication pending.
Typed `FormData.Value`/`Text`/`File` entries preserve order and duplicates while
the existing text methods retain their first-entry/filter semantics. The Java-only
consumer handles real files through native `useActionState`/`useFormStatus`, with
generation-local file identity and fresh bounded binary reads. Final package:
51 core, 48 compiler, 15 Maven tests; final focused consumer and five existing-form
cases: 48/48 checks across eight React/JX projects, including signed timestamps,
empty text and malformed/detached native-read results. Combined full bench passes
1,041 checks and all three curated mutants are killed after a passing baseline
at `4dcaf41`; publication gates and Verify remain pending. The 8 MiB whole-file read policy does not qualify slicing,
streaming, cancellation, HTTP uploads or server security; R-31 remains open.
See the [contract and evidence](evidence/form-data-files.md).

R-31-DRAG-EFFECTS, 26 November 2026: 🟡 focused qualification passed at
`6acd0e9`, based on event-file source `3b7957c`; publication pending. Typed `Event.DropEffect` and
`Event.EffectAllowed` preserve native values and browser-owned write constraints,
with explicit absence/unknown/default-adapter behavior. A native React physical
drag oracle passed before implementation; the final selected package passes
216 JVM checks, including three new value/legacy-adapter contracts. The shared
drag/transfer/files run passes 24/24 across eight projects, including the final
invalid-input/clipboard assertions. No full matrix, new
interaction credit, mutation campaign or publication acceptance is claimed.
Transfer items, custom drag images and other engines remain open. See the
[contract and evidence](evidence/typed-drag-effects.md).

R-31-FORM-STATUS, 25 November 2026: ✅ merged PR #56. `FormStatus.action()`
preserves the submitted Java function, a button override or the action-state
dispatcher; a native React function returns a stable Java handle that can be passed
back unchanged. `actionUrl()` preserves the URL alternative observed in the pinned
runtime during an `onSubmit` transition. The expanded existing `form-status` case
passes all eight React/JX projects, including repeated submissions after a parent
render, native React interoperability/replay, no parent form and the URL path with
no navigation or automatic reset. The related actions/queues/reset/optimistic
regression run also passes **64/64** checks across eight cases and four modes.
Integrated over derived-state candidate `021bc02`, now merged as `84eb8cd` (PR55),
the package passes 42 core, 48 compiler and 15 Maven tests. The full bench passes
879 checks with 169 inapplicable cells across 131 cases: client 129 reference /
128 JX, hydrate 98, static 104 and lazy 109 on each side. Both recorded result
tables match; interaction evidence remains 54/6328. Source `b02009e` and the
qualified mutation source `29f2914` are byte-identical for this capability. Both targeted
mutants are killed by `form-status` after the unmutated baseline passes, with zero
survivors or unusable mutations: dropped submitted action and recreated native
action identity. The scratch run is `jx-mutation-15150223461760006907`.
PR [#56](https://github.com/lmrrcc/jx/pull/56) merged as `cc87f95` after the 15-step
gate passed in 308 seconds and both
[PR Verify](https://github.com/lmrrcc/jx/actions/runs/45629724187) and
[push Verify](https://github.com/lmrrcc/jx/actions/runs/45623547938) passed on
`1b65e70`. This adds no case ID or
feature-pair claim. The original
three-argument constructor remains available; record patterns/equality now include
the two new action alternatives, as documented in [the language guide](language.md).

R-31-01 — responsive image preloads (merged PR #59): extend `Resources.Options` with
`imageSrcSet`, `imageSizes` and `referrerPolicy`, retaining its seven-argument
constructor. The new options are immutable copies; image-specific settings require
`as="image"`. Candidate selection, resource equivalence and request behavior remain
owned by React and the browser. The `image-preload` Java consumer and differential
case must prove actual candidate requests, no-referrer behavior, source-set/sizes
deduplication, the legacy constructor, static HTML and hydration. On 25 November,
the case passed all eight React/JX mode combinations and both option-contract JVM
tests passed. Integrated source `33a2fae` on merged lifecycle authoring
`338872c` passes 47 core, two React options, 52 compiler and 15 plugin checks plus
the full bench: 903 passed /169 skipped /134 cases, unchanged 54/6328 interaction
pairs. Client is 132 reference /131 JX, hydrate 101, static 107 and lazy 112 per
side; all 15 reporter checks pass.
Both preload mutants were killed after a passing baseline in the five-mutant
`e63ea76` integration campaign (5 killed, zero survived/unusable); its six preload
implementation/consumer files match this slice byte for byte. PR #59 merged as
`a805810` after its 15-step gate passed in 436 seconds and both Verify checks
passed on `4af20f2`; no blanket
preload or browser qualification follows from this slice. See the
[focused evidence](evidence/responsive-preload.md).
Adding record components preserves the old constructor and accessors but extends
the record's structural equality and textual representation.

R-01 result, 21 November 2026: all four cases passed on JX without a defect; the
rows are now `supported` (three) and `equivalent` (dotted names).

R-02 result, 21 November 2026: five of the seven cases passed at once. Document
metadata and hoisted styles failed because JX wrapped every text child in a
fragment, which `title` and `style` reject; text children are now plain strings,
and all seven rows are `supported`.

R-03 result, 21 November 2026: 41 reference-only cases cover all unsupported rows,
including the ten server and static rendering functions, which run in Node. The
reference passes every one. `docs/evidence/conformance-results.tsv` records the
table, and the bench fails when a run differs from it.

R-04 result, 21 November 2026: `jx.Event` gained typed accessors for every event
family and `jx.EventTarget` was added. Four event cases pass on both sides; no row
is `untested` any more, and 48 rows are `unsupported`.

R-05 result, 21 November 2026: 34 curated mutants; the first run killed 33. The
survivor (layout effects ignoring their dependencies) showed a missing case, which
was added as `layout-effect-dependencies`; rerun alone, that mutant is now killed.
Results are in `docs/evidence/mutation-results.tsv`. The mutants are hand-written,
not generated, so this measures the listed defects only.

R-26 acceptance, 24 November 2026: all four rendering modes are wired into the bench.
The complete local run passes: client 104 reference / 103 JX, hydrate 79 per side,
static HTML 85 per side, and lazy route 90 per side (715 checks, 133 structurally
inapplicable cells across 106 case IDs). The lazy totals
include the two new loading and failure/retry scenarios. The host/route static
import graph and TeaVM source maps must prove that cases are absent from the
initial download, alongside real request timing, error UI and explicit retry.
DOM element, attribute and event comparisons use the same mode on both sides.
Root-owning scenarios and the unknown route have explicit lazy exclusions;
`error-reporting` retains its uncaught root-error policy. Details and commands are
in the [bench guide](../tests/conformance/README.md) and
[ADR 0005](decisions/0005-lazy-module-boundary.md).

Try it after the Maven build: `npm run test:bench`. Run the two new curated
mutations separately, with no concurrent build or browser suite:
`java tools/MutateBench.java --only lazy-route-eager,lazy-host-includes-cases`.
The scoped run on 24 November killed both mutants: early activation fails the
lazy cases; an eager case registry fails `lazy-route-loading`'s source-map check.
Neither mutant survived or failed to compile. This does not replace the complete
mutation evidence table or claim a full 102-mutant rerun. Luca's try-it run reports
715 passed, 133 skipped and an exact match with the recorded table. Together with
[green Verify at eb5a18a](https://github.com/lmrrcc/jx/actions/runs/45372691183),
this closes R-26.

### R-28 implementation slices

Split before implementation on 24 November 2026. The [class runtime decision](decisions/0006-java-class-components.md)
requires actual React classes with typed Java peers, native queues and shallow
state merges. Functional components remain the foundation; `jx.Component` remains
the annotation. Runtime support does not imply `.jx` class authoring, complete
lifecycle parity or preserved class state across hot replacement.

| Task | Deliverable | Status |
| --- | --- | --- |
| R-28-01 | Explicit Java descriptors and schemas; actual React Component/PureComponent; typed partial updates, basic lifecycle/snapshots/refs and compiling consumer with browser comparison | ✅ done: PR [#48](https://github.com/lmrrcc/jx/pull/48), merged `ccfcb2d`; 34 core, 41 compiler, 15 Maven tests and 825 integrated bench checks; three scoped mutants killed; local gate 14/14 and both Verify checks passed. Native IDE and broader class qualification remain separate tasks |
| R-28-02 | `.jx` class authoring, generated field projections and patches, diagnostics and native editor projections | 🟡 in progress: split into compiler/consumer slice 02a and editor qualification 02b; no completion credit yet |
| R-28-02a | Direct native class declarations in `.jx`, generated typed schemas and immutable state-patch builder, class tags/refs, mapped diagnostics and compiling/browser consumers | ✅ merged PR #50 at 3e1db97: 34 core, 48 compiler, 15 Maven and 10 LSP tests pass; generated class consumer passes 8/8 projects; integrated bench 833 checks/151 skipped/123 cases and unchanged 54/5460 pairs; snapshot mutant killed after baseline passed; 15-step local gate and both Verify checks passed |
| R-28-02b | Qualify class-aware Java completion, navigation, rename and inspections in both native IDE adapters, including incomplete editor source | 🟡 partial: 152 IntelliJ SDK tests, installed VSIX class/context/derived/nullable consumer, real dev Start/Stop, restricted profile and independent JDT checks pass; same-project structural VS Code rename implemented. Native field insertion, method/class inheritance gutters and JX-child discovery are qualified, including actual navigation, unsaved/deleted children and two-module isolation. Per-file hierarchy maintenance scans one edited JX file and none for unrelated Java edits; full-query/module-projection latency remains open. Targeted 100-component costs are recorded, not a GA latency claim. Other gutter categories and broader native action parity remain open; publication pending. [Evidence](evidence/class-native-editors.md), [field regression](evidence/native-field-insertion.md), [method gutters](evidence/native-java-gutters.md), [hierarchy](evidence/native-jx-inheritors.md), [incremental follow-up](evidence/native-hierarchy-incremental.md). |
| R-28-03 | Context, derived state/error lifecycle, error information, SSR/hydration/lazy qualification and remaining class API options; split below | 🟡 in progress: native context, derived props and error lifecycle merged; compiler declaration sugar and remaining options are separate slices |
| R-28-03a | Native contextType through additive typed factories; constructor/current context, Pure/SCU bypass, defaults/null, retained state and Activity lifecycle | ✅ done: PR [#53](https://github.com/lmrrcc/jx/pull/53), merged `198c0b8`; package 37 core/48 compiler/15 Maven tests; 855 checks/169 skipped/128 cases, unchanged 54/6328 pairs; captured-context mutant killed after baseline passed, zero survived/unusable; local gate 15/15 in 308 s and both Verify checks passed on `30a8911`; native instance retention preserved, no disposal guarantee |
| R-28-03b | Pure derived-state-from-props with typed partial patches, null updates and native render timing | ✅ done: PR [#55](https://github.com/lmrrcc/jx/pull/55), merged `84eb8cd`; package 42 core/48 compiler/15 Maven tests; 879 checks/169 skipped/131 cases, all 40 class cells pass, unchanged 54/6328 pairs; dropped-derivation mutant killed after passing baseline, zero survived/unusable; local gate 15/15 in 377 s and both Verify checks green on `021bc02` |
| R-28-03c | Derived error state plus committed didCatch, checked Java error/component-stack information and recovery | ✅ done: PR [#57](https://github.com/lmrrcc/jx/pull/57), merged `6ebfc76`; package 47 core/48 compiler/15 Maven tests; 887 checks/169 skipped/132 cases, all 48 class cells pass; strict error reports pass 8/8 focused projects; reporting mutant killed after a passing baseline, zero survived/unusable; local gate 15/15 in 342 s and both Verify checks passed on `baa2da5`; native diagnostic and server-error limits remain explicit |
| R-28-03d | Direct `.jx` context/derived-state/error declarations, checked signatures, generated descriptors and editor projections, with a composed browser consumer | ✅ merged PR #58 at 338872c: integrated 47 core/52 compiler/15 Maven/10 LSP tests; full bench 895 checks/169 skipped/133 cases, all 56 class cells and unchanged 54/6328 pairs; strengthened expected-error assertions pass 8/8; real-core javac and source-mapped editor projections verified; scoped compiler mutant killed after a passing baseline; 15-step gate passed in 352 seconds and both Verify checks passed on 0011c1d; native IDE qualification remains separate |
| R-28-03e | Typed third nextContext argument for should-update through an additive context-aware descriptor policy, then `.jx` overload support | ✅ done: PR [#60](https://github.com/lmrrcc/jx/pull/60), merged `3815001`; package 51 core/2 React/53 compiler/15 Maven/10 LSP; 911 checks/169 skipped/135 cases, all 64 class cells pass, unchanged 54/6328 pairs; explicit and generated policies preserve current versus pending values and take precedence over the old override; two scoped mutants killed after passing baseline, zero survived/unusable; local gate 15/15 in 373 s and both Verify checks passed on `251aaa7`; native IDE qualification remains separate |
| R-28-03f | Nullable direct state patches with native queued callbacks, no-op identity, mixed-update ordering and ordinary `.jx` calls | ✅ done: PR [#61](https://github.com/lmrrcc/jx/pull/61), merged `a93e325`; original JX failed all three interactive modes while React passed; integrated package 54 core/2 React/53 compiler/15 Maven/10 LSP; final full bench 919 checks/169 skipped/136 cases and all 72 class cells pass; unchanged 54/6328 pairs; callback-dropping mutant killed after passing baseline, zero survived/unusable; local gate 15/15 in 348 s and both Verify checks passed on `1c23a22`; typed null preserves updater and constructor guards |
| R-28-03g | Custom PureComponent should-update policies through typed descriptors and ordinary `.jx` declarations | ✅ done: PR [#62](https://github.com/lmrrcc/jx/pull/62), merged `39dd3ce`, tested head `035e6ab`; two JVM guard regressions red then green; integrated package 56 core/2 React/54 compiler/15 Maven/10 LSP and full 927 checks/169 skipped/137 cases, including all 80 class cells; native warning preserved; unchanged 54/6328 pairs; policy-omission mutant killed after passing baseline on f49b48f, zero survived/unusable (one of the seven scoped mutations); local gate 15/15 in 311 s and both Verify checks passed |
| R-28-03h | Remaining class options, split into nullable state runtime and further supported legacy/authoring options | 🟡 nullable state slice 03h1 passes focused qualification; integration pending; no remaining-option acceptance implied |
| R-28-03h1 | Explicit nullable aggregate class state and typed Absent/Undefined/Present fields, preserving native merge/Pure/lifecycle semantics | ✅ done: [PR71](https://github.com/lmrrcc/jx/pull/71), merged `30742a6`; integrated 63 core/10 React/54 compiler/15 Maven/10 LSP tests and full 959/217 across 147 cases pass; 62/6328 pairs unchanged; both scoped nullable mutants killed after baseline in `e296d4a`; local gate 15/15 in 414 s and both Verify checks pass on `d735157` after one documented CI host-bind failure/retry. Manual descriptors only; see [contract](evidence/class-nullable-state.md). |
| R-28-03h2 | Sparse `.jx` class authoring, nullable initial props, deprecated/UNSAFE lifecycles, class defaultProps and remaining general authoring limits | 🟡 partial: immutable native defaults and direct authoring are implemented in 03h3 below; other options remain open. See ADR 0006 inventory; React 19 removed legacy context APIs are not implementation targets; rejecting a supported option is not an accepted parity reduction |
| R-28-03h2a | Six native deprecated/UNSAFE lifecycle callbacks and typed pending-context descriptor policies | ✅ bounded runtime slice accepted in [PR85](https://github.com/lmrrcc/jx/pull/85), merged `51c0acb`; all 20 local gate steps pass in 425 s and both Verify checks pass on `d1899eb`. Integrated 210 JVM, 47 runtime and full 1001 pass/ 223 exclusions/153 cases; 62/6328 pairs unchanged. Nullable checkpoint/defaults composition retained. Two runtime mutants were killed historically on cc929bb, not rerun here; authoring and broader hot ownership remain separate. See [contract](evidence/class-legacy-lifecycles.md). |
| R-28-03h2b | `.jx` declaration and typed next-context overload support for all six legacy lifecycle methods | ✅ bounded authoring slice accepted in [PR86](https://github.com/lmrrcc/jx/pull/86), merged `50388f5`; all 20 local gate steps pass in 512 s and both Verify checks pass on `0beb087`. Integrated 213 JVM, 47 runtime and full 1009 passes/ 223 exclusions/154 cases; prior rows and 62/6328 pairs unchanged. One typed-context compiler mutant killed in the earlier a225add campaign after a passing JX four-mode baseline. Native IDE and remaining class options stay separate; [contract](evidence/class-legacy-lifecycles.md#direct-jx-authoring--r-28-03h2b) |
| R-28-03h3 | Schema-owned raw class input, native defaultProps, correct clone undefined timing and source-authored default metadata | ✅ done within this slice: [PR72](https://github.com/lmrrcc/jx/pull/72), merged `1717215`; gate 15/15 in 332 s and both Verify checks on `8372309`; 66 core/10 React/59 compiler/15 Maven/10 LSP and full 975/217 across 149 cases pass. Three scoped mutants killed after baseline in historical `e296d4a`; 17 capability files and three native regions preserved. Immutable defaults only; checkpoint adapters follow in journal publication. See [contract](evidence/class-default-props.md). |
| R-28-03h4 | Explicit nullable and Presence state declarations in direct normal/Pure .jx classes | ✅ bounded authoring slice accepted in [PR87](https://github.com/lmrrcc/jx/pull/87), merged `4e41b15`; local gate 20/20 in 551s and both Verify checks pass on `5b7714c`. Integrated 218 JVM, 47 runtime and full 1017/223/155; prior rows and 62/6328 pairs unchanged. Historical compiler mutant retains its a225add scope; normal explicit codecs remain admitted and Pure checkpoints remain rejected. Native IDE and broader class preservation stay separate; [contract](evidence/class-sparse-authoring.md) |
| R-28-04 | Committed class checkpoints, concurrent/discard behavior, option matrix and mutation qualification | 🟡 partial; optional advanced extension scheduled after ST/HR by the 26 November user clarification. The conservative opt-in foundation remains; hidden/SCU-false/incoming-owner behavior is still required to complete this extension, but is not a functional starter/fast-refresh prerequisite |
| R-28-04a | Typed bounded commit journal, actual owner lifetime, visible callback restoration and explicit rejection of unproved captures | ✅ done within the conservative slice: [PR74](https://github.com/lmrrcc/jx/pull/74), merged `ae8cdca`; 180 JVM checks, 39 runtime Chrome checks, full 975/217 across 149 cases and four real hot workflow checks pass. Gate 15/15 in 406 s and both Verify checks pass on `4c02583`. Three earlier direct journal mutants plus one separate nullable-reset mutant were killed on their recorded sources. Complete R-28-04 remains partial; [evidence](evidence/class-checkpoint-journal.md). |
| R-28-04b | Complete class commit correlation and restoration for hidden Activity, SCU-false props/state, discarded work, delayed/missing owners, Pure and remaining options | 🟡 partial, optional extension after ST/HR: bounded connected-owner and explicit nullable/sparse codec slices below; hidden own updates, Pure, candidate preflight and complete incoming/discarded ownership remain required for this extension; no private Fiber, forced renders, duplicate state owner or stale-state success |
| R-28-04b1 | Correlate a connected owner's exact committed props-only SCU-false attempt, preserving unrelated discarded candidates | ✅ done within this bounded scope: PR74 merged `ae8cdca` after the gate and both Verify checks. Original RED 1 failed/2 passed becomes 3/3; integrated 39 runtime checks retain peer/DOM, native defaults/ref copies and unrelated discarded candidates. The unmatched-candidate-clearing mutant was killed in its earlier direct campaign. Hidden own updates and complete incoming/discarded ownership remain open; [evidence](evidence/class-skipped-checkpoint.md). |
| R-28-04b2 | Explicit typed checkpoint codecs preserve nullable aggregate and sparse field presence across independent TeaVM generations | ✅ done within explicit-codec scope: PR74 merged `ae8cdca`, gate 15/15 and both Verify checks on `4c02583`. Null/empty/Absent/Undefined/PresentNull/value, skipped callbacks/derivation and decoder recovery pass with fresh generation objects. The compiled nullable-reset mutant fails the existing null-vs-constructor assertion; restored source passes. Decoder validation still follows old-root teardown; preflight, Pure and hidden commits remain open; [evidence](evidence/class-checkpoint-presence.md). |
| R-28-04b3 | Validate candidate class checkpoint codecs before disposing the old root | ⬜ planned within the optional class extension after ST/HR: declared typed registry/compiler export, new-generation decode plus exact schema validation before dispose, no candidate main or duplicate rendered tree as validation; prove initializer/DOM isolation and retain old DOM/state when the candidate decoder changes or rejects; b2's post-teardown readiness error and recovery do not satisfy this task |
| R-28-03h5 | Native null/undefined/empty element configuration equivalence through typed class input, distinct from null fields and direct constructors | 🟡 source ee25548 passes eight differential projects (16/16 combined with live defaults) and selected192JVM; actual createElement and ClassProps.empty consumers cover normal/Pure, empty schemas, defaults, constructor/derivation aggregates, nullable fields and retained class state/identity; existing Java contracts unchanged; no feature exclusion or pair credit; see [proof scope](evidence/class-null-config.md) |
| R-28-03h6 | Update class default metadata without changing the native constructor identity | 🟡 source ee25548 passes four focused JVM contracts, selected192JVM and eight differential projects (16/16 with null config); typed setDefaultProps assigns the public native data property before Java metadata; no scheduling, explicit removal and snapshot-copy ownership; four JVM contracts, six normal/Pure consumer variants and a targeted mutant written; qualification and `.jx` field-assignment sugar remain open; see [contract](evidence/class-live-defaults.md) |
| R-28-03h7 | Native byte/short/char fields and their boxed/sparse forms in Java class schemas and `.jx` authoring | 🟡 local qualification on c6648a8: 2 compiler RED then213JVM/TeaVM and8 React/JX mode checks pass; exact native ranges and UTF-16 units, nullable boxed fields, queued updates, Pure bailouts and 28 native-input probes per JX interactive mode; both curated mutants killed after green baseline, restored8modechecks pass; [contract/evidence](evidence/class-small-scalars.md). Full integration, gate/Verify/publication pending; no new pair credit |
| R-28-04b3a | Discover typed class checkpoint declarations and generate the neutral TeaVM entry/registry through Maven | 🟡 local RED/GREEN on12f9671: [authoring proof](evidence/class-checkpoint-authoring.md); ignored field and missing declaration diagnostics reproduced;209JVM/TeaVM and all5actualMaven dev/Chrome workflows pass, class source preserves state and refuses throwing/schema-invalid candidates before startup or disposal, then recovers latest state. Source discovery and explicit extra descriptors only; pure initializer/codec contract retained. Combined conformance/mutations/gate/Verify/publication pending |
| R-28-04b4 | Preserve native Pure shallow comparison and explicit-policy semantics during typed class checkpoint restoration | 🟡 review: [original RED/GREEN and later mutation qualification](evidence/pure-class-checkpoint.md) and [protocol4 integration](evidence/class-checkpoint-hot-integration.md); acedb6d passes208JVM/TeaVM and71runtime, both native policies retain queue/effect/DOM/ref semantics and constructor41/restored5; tokenless external root and hidden/discarded candidates reject; on89e71df126JVM and10focused checks pass before mutation, shared-owner attempt mutant killed, original prepare-path target survived after neutral-view integration; restored10checks pass; combined full/gate/Verify/publication pending, no full R-28-04 or pair credit |
| R-28-04b5 | Establish a safe public commit witness for Activity-hidden class state, including bailouts and discarded work | 🟡 investigation: [native proof](evidence/hidden-class-commit-signals.md), repeated in combined71runtime; outer/inner Profiler can observe speculative99 during a descendant-only commit of2, while hidden SCU=false updates have no own insertion/commit/callback witness; hidden preservation remains unimplemented and conservative rejection stays; no reduced parity scope accepted |
| R-28-04b6 | Preserve distinct fallback component checkpoints and reject functional owners outside an active JX root | 🟡 local RED/GREEN: [ownership evidence](evidence/hot-boundary-ownership.md), b96308d; all3newChrome regressions fail before fix, then126JVM/TeaVM,3focused and75complete runtime checks pass; protocol5 retains exact fallback scope/public context, stable functional instance lifetime, hidden external-owner refusal and duplicate-path validation; local/portal independent-generation restoration and DOM/input identity verified; actual Maven drift rerun, mutants, combined full/gate/Verify/publication pending; no hidden preservation or frameless exported-hook claim |
| R-28-04b7 | Reject incomplete checkpoints while caller-owned exported components have unqualified lifetimes, including their own hooks and null returns | 🟡 local RED/GREEN on1557a30: [export evidence](evidence/hot-export-ownership.md);2capture defects reproduced,5export/3boundary and81complete runtime checks pass;126JVM/TeaVM,201JVM private tools install and actual Maven6-to-5/missing-attestation2/2 pass;2scoped mutants killed,0survived,0unusable between unchanged/restored5case passes. Commit-owned bounded native registrations persist while hidden and end on true unmount; no fake path or transferred opaque state. Exported hook preservation remains open; combined gate/Verify/publication pending |
| R-28-04b8 | Validate all functional frames and stores before changing pending checkpoint state or readiness | 🟡 local RED/GREEN on0df8059: [validation evidence](evidence/hot-checkpoint-validation.md);23 invalid payload probes originally accepted/partially applied now reject atomically, old DOM survives and valid independent-generation restore succeeds;126JVM/TeaVM and82complete runtime checks pass. Version1 valid snapshots remain compatible; application codec semantics and full gate/Verify/publication remain separate |

R-28-03a publication evidence: [PR #53](https://github.com/lmrrcc/jx/pull/53)
merged after its 15-step local gate passed in 308 seconds and both
[push Verify](https://github.com/lmrrcc/jx/actions/runs/45598507275) and
[PR Verify](https://github.com/lmrrcc/jx/actions/runs/45598573765) passed on
`30a8911`. These checks qualify the context slice, not the remaining class options.

Class hot replacement explicitly resets state in the first slice. Preservation
requires a commit observer that covers skipped renders; `componentDidUpdate`
alone is insufficient. Legacy lifecycle/default-prop/null-state behavior and
generic schemas remain open until implemented or explicitly reviewed for R-31.

The feature ledger marks both native class APIs `supported` with those explicit
limits; this describes callable runtime support, not completion of all R-28
options. `equivalent` described the previous error-boundary-only Java route and
would be misleading for the new actual React class bridge. Activating the
previously deferred PureComponent row increases the active universe from 104 to
105 features, or 5,460 candidate pairs. The two new executed witnesses prove
PureComponent with keys and instance refs; 54 pairs now have complete local
evidence after integration with the server/resource witnesses. All three runtime
class mutants were killed after the unmutated baseline passed. Repeat in isolation:
`java tools/MutateBench.java --only class-pure-renders,class-snapshot-lost,class-ref-detach-lost`.

### R-27 implementation slices

The slices were first split on 24 November under working rule 5. The later
[approved interaction plan](approved-interaction-plan.md) freezes **113 features
and 6,328 pairs**, with a target of **at least 6,202 qualified pairs**. Checkpoints
at 1,582, 3,164 and 4,746 do not replace that final target. Every open pair needs an
individual observable contract or a verifiable non-applicability reason; an absent
or defective capability remains implementation work. Non-applicable pairs stay in
the denominator and earn no credit. If they make 98% impossible, qualify all
applicable pairs and report the actual shortfall. The five deferred features have
a separate eventual 575-pair matrix. Alias rows retain distinct feature IDs.

A pair earns evidence only through a named, executed assertion of an interaction
on both React and JX. Co-occurrence in a fixture or feature table earns no credit.
Static HTML equality does not establish an interactive lifecycle assertion.
Unproved pairs remain uncovered; later features belong in an additional matrix.
No broad area-level exclusion or reduction to feature families closes this task.

| Task | Deliverable | Status |
| --- | --- | --- |
| R-27-01 | Pair register and gate; real keyed/memo/context and Activity/store lifecycle scenarios; explicit assertion evidence and scoped mutation checks | ✅ merged PR #38: 19 pair witnesses, 731 bench passes, both scoped mutants killed and green Verify; no additional human qualification claimed |
| R-27-02 | Extend identity, refs, composition, DOM and event interactions from the remaining pair inventory; delivery slices below | 🟡 partial: R-27-02a, R-27-02b and R-27-02c merged; remaining pair inventory stays open |
| R-27-02a | Children mapping and flattening preserve keyed identity; explicit fragments stay opaque; single-child validation matches React | ✅ merged PR #39 at 413558b: 755 full bench and 12 runtime checks; six new pairs; three scoped mutants killed; green Verify |
| R-27-02b | Keyed callback refs and imperative handles: replacement, fresh props, cleanup, Strict Mode and layout ordering | ✅ merged PR #40 at 15c0c6e: 771 full bench passes; seven new pairs in two scenarios; scoped mutant killed; green Verify |
| R-27-02c | Initially closed portal: context, capture/bubble, propagation, payloads and focus after hydration | ✅ merged PR #41 at a0f5460: 779 full bench and 8 focused checks; six new pairs; scoped mutant killed; green Verify |
| R-27-02d | Portal Suspense with urgent hide/reveal, retained state/input/ref/layout and interactive pending transitions | 🟡 local qualification on538a2bc:213JVM plusTeaVM32.373s;8focused projects11.7s and full1097checks223mode exclusions165cases5.3m pass with77/6328 witnesses on this combined stack. Six new named pairs, all previous result rows unchanged; [evidence](evidence/portal-suspense-transitions.md). No production change or new mutation claim; selected integration, gate and Verify pending |
| R-27-03 | Extend async, form action, optimistic, transition and external-store interactions, including controlled failure/recovery; delivery slices below | ✅ delivery slices merged: Promise prerequisite and 03a–03c; remaining pair coverage stays in R-27-05 |
| R-27-03-PROMISE | Prerequisite: isolate Promise observer delivery so a throwing observer cannot leave React's native thenable pending | ✅ merged PR #42 at f2b64cb: red/green JVM and Chrome evidence; nine Promise tests, 36 runtime-package JVM tests and 13 runtime Chrome checks; local gate and Verify passed |
| R-27-03a | Combined form actions with submission state, reset and controlled failure/recovery | ✅ merged PR #43 at 1ba8c1d: 787 full bench and 8 focused checks; four new pairs; scoped mutant killed; local gate and Verify passed |
| R-27-03b | Optimistic state over immutable external snapshots: remote rebase, rejected-request rollback and retry without duplicate commits | ✅ merged PR #44 at 3e24edb: 795 full bench and 8 focused checks; three new pairs; explicit close during both awaits releases requests and subscriptions; scoped mutant killed; local gate and Verify passed |
| R-27-03c | Transition interactions with independent updates and controlled asynchronous completion | ✅ merged PR #45 at 812a27a: 803 full bench and 8 focused checks; three new pairs; completed-result owner race and unmount isolation proved; scoped mutant killed after baseline passed; local gate and Verify passed |
| R-27-04 | Extend SSR, hydration, streaming and resource interactions with mode-specific assertions | ✅ merged PR #47 at 7759933: 809 full bench checks, four new pairs, real early Writable bytes and retained hydration nodes; fatal-shell readiness regression corrected; three scoped mutants killed after baseline passed; local gate and both Verify checks passed |
| R-27-05 | Add deferred-feature interactions after R-28–R-30; review every remaining pair's applicability and close coverage gaps | 🟡 partial: native class/context/Activity witness slice 05a is qualified locally; all other pair gaps remain open |
| R-27-05a | Native normal/Pure classes with Context, Activity, class refs and Strict Mode | 🟡 local assertion slice8375ce3: 8focused projects pass19s; complete1089checks/223mode exclusions/164cases pass4.3m with71/6328 witnesses on this combined stack, including7new named pairs on both sides in client/hydrate/lazy; static HTML adds no pair credit; [evidence](evidence/class-context-interactions.md). Publication-chain integration, gate and Verify pending |
| R-27-06 | Controlled reducer forms and keyed ownership: submit snapshots, Context validation, memo/effect identity, refs, IDs, layout and reset semantics | ✅ merged PR #101 at 266b0bd after the full 26-step gate and both Verify runs passed. 31 new pairs; 1,169 checks / 223 mode exclusions / 174 cases. Three scoped mutants killed; 114/6,328 total. [Evidence](evidence/reducer-interactions.md) |
| R-27-07 | External store and effect-event ownership; Context transitions; deferred search, Suspense, stale completion and error recovery | ✅ merged PR102 as dd7e31f: 43 new pairs; complete matrix 1,185 passes / 223 mode exclusions / 176 cases, all previous rows unchanged. Three scoped mutants killed after a passing baseline; 157/6,328 total, preserved by PR103's complete gate. [Evidence](evidence/store-concurrent-interactions.md) |
| R-27-INFRA | Frozen inventory, mandatory assertion evidence, provenance-checked shards and shared Verify definition | ✅ merged PR103 as 1d997c6 after 41 local gate steps and both Verify runs; zero additional pair claims, 157/6,328 preserved; explicit 98% gate correctly rejects the incomplete campaign |
| R-27-08 | Repeated custom-hook call slots, queued state/reducer snapshots, Context/store transfer and committed effect ownership | ✅ merged PR104 as bce7b0b after all 41 local steps and both Verify runs. 36 new pairs; 1,193 passes / 223 exclusions / 177 cases, all earlier outcomes unchanged; 193/6,328 total. Two scoped mutants killed with passing baseline and restoration. [Evidence](evidence/composed-hook-interactions.md) |
| R-27-CENSUS | Individual applicability, observable contracts, counterexamples and required modes for every frozen pair | ✅ merged PR105 as 373ac7d after all 41 local steps and both Verify workflows. All 6,328 pairs assessed: 5,526 applicable and 802 individually excluded; zero unassessed. Every relationship across all 113 frozen features is reviewed. Existing 193 witnesses preserved, zero new pair credit. [Assessment record](evidence/interaction-applicability-census.md) |
| R-27-09 | Insertion-owned CSS, commit phase ordering, retained callbacks and independent keyed custom-hook lifetimes | ✅ merged PR106 as 9de3d48 after all 41 local steps and both Verify workflows. 29 new pairs, 222/6,328 total; 1,201 passes / 223 exclusions / 178 cases, all earlier outcomes unchanged. Three scoped mutants detected with passing complete baseline/restoration. [Evidence](evidence/insertion-ownership-interactions.md) |
| R-27-10 | Actual native DevTools labels for committed custom-hook state, Context, stores, effects and geometry | ✅ merged with R-27-11 in PR107 at 512b59fd after all 41 local steps and both CI workflows. Twelve new pairs and a reproduced/corrected native stack-depth defect; 16 focused outcomes and three scoped mutants pass with complete JX baseline/restoration. [Evidence](evidence/hook-inspection-interactions.md) |
| R-27-11 | Async render snapshots, current functional updates, reverse completion, rejection/recovery and disposable consumers | ✅ merged PR107 at 512b59fd after all 41 local steps and both CI workflows. Twelve new pairs, 246/6,328 total; 1,217 passes / 223 exclusions / 180 cases, all previous outcomes unchanged. Eight focused outcomes and four assertion-detected mutants pass with complete JX baseline/restoration. [Evidence](evidence/async-snapshot-interactions.md) |
| R-27-12 | Transition-owned selected scenes, urgent state and store edits, Context, committed diagnostics, effects, CSS and DOM policies | ✅ merged PR108 at bede6881 after all 41 local steps and both CI workflows. Fifteen new pairs, 261/6,328 total; 1,225 passes / 223 exclusions / 181 cases, all previous outcomes unchanged. Six compiled mutants are assertion-detected with complete baseline/restoration. [Evidence](evidence/transition-hook-interactions.md) |
| R-27-13 | Deferred hook snapshots, current urgent inputs, committed preview callbacks, diagnostics, notifications, CSS and DOM staleness | ✅ merged PR109 at ec7ff0fb after all 41 local steps and both CI workflows. Ten new pairs, 271/6,328 total; 1,233 passes / 223 exclusions / 182 cases, all earlier outcomes unchanged. Six compiled mutations are meaningfully detected with full baseline/restoration. [Evidence](evidence/deferred-hook-interactions.md) |
| R-27-14 | Captured action submissions, ordered prior results, current urgent drafts, Context/store snapshots, committed observers, diagnostics, styles and returned validation | ✅ merged PR110 at c4d3e771 after all 41 local steps and both CI workflows. Eighteen new pairs, 289/6,328 total; 1,241 passes / 223 exclusions / 183 cases, all previous outcomes unchanged. Sixteen focused outcomes and eight compiled mutations pass with full baseline/restoration. [Evidence](evidence/action-hook-interactions.md) |
| R-27-15 | Current optimistic authority, pure rebasing, distinct command captures, reverse confirmation, handled rollback, committed observers, CSS and scoped recovery | ✅ merged PR111 at 20efa755 after all 41 local steps and both CI workflows. Seventeen new pairs, 306/6,328 total; 1,249 passes / 223 exclusions / 184 cases, all previous outcomes unchanged. Sixteen focused outcomes and eight meaningful compiled mutations pass with full baseline/restoration. [Evidence](evidence/optimistic-hook-interactions.md) |
| R-27-16 | Initially suspended hook resources, selected provider/reducer snapshots, retained callbacks and diagnostics, urgent input, authored hide/reveal styles and scoped recovery | ✅ merged PR112 at 28a6c4d1 after both CI workflows. Fifteen new pairs, 321/6,328 total; 1,257 passes / 223 exclusions / 185 cases, all previous outcomes unchanged. Sixteen initial and eight refined focused outcomes pass; nine final compiled mutants are assertion-detected with full baseline/restoration. Initial rejected candidates receive no credit. [Evidence](evidence/suspense-hook-interactions.md) |
| R-27-17 | Selected immutable resource replies through composed hooks, cached commands, observers, CSS, diagnostics and scoped rejection, plus conditional Context reads with explicit null, distinct descriptors and fixed later hook slots | 🟡 nineteen new pairs, 340/6,328 total; 1,273 passes / 223 exclusions / 187 cases, all previous outcomes unchanged. All 24 focused outcomes pass; twelve compiled mutants are assertion-detected with full baseline/restoration. Exact-commit delivery gates remain required. [Evidence](evidence/use-resource-interactions.md) |

R-27-FUNCTIONAL-HOOKS, 26 November 2026: 🟡 source `8d98bcc` is qualified in the
focused and complete comparisons on main `99bb84c`. Four named pairs combine callback identity
with memo/context/effect behavior and reducer updates with memoized derived
values. The native reference passes first; 190 JVM tests, TeaVM and eight focused
Chrome projects pass. An existing reference-lazy page closed before its case
loaded during the first full run; that run is not accepted. Both cases pass an
unchanged 16-project recheck; the unchanged full rerun then passes 1,025 checks
with 223 exclusions across 156 cases in 4.1 minutes. Exactly one case and four
pair rows are added, with all earlier results unchanged: this stack records
66/6,328 witnessed pairs. Selected-main integration, gate and Verify remain pending.
See [the exact assertions and qualification](evidence/functional-hook-interactions.md).

R-27-FUNCTIONAL-HOOKS, 26 November 2026: 🟡 source `8d98bcc` is qualified in the
focused and complete comparisons on main `99bb84c`. Four named pairs combine callback identity
with memo/context/effect behavior and reducer updates with memoized derived
values. The native reference passes first; 190 JVM tests, TeaVM and eight focused
Chrome projects pass. An existing reference-lazy page closed before its case
loaded during the first full run; that run is not accepted. Both cases pass an
unchanged 16-project recheck; the unchanged full rerun then passes 1,025 checks
with 223 exclusions across 156 cases in 4.1 minutes. Exactly one case and four
pair rows are added, with all earlier results unchanged: this stack records
66/6,328 witnessed pairs. Selected-main integration, gate and Verify remain pending.
See [the exact assertions and qualification](evidence/functional-hook-interactions.md).

These are delivery slices, not a disjoint assignment of every pair. Each follow-up
must select explicit remaining pair IDs and remain in progress while its inventory
is open. The approved plan requires a complete applicability census and at least
6,202 qualified baseline pairs. If individually justified non-applicability makes
that target impossible, every applicable pair must be qualified and the 98%
shortfall reported. This initial split grants no exclusions.

R-27-02 was split before implementation on 24 November. R-27-02a selects
`react:Children` with `jsx:key`, `react:useState`, `jsx:list-rendering`,
`jsx:children`, `react:Fragment` and `jsx:child-values`. Its reference scenarios
must demonstrate key preservation through wrappers and nested collections,
opaque explicit fragments, and rejection of invalid `Children.only` inputs.
All three differential reference cases passed while JX failed before the fixes.
The compiler now preserves implicit children shapes with `childrenValue`; mapped
keys use `View.Keyed` without an extra React boundary; fixed authored siblings
retain validation metadata while dynamic list checks remain enabled. Native
elements and portal nodes have distinct element-validity contracts, with numeric
key vectors exercised on both JVM and TeaVM.

R-27-02a evidence: 28 core, 41 compiler and 15 Maven-plugin tests passed; four
focused cases passed in all eight projects (32 passes). A separate native-wrapper
hot-reload test reproduced checkpoint paths following positions instead of
composed keys; after repair, all 12 runtime checks pass. The full bench reports
755 passed, 133 skipped across 111 case IDs: client 109 reference / 108 JX,
hydrate 84 per side, static 90 per side and lazy 95 per side. The six new pairs
have complete declared-mode evidence, giving 25 / 5,356 and 5,331 remaining.
The three scoped curated mutants were killed. [PR #39](https://github.com/lmrrcc/jx/pull/39)
merged as `413558b636679dd5926f4d7bf1c987ea707ed95c`, with
[green CI](https://github.com/lmrrcc/jx/actions/runs/45443187836) and
[green CI](https://github.com/lmrrcc/jx/actions/runs/45442627237).
Its 105-entry catalog was not a full-run result; the historical full campaign still covers 100.
Details and compiling
consumers are in the [R-27-02a evidence record](ga-react-interactions.md#r-27-02a-children-contracts).

R-27-02b local evidence: 771 passed, 133 skipped across 113 case IDs. Client passes
111 reference / 110 JX, hydration 86 per side, static HTML 92 per side and lazy
97 per side. The seven ref pairs have complete client/hydrate/lazy witnesses,
raising evidence to 32 / 5,356, with 5,324 active pairs open. The unmutated scratch
baseline passed; `imperative-stale-props` was killed by `combined-imperative-handles`
(1 killed, 0 survived, 0 unusable). That slice's catalog had 106 entries, not a fresh
full 106-mutant campaign. [PR #40](https://github.com/lmrrcc/jx/pull/40) merged as
`15c0c6eee36f506910e854c568547ebc6d3758ea`, with
[green CI](https://github.com/lmrrcc/jx/actions/runs/45452120669) and
[green CI](https://github.com/lmrrcc/jx/actions/runs/45452801956). These Chrome automated checks do
not establish additional human or cross-browser qualification.

R-27-02c local evidence: 779 passed, 133 skipped across 114 case IDs; client 112
reference / 111 JX, hydration 87 per side, static HTML 93 per side and lazy 98 per
side. All eight focused checks pass. Six new portal pairs raise complete evidence
to 38 / 5,356, with 5,318 active pairs open. Real ElementHandles, focus, ref cleanup
and ordered event payloads establish behavior across the logical React ancestry.
The portal begins closed for SSR; it opens only in the browser after hydration,
so this is not qualification of server-rendered portals. The unmutated scratch
baseline passed, then `combined-portal-lifecycle` killed `portal-context-stale`
(1 killed, 0 survived, 0 unusable). This slice brought the catalog to 107 entries.
[PR #41](https://github.com/lmrrcc/jx/pull/41) merged as `a0f5460980c6b288f3ac2fa2c4c73c0b774f0563`,
with [green CI](https://github.com/lmrrcc/jx/actions/runs/45461059543) and
[green CI](https://github.com/lmrrcc/jx/actions/runs/45460586560). No fresh full mutation
campaign, human qualification or cross-browser qualification is implied. Details
are in the [portal evidence record](ga-react-interactions.md#r-27-02c-portal-lifecycle-context-and-events).

R-27-03 is split into 03a actions, 03b optimistic/store behavior and 03c transition
interactions before implementation. Each slice must select explicit remaining
pair IDs and demonstrate them on both implementations; staged fixture preparation
does not close a task or earn interaction credit.

R-27-03a local evidence: 787 passed, 133 skipped across 115 case IDs; client 113
reference / 112 JX, hydration 88, static HTML 94 and lazy 99 per side. All eight
focused checks pass. Four action-state pairs cover form actions, descendant form
status, Java async functions and the existing error-boundary equivalent. Queue
rejection cancels successors; retry after rejection, retry while pending and
unmount/remount preserve independent owners. Cancellation is fixture-local and
does not complete the G0 request-ownership API or R-28 class components.
Local evidence reaches 42 / 5,356, with 5,314 active pairs open, including the
38-pair portal baseline merged in PR #41. The unmutated scratch baseline passed,
then `combined-action-queue` killed `action-queue-previous-lost` (1 killed,
0 survived, 0 unusable). [PR #43](https://github.com/lmrrcc/jx/pull/43) merged as
`1ba8c1daab8f5587b37f9cf9dd2fc7e369205aaa`, with
[green CI](https://github.com/lmrrcc/jx/actions/runs/45480919951) and
[green CI](https://github.com/lmrrcc/jx/actions/runs/45480798051). Its catalog size was 108;
the historical full mutation campaign remains 100. Details and the scoped command
are in the [action evidence record](ga-react-interactions.md#r-27-03a-queued-form-actions-and-recovery).

R-27-03b local evidence: 795 passed, 133 skipped across 116 case IDs; client 114
reference / 113 JX, hydration 89, static HTML 95 and lazy 100 per side. All eight
focused checks pass. Three witnesses combine optimistic state with external
snapshots, transitions and Java async functions. Remote updates rebase the
pending view; rejection rolls back only the local addition; retry commits once
while a second await keeps the transition pending. Closing during either await
settles both fixture-owned gates and releases actual requests and subscriptions.
This explicit fixture disposal does not deliver the G0 cancellation API.
Local evidence reaches 45 / 5,356, with 5,311 active pairs open. The unmutated
scratch baseline passed, then `combined-optimistic-store` killed
`optimistic-duplicate-overlay` (1 killed, 0 survived, 0 unusable).
[PR #44](https://github.com/lmrrcc/jx/pull/44) merged as
`3e24edb1b9ce74575b4ab4bb5ac873147d8b773b`, with
[green CI](https://github.com/lmrrcc/jx/actions/runs/45548420721) and
[green CI](https://github.com/lmrrcc/jx/actions/runs/45548370606).
That slice's catalog has 109 entries; the historical full campaign remains 100.
Details and the scoped command are in the
[optimistic/store evidence record](ga-react-interactions.md#r-27-03b-optimistic-snapshots-rollback-and-request-disposal).

R-27-03c local evidence: 803 passed, 133 skipped across 117 case IDs; client 115
reference / 114 JX, hydration 90, static HTML 96 and lazy 101 per side. All eight
focused checks pass. Three new witnesses cover urgent controlled input during a
transition, ref-owned replacement/cancellation and async effect disposal.
An explicitly ordered race settles the old consumer successfully, changes its
owner before its awaiting continuation resumes, and observes the unchanged UI
after the old transition ends. Only then does a separate transition await the
replacement, avoiding entanglement that could conceal stale publication.
Unmount/remount isolates old work from a fresh instance. Ownership and consumer
cancellation are fixture-local; transport may finish later and G0 remains open.
Evidence reaches 48 / 5,356, with 5,308 active pairs open. The existing
async/transition witness earns no duplicate credit. After the shared scratch
baseline passed, `combined-transition-cancel` killed `transition-owner-guard-lost`
(1 killed, 0 survived, 0 unusable). The exclusive run used `abfb24a`, with identical
transition source and spec to rebased `d89e23f`, in scratch
`jx-mutation-1181316345297598843`. The full local gate and both Verify checks
passed before PR #45 merged as `812a27a`. This slice's catalog has
110 entries; the shared run's 112 includes later SSR cases. Both remain separate
from the historical 100-mutant full campaign. See the
[transition evidence record](ga-react-interactions.md#r-27-03c-urgent-updates-operation-ownership-and-completion-races).

R-27-03-PROMISE repairs a defect found while preparing those scenarios. Previously,
all waiting observers ran inside one microtask; an earlier observer throwing
prevented delivery to the native thenable used by React. The JVM regression failed
on the still-pending bridge observer, and the Chrome regression stayed on the
Suspense fallback after resolving the Java promise. Separate observer microtasks
preserve registration order and visible error reporting while allowing subsequent
observers to run. The browser now resumes without an unrelated parent update.

Local checks on 24 November: `PromiseTest` passes nine tests; the runtime package
with tests enabled passes 36 JVM tests (29 core, including those nine, and seven
Elm); the focused Chrome regression passes, and `npm run test:runtime` passes all
13 checks. See the [runtime contract and commands](runtime.md#promise-observer-isolation).
The full local push gate and CI Verify passed. [PR #42](https://github.com/lmrrcc/jx/pull/42)
merged as `f2b64cbb92d2c77476840c77958a0eefdc87af8a`, with
[green CI](https://github.com/lmrrcc/jx/actions/runs/45467245368) and
[green CI](https://github.com/lmrrcc/jx/actions/runs/45466911060).
It adds no feature-pair witness; R-27-03a, 03b and 03c are merged.

R-27-01 local evidence, 24 November 2026: the complete bench reports 731 passed and
133 skipped cells: client 106 reference / 105 JX, hydrate 81 per side, static 87 per
side and lazy 92 per side. Nineteen pairs have an executed assertion witness in
every declared mode on both implementations; 5,337 active pairs remain uncovered.
Static HTML checks do not credit interactive witnesses. The
[interaction evidence record](ga-react-interactions.md) documents the marker
contract, exact scenarios, mode limits and commands. R-27-01's tested head
`56e247d` merged as `f6018a4` in [PR #38](https://github.com/lmrrcc/jx/pull/38), with
[green CI](https://github.com/lmrrcc/jx/actions/runs/45435501261) and
[green CI](https://github.com/lmrrcc/jx/actions/runs/45435438849). This does not
claim additional human or cross-browser qualification. Its 104-entry curated
mutant catalog is not a fresh full-run result; R-27-01's two
new mutants were killed in a scoped run after its unmutated baseline passed.
There were no survivors or unusable mutants.

Expected count of `unsupported` rows after each milestone: M1 48, M2 32, M3 11,
M6 0. These are planning figures. R-30 is the largest single item and the one most
likely to move: it needs a server protocol that the current architecture does not
have, and the earlier roadmap kept it outside 1.0.

Platform work (contracts, Spring, editors, packaging) continues in the milestone
tables below. Within a milestone, R tasks and M tasks are done one at a time in the
order Luca picks at each review; the default is R tasks first.

## M1 — G0: feasibility and measured baseline (19 Nov–18 Dec 2026)

Exit gate: the five proofs (component JAR, exact shared contract, authenticated
packaged Spring prototype, lazy-runtime boundary, React SSR to hydration) each run
as a test, with a recorded decision.

| Task | GA | Change | Try it | Status |
| --- | --- | --- | --- | --- |
| M1-01 | 01 | Green baseline, version manifest, capability ledger, `CheckBaseline` | `java tools/CheckBaseline.java` | ✅ done |
| M1-02 | 02 | Portfolio and journey registers, old-UI baseline, pilot decisions | `java tools/CheckBaseline.java` | ✅ done |
| M1-03 | 18 | Test bench skeleton: a reference React app and a JX app that mount one case per page load, one shared Chrome spec run against both; first cases: state, effect cleanup, keyed list | `npm run test:bench` | ✅ done |
| M1-04 | 18 | React API inventory generated from the pinned `react` and `react-dom` packages; `conformance.tsv` maps every export to a case or a reasoned exclusion; `CheckBaseline` fails on an unmapped export | `java tools/CheckBaseline.java` | ✅ done |
| M1-05 | 18 | Bench cases for everything JX implements today: all current hooks, context, refs, error boundaries, events, controlled inputs, Strict Mode, attributes, text and child values. 32 cases; fixed a key warning for context providers with several children | `npm run test:bench` | ✅ done |
| M1-10 | 05 | Compiler writes a versioned component metadata descriptor into each module's output | `./mvnw -pl jx-compiler -am test` | ✅ bounded proof accepted in [PR89](https://github.com/lmrrcc/jx/pull/89) as `248293a`: ABI2 + post-javac `library` goal; complete current ClassSpec/default/Presence metadata; 213 scoped JVM tests pass; gate 21/21 in 493 s and both Verify pass; integrated 231 JVM; [evidence](evidence/component-library-jar.md) |
| M1-11 | 05 | Compiler resolves components from descriptors in classpath JARs, without their sources | `./mvnw -pl jx-compiler -am test` | ✅ bounded proof accepted in PR89: bounded class-file reader, generics/children/class refs/native defaults and additive compile overload; source-less JAR with no application initialization; two class-metadata regressions RED→GREEN; gate 21/21 in 493 s and both Verify pass; integrated 231 JVM |
| M1-12 | 05 | `examples/component-library` (producer JAR) and `examples/library-consumer` (separate app) with a Chrome test | `java tools/VerifyComponentLibrary.java .cache/maven-repository` | ✅ bounded proof accepted in PR89: separate temporary Maven consumer uses installed JAR only; normal package and 2 Chrome journeys pass for state/children/callback/ref/DOM/offline plus omitted native defaults and nullable/sparse state; gate 21/21 in 493 s and both Verify pass; integrated 231 JVM |
| M1-13 | 05 | Incompatible or missing descriptor version fails the build with a diagnostic at the `.jx` usage | `./mvnw -pl jx-maven-plugin -am test` | ✅ bounded proof accepted in PR89: `JX120` at imported tag; ABI1 explicitly rejected, missing/future/stale/duplicate/ownership regressions pass, last good generated output retained; gate 21/21 in 493 s and both Verify pass; integrated 231 JVM |
| M1-14 | 03 | One cancellation type in `jx-core`, used by both `jx-browser` HTTP and `jx-elm` commands | `npm run test:runtime` | ✅ done: [PR73](https://github.com/lmrrcc/jx/pull/73), merged `d9151c0`; shared `jx.Cancellation`, HTTP/Elm signatures and direct TodoGateway consumer. Local gate 15/15 in 313 s and both Verify checks pass on `0bb3f17`; full 975/217 across 149 cases, 16 runtime Chrome checks, both complete examples and hot workflow pass. Pre-GA source/binary migration documented; this does not complete resource ownership or route-loading tasks below. |
| M1-15 | 03 | `useResource` hook: loading, value and error states, abort on unmount or key change, stale replies dropped | `npm run test:runtime` | ✅ done: [PR75](https://github.com/lmrrcc/jx/pull/75), merged `f4b87ba`; local gate 15/15 in 366 s and both Verify checks pass on `74ee92e`. Integrated 187 JVM checks, 45 runtime Chrome checks, full 975/217 across 149 cases and four real hot checks pass. Two scoped lifecycle/key mutants killed after their baseline. Effect-owned reads only; cache, Suspense/server fetching and retries remain outside this task. [ADR 0008](decisions/0008-resource-task-ownership.md). |
| M1-16 | 03 | Router loader built on the same model; ADR 0008 records the async ownership and Suspense decision | `npm run test:runtime` | ✅ done: [PR76](https://github.com/lmrrcc/jx/pull/76), merged `515f2c2`; local gate 15/15 in 339 s and both Verify checks pass on `226f1b4`. Integrated 187 JVM checks, all 47 runtime Chrome checks, full 975/217 across 149 cases and four real hot checks pass. Real history/deep links, decoded parameters/query, stale results, typed failure/not-found and unmount/remount use controlled external tasks. Actual transport abort is M1-15; no cache/actions/SSR claim. [ADR 0008](decisions/0008-resource-task-ownership.md). |
| M1-17 | 04 | `examples/todo-contract`: one Todo value and operation paths compiled into both the Spring API and the browser app | `npm run test:todo` | ✅ done within the shared response/path scope: [PR77](https://github.com/lmrrcc/jx/pull/77), merged `8ea78ba`; local gate 15/15 in 374 s and both Verify checks pass on `0c0784a`. Integrated 195 JVM, 47 runtime, 975 conformance checks/217 mode exclusions, three real Spring Todo scenarios and four hot workflows pass. Requests, validation and authorization remain server-owned; this does not generate arbitrary operation clients. |
| M1-18 | 04 | Exact-value vectors (64-bit ids, decimals, null and missing) run on the JVM and in Chrome against the real Spring endpoint | `npm run test:contract` | ✅ done within the explicit bounded adapter scope: [PR78](https://github.com/lmrrcc/jx/pull/78), merged `07290dd`; gate 15/15 in 385 s and both Verify checks pass on `70a01ee`. Integrated 197 JVM, 47 runtime, 975 conformance checks/217 exclusions, four real Spring Todo scenarios and four hot workflows pass; 12 shared long/BigDecimal/presence vectors preserve canonical string numerics and missing versus null. Richer codec generation and protocol evolution remain open. |
| M1-19 | 04 | Generated browser codec for the one contract value replaces the hand-written one | `npm run test:todo` | ✅ done within required String/bool/int subset: [PR77](https://github.com/lmrrcc/jx/pull/77), merged `8ea78ba`, after gate 15/15 and both Verify checks on `0c0784a`. Source-less JAR and actual generated-code javac, unsupported shapes, owned output cleanup and Todo HTTP/checkpoints pass. Host/dependency auto-start plugin discovery reproduced 2/2 and fixed; 64 compiler checks pass. Richer schema, request/client generation and wire evolution remain open. |
| M1-20 | 13 | The todo API packaged as one executable JAR that serves the built UI; started from an empty directory in a test | `npm run test:packaged` | ✅ bounded root-context CSR proof accepted in [PR80](https://github.com/lmrrcc/jx/pull/80), merged `74eb3d9`; all 16 local gate steps pass in 404 s and both Verify checks pass on `f07bcd4`. Integrated 201 JVM, 47 runtime, 975 conformance checks/217 exclusions, four Todo scenarios, two empty-directory packaged Chrome checks and four hot workflows pass. Resource-only web classifier excludes browser dependencies; authentication, deployment policy and starter remain separate. [Evidence](evidence/packaged-spring-todo.md). |
| M1-21 | 13 | Session login and CSRF on the todo API; development proxy forwards cookies to its one allowed backend | `npm run test:auth` | ✅ bounded native-session proof accepted in [PR81](https://github.com/lmrrcc/jx/pull/81), merged `8795b35`; 17 local gate steps pass in 451 s and both Verify checks pass on `cb279b0`. Integrated 204 JVM, 47 runtime, 975 conformance checks/217 exclusions, four Todo, two packaged, two auth and four hot scenarios pass. Real form login, session rotation, CSRF/logout denial and principal-owned workspaces in JAR/Maven-dev; opt-in one-cookie proxy. OIDC, timed-expiry/cross-tab and general identity-generation lifecycle remain open. [Evidence](evidence/session-csrf-todo.md). |
| M1-22 | 06 | Fixture with a second TeaVM module loaded on demand; test records what crosses: record, context, callback | `npm run test:lazy` | ✅ done |
| M1-23 | 06 | Chosen boundary (shared runtime or serialized ABI) with chunk-failure and retry tests; ADR 0005 | `npm run test:lazy` | ✅ done |
| M1-24 | 07 | Node host renders a JX component to HTML with React's server renderer | `npm run test:ssr` | ✅ done |
| M1-25 | 07 | Browser hydrates that HTML without replacing the tree | `npm run test:ssr` | ✅ done |
| M1-26 | 07 | Protected data route: two simultaneous identities, immutable snapshot, abort, no second fetch | `npm run test:ssr-protected` | ✅ bounded protected-route proof accepted in [PR82](https://github.com/lmrrcc/jx/pull/82), merged `968ccf3`; all 18 local gate steps pass in 495 s and both Verify checks pass on `20e0eaa`. Integrated 206 JVM, 47 runtime, 975 conformance checks/217 exclusions, three protected SSR Chrome scenarios and four real hot workflows pass. Actual Spring principals own independent snapshots; hydration retains DOM without refetch; disconnect cleanup rejects late release. Progressive streaming, abort during backend fetch and production SSR hosting remain open. [Evidence](evidence/protected-ssr.md). |
| M1-27 | 37 | Packaged MV3 extension renders a JX popup under its CSP and calls a WASM function; popup close and reopen | `npm run test:extension` | ✅ bounded MV3/WASM feasibility proof accepted in [PR83](https://github.com/lmrrcc/jx/pull/83), merged `c13bfd8`; all 19 local gate steps pass in 461 s and both Verify checks pass on `c1432dc`. Integrated 206 JVM, 47 runtime, 975 conformance checks/217 exclusions, four real hot workflows and three extension checks pass. ZIP extraction, actual action popup close/reopen, typed Java→Rust Brotli round trip and negative CSP are exercised. No host permissions or remote code; service workers, storage/messages, privileged wallet operations and marketplace release remain separate. [Evidence](evidence/mv3-wasm.md). |
| M1-28 | 08 | 100-component scale fixture and an editor latency benchmark in the IntelliJ tests | `./gradlew test` in `tooling/intellij` | ✅ done within the recorded SDK benchmark scope: [PR79](https://github.com/lmrrcc/jx/pull/79), merged `c533d99`, after gate 15/15 in 368 s and both Verify checks on `c96e945`. Original 96 SDK tests/ZIP/Verifier and 100-component raw timings remain source-specific evidence; integrated gate passes 198 JVM checks. No general typing-latency guarantee, speedup factor or new SDK execution on the publication assembly. [Evidence](evidence/intellij-editor-scale.md). |
| M1-29 | 08 | Source-preserving structural edit proof (component rename across closed files), or the recorded limit | `./gradlew test` in `tooling/intellij` | ✅ bounded proof and limit recorded: [PR79](https://github.com/lmrrcc/jx/pull/79), merged `c533d99`, after gate/Verify. Original SDK run proves exact-source rename across 101 closed files, collision rejection and one-step undo/redo across 25 files. Stock Java control reproduces the SDK undo guard at 101 retained files; installed-IDE undo at that size remains unqualified. [Evidence](evidence/intellij-editor-scale.md). |
| M1-30 | 09 | Artifacts installed to a file repository; an outside consumer builds with only that repository | `npm run test:consumer` | ✅ bounded file-distribution proof accepted in [PR84](https://github.com/lmrrcc/jx/pull/84), merged `20267ab`; all 20 local gate steps pass in 503 s and both Verify checks pass on `1551e80`. Integrated 206 JVM, 47 runtime, 975 conformance checks/217 exclusions and four real hot workflows pass. The independent consumer resolves 429 artifacts from the frozen file repository into an empty Maven cache, rebuilds offline and passes Chrome; missing-plugin and inventory controls reject. Publisher preparation and independent locked npm can use the network; signing, public repositories and component-library ABI remain separate. [Evidence](evidence/artifact-consumer.md). |
| M1-31 | — | G0 review: ledger updated, go/change/stop recorded per proof, M2–M3 re-cut | [review record](g0-review.md) | ✅ done within the five proof boundaries: PR90 merged as `5afbf23`; gate 21/21 in 509 seconds and both Verify checks passed on `3526aa5`. React parity, starter, fast reload and GA remain open. |

## M2 — G1: shared application skeleton (19 Dec–18 Jan)

Exit gate: published-local contract and component modules, generated async client,
Boot JAR serving UI and API, session and CSRF journey in development and production.

| Task | GA | Change | Try it | Status |
| --- | --- | --- | --- | --- |
| M2-01 | 10 | Contract annotations and the intermediate model, with validation errors mapped to source | `./mvnw -pl jx-contract test` | ⬜ planned |
| M2-02 | 10 | Browser codec generator for records, enums, lists, optional and exact numbers | `npm run test:contract` | ⬜ planned |
| M2-03 | 10 | Asynchronous browser client generator with typed errors and cancellation | `npm run test:contract` | ⬜ planned |
| M2-04 | 10 | Spring server boundary from the same contract; conformance test against real HTTP | `./mvnw -pl examples/todo-api test` | ⬜ planned |
| M2-05 | 10 | Wire schema file; an incompatible contract change fails the build | `./mvnw -pl jx-contract test` | ⬜ planned |
| M2-06 | 12 | `jx-spring-boot-starter`: serves packaged assets, SPA fallback that never answers `/api` or missing assets | `./mvnw -pl jx-spring-boot-starter test` | ⬜ planned |
| M2-07 | 12 | Starter backs off to user configuration; BOM module | same | ⬜ planned |
| M2-08 | 12 | Complete generated JX/Spring application; decomposed into ST-01–ST-06 below: welcome example, standalone template, Maven create goal, one-command startup and external consumer | `npm run test:starter` and `npm run test:fresh-starter` | 🟡 public-greeting template and fresh-consumer rehearsal merged in PR98; public distribution and broader platform acceptance remain open |
| M2-09 | 13 | Same-origin development; ST-05 owns frontend/backend lifecycle and uses the shared HR development service | `npm run test:spring-dev`; authenticated profile remains separate | 🟡 one-command public-greeting orchestration merged in PR98; authenticated application-profile qualification remains open |
| M2-10 | 13 | Session expiry, logout and CSRF failure journeys, in development and from the packaged JAR | `npm run test:auth` | 🟡 partial: accepted M1-21 proves logout, stale tokens, invalidated session and CSRF failure in both modes; timed expiry, BFCache/cross-tab recovery and broader identity-generation disposal remain open |
| M2-11 | 11 | Differential harness: the same vectors run on the JVM and in TeaVM | `npm run test:profile` | ⬜ planned |
| M2-12 | 11 | First certified set: `BigDecimal`, `long`, selected `java.time` | `npm run test:profile` | ⬜ planned |
| M2-13 | 11 | Dependency scanner names the first unsupported reachable method and its call path | `./mvnw -pl jx-maven-plugin test` | ⬜ planned |
| M2-15 | — | G1 review | read the review record | ⬜ planned |

## M3 — Alpha 1: language and reusable components (19 Jan–18 Feb)

| Task | GA | Change | Status |
| --- | --- | --- | --- |
| M3-04 | 14 | Markup recovery for incomplete edits; fuzz test | ⬜ planned |
| M3-05 | 15 | HTML and SVG attribute schema; wrong types rejected at source | ⬜ planned |
| M3-06 | 16 | Nested routes and layouts | ⬜ planned |
| M3-07 | 23 | Composed source maps: browser stack traces point to `.jx` | ⬜ planned |
| M3-08 | 09 | Signed test packages through the candidate distribution path | ⬜ planned |
| M3-09 | 29 | Java 21 and Kotlin Gradle Boot service consumes a JX contract and assets | ⬜ planned |

## M4 — Alpha 2: complete application workflow (19 Feb–18 Mar)

| Task | GA | Change | Status |
| --- | --- | --- | --- |
| M4-01 | 16 | Route loaders and actions on the resource cache; invalidation | ⬜ planned |
| M4-02 | 16 | Optimistic update with rollback; stale and out-of-order replies | ⬜ planned |
| M4-03 | 17 | Form model with field arrays, validation and server errors | ⬜ planned |
| M4-04 | 19 | Request headers and binary bodies | ⬜ planned |
| M4-05 | 19 | Upload with progress; download | ⬜ planned |
| M4-06 | 19 | SSE and WebSocket lifecycle with bounds and reconnect | ⬜ planned |
| M4-07 | 21 | Reference product: workspace, roles, list and detail | ⬜ planned |
| M4-08 | 21 | Reference product: two-tenant isolation and session-expiry tests | ⬜ planned |
| M4-09 | 27 | Generated checkpoint codecs for hot updates | ⬜ planned |

## M5 — Alpha 3: React ecosystem and rich input (19 Mar–18 Apr)

| Task | GA | Change | Status |
| --- | --- | --- | --- |
| M5-05 | 15 | Safe rich-content rendering with one CSR and SSR policy | ⬜ planned |
| M5-06 | 20 | Binding SDK and a first headless-control binding | ⬜ planned |
| M5-07 | 20 | Grid or virtualized table binding | ⬜ planned |
| M5-08 | 20 | Chart and Markdown/code bindings | ⬜ planned |
| M5-09 | 17 | Localization, RTL and accessible form primitives | ⬜ planned |

## M6 — G2: website rendering alpha (19 Apr–18 May)

| Task | GA | Change | Status |
| --- | --- | --- | --- |
| M6-01 | 22 | Static generation: HTML and CSS with no client runtime for content pages | ⬜ planned |
| M6-02 | 22 | Opt-in hydration per page; metadata, canonical and sitemap | ⬜ planned |
| M6-03 | 22 | Request-time SSR host with isolation, limits and timeouts | ⬜ planned |
| M6-04 | 22 | Hashed assets, route chunks and cache headers | ⬜ planned |
| M6-05 | 18 | Lazy routes on the M1 boundary | ⬜ planned |
| M6-06 | 30 | Website pilot, first pages: `lmrr.cc` listings in JX beside the existing site | ⬜ planned |
| M6-07 | 28 | Performance budgets evaluated in CI against the portfolio baseline | ⬜ planned |

## M7 — Beta 1: daily developer platform (19 May–18 Jun)

| Task | GA | Change | Status |
| --- | --- | --- | --- |
| M7-01 | 23 | `.jx` breakpoints and stepping in the browser | ⬜ planned |
| M7-02 | 24 | IntelliJ run and debug parity; safe closed-file edits | ⬜ planned |
| M7-03 | 25 | VS Code class and file rename, formatting, closed-file references | 🟡 partial: R-28-02b qualifies same-project class/file and paired-tag rename; ordinary Java targets must be open, cross-project JX edits rejected; formatting and broader closed-file support remain open. [Evidence](evidence/class-native-editors.md). |
| M7-04 | 27 | Broader hot-update qualification; HR-10 establishes the initial 100-update and latency checks earlier in the developer track | ⬜ planned |
| M7-05 | 20 | Media and payment-element bindings | ⬜ planned |
| M7-06 | 30 | Website pilots: Stacktrace and luca4j pages, with rollback | ⬜ planned |
| M7-07 | 31 | Stack Sensei pilot: first read-only route as a separate implementation beside the existing frontend | ⬜ planned |

## M8 — Beta 2: portfolio readiness (19 Jun–18 Jul)

| Task | GA | Change | Status |
| --- | --- | --- | --- |
| M8-01 | 26 | TurboJ native `.jx` integration | ⬜ planned |
| M8-02 | 38 | Browser storage with schema migration and quota recovery | ⬜ planned |
| M8-03 | 38 | Opt-in service-worker profile without unsafe offline replay | ⬜ planned |
| M8-04 | 33 | Extension profile: storage, messaging and worker lifecycle | ⬜ planned |
| M8-05 | 31 | Stack Sensei pilot: authenticated route with one-to-one journey tests | ⬜ planned |
| M8-06 | 32 | Media permission, cleanup and streaming qualification slice | ⬜ planned |

## M9 — Beta 3: extension and migration hardening (19 Jul–18 Aug)

| Task | GA | Change | Status |
| --- | --- | --- | --- |
| M9-01 | 33 | Gandalf read-only popup screen inside the existing package | ⬜ planned |
| M9-02 | 32 | Exact-value and payment-recovery qualification in a provider sandbox | ⬜ planned |
| M9-03 | 34 | Version-skew tests: old tab against new backend | ⬜ planned |
| M9-04 | 34 | Retained-asset rollback rehearsal | ⬜ planned |
| M9-05 | 28 | Firefox and WebKit in CI; Windows build | ⬜ planned |

## M10–M12 — RC entry, stabilization, GA decision (19 Aug–18 Nov 2027)

| Task | GA | Change | Status |
| --- | --- | --- | --- |
| M10-02 | 34 | Public API, wire and metadata compatibility checks enforced in CI | ⬜ planned |
| M10-03 | 28 | Security, performance and accessibility review fixes | ⬜ planned |
| M11-01 | 35 | Clean-machine install and upgrade from published candidates | ⬜ planned |
| M11-02 | 35 | 30-day pilot observation; recovery and version-skew drills | ⬜ planned |
| M12-01 | 36 | GA evidence manifest and go/no-go for application and website profiles | ⬜ planned |
| M12-02 | 39 | Portfolio qualification sign-off for media, finance and extension | ⬜ planned |

## Changes from the register order

- The test bench comes first (M1-03 to M1-05), followed by the React parity
  track. Together they replace the React slices that the register spread over
  GA-14, GA-15, GA-18 and GA-22, and extend them to every React feature.
- GA-05 (component JAR) follows the bench, ahead of GA-03 and GA-04. It depends
  only on the baseline.
- The thin authenticated packaged Spring proof, a G0 requirement, is taken from
  GA-13 into M1 as two tasks; the rest of GA-13 stays in M2.
- Design-only steps (async ownership, lazy boundary) are folded into the tasks that
  implement them.
- The existing products are not the starting point. The pilots Luca chose on
  21 November 2026 stay at M6-06, M7-06, M7-07 and M8-05, after the bench is green
  for the features they need. The Stack Sensei tasks are separate implementations that do not modify the
  existing frontend.

## Starter and fast development

Requested by Luca on 24 November 2026. Technical design and acceptance are in
[the starter and fast development plan](ga-developer-experience.md). These slices
refine existing work packages; they are not additional completions to count on top
of M2-08/M2-09 or GA-27. Keep one PR per slice and split again if a slice cannot be
demonstrated independently. No command or test named as a deliverable exists merely
because it appears here.

### Welcome example and application creation

Implementation checkpoint, 2 December 2026: ST-01–ST-03 and the local ST-04
bootstrap are merged in PR98. The canonical three-module
template, typed HTTP generator, POM-free atomic creation, checked wrappers and
automatic locked npm setup have an [external consumer proof](evidence/generated-starter.md).
The proof uses the installed candidate Maven cache. Platform qualification,
cold distribution and public publication remain open; the rows retain their
broader acceptance scope. ST-05's root-context public-greeting orchestration is
implemented with an optional starter/BOM, independent backend restarts and staged
contract changes. Its [development proof](evidence/spring-development.md) covers
real browser state retention and failure recovery; broader authenticated profiles
and platform qualification remain open.

ST-06 candidate checkpoint, 2 December 2026: the new
[fresh-project rehearsal](evidence/fresh-starter.md) passes outside this checkout
with initially absent Maven/npm caches, strict file-only candidate resolution,
real development/API/edit recovery, an offline Maven rebuild and standalone JAR
execution with only Java on PATH. It verifies 660 resolved artifacts and eight
owned local outputs, and records cold/warm readiness. The accepted 24-step push
gate and Verify include `npm run test:fresh-starter`; the consolidation adds Server
Functions as the 25th check. Public Maven publication and the
supported platform matrix remain open.

| Task | GA / prerequisite | Change and acceptance | Status |
| --- | --- | --- | --- |
| ST-01 | 12; current browser runtime | Small functional React-style welcome screen with readable App.jx, static render/Hooks, counter, props, CSS and edit instructions. Browser test proves offline local hook state and compatible hot update retaining count/focus; compilation errors keep the old app. Canonical template assets must be reused by the generator; this browser example alone is not the full-stack starter | ✅ bounded starter merged in PR98: canonical functional App.jx, counter, CSS and retained state/focus/error recovery; see [starter proof](evidence/generated-starter.md) |
| ST-02 | 12; ST-01, M1-17–19, M2-01–07 | Independent contract/web/server template: real typed Spring greeting with loading/error/retry, one contract authority, root wrapper, own locked tools and assets inside the Boot JAR. Test from outside the framework checkout and run the JAR in an empty directory | 🟡 public-greeting template merged in PR98: shared contract, generated client, external browser and standalone JAR pass; broader platform/distribution qualification remains open |
| ST-03 | 12; ST-02 | Project-independent Maven `create` goal with bundled versioned templates, coordinate/package validation and deterministic atomic generation. Reject non-empty destinations and escaping paths; creation works without an existing POM | ✅ create goal merged in PR98: POM-free generation, validated coordinates and atomic destination checks, exercised by fresh external consumers |
| ST-04 | 09/12; ST-03 | Tool/bootstrap preflight and reproducibility: generated wrappers for supported OSes, pinned npm lockfile, automatic locked setup, actionable missing JDK/Node/Maven errors. No ancestor checkout or undocumented global tools | 🟡 wrappers, pinned lockfile and automatic bootstrap merged in PR98; macOS/Linux gate evidence does not qualify every supported OS or public distribution |
| ST-05 | 13; ST-02, HR-03; refines M2-09 | One root `jx:dev` invocation owns Spring and frontend readiness, one browser origin, ports, failure propagation and shutdown. API/asset errors retain correct responses; UI-only edits do not restart Spring. Public greeting and authenticated application profiles have separate claims | 🟡 public-greeting orchestration merged in PR98: one origin, separate backend restart, staged contract changes and shutdown; authenticated profile and platform scope remain open |
| ST-06 | 09/12/13; ST-03–05, M1-30, candidate artifacts | Fresh external consumer follows at most three commands; real browser API call, hot update, packaged JAR and process cleanup all pass. Introduce the template integration check and record cold/warm onboarding times; publish quick-start instructions only for resolvable artifacts | 🟡 candidate rehearsal merged in PR98: empty caches, file-only resolution, API/hot edits, offline Maven rebuild, Java-only JAR and cleanup pass; public publication and platform matrix remain open |

The [approved plan](approved-fast-dev-plan.md) puts ST/HR before final parity;
advanced R-28-04 class preservation follows ST/HR and does not block them.
ST-02 uses the implemented shared-contract/Boot prerequisites and generated typed
wire codecs. ST-05 delivers the startup portion of M2-09; its later
session/CSRF qualification remains required, so neither parent task is closed by
the public greeting demo alone.

### Fast compilation and editor buffers

Implementation checkpoint, 2 December 2026: the saved-source CLI parts of
HR-01–HR-06 are merged through PR98, including the
Counter/Todo/100-component timing matrix, default record-codec generation,
clean-Maven comparisons, bounded compiler caches and prompt SSE reconnection.
See [the qualification evidence](evidence/hot-reload-qualification.md).
HR-10 remains partial: the starter/Counter one-second Java p95 is not reliably
qualified. On 2 December, HR-07–HR-09 gained a shared bounded preview service,
immutable multi-file Java/JX/CSS snapshots and revision-aware editor adapters.
[Local editor evidence](evidence/editor-development.md) covers actual VS Code,
IntelliJ and Swing documents plus the real React compiler/browser path. TurboJ's
adapter is merged in its PR #1 at `d1bc232`, with a pinned public-source SDK bootstrap;
released distribution, unsaved latency/memory and broader platform qualification remain
open. The row criteria retain their full acceptance scope; these bounded results
do not establish general editor parity or public artifact availability.

| Task | GA / prerequisite | Change and acceptance | Status |
| --- | --- | --- | --- |
| HR-01 | 08/27; existing dev loop | Instrument edit-to-painted-frame stages; benchmark starter/current Counter, Todo and 100-component fixture with cold/warm separation, at least 30 edits per category, p50/p95/max and named machine. Establish evidence before choosing caches or adopting budgets | 🟡 measured Counter/Todo/100-component Java and CSS matrix merged in PR98; cold/warm and stage timings recorded, broader editor/platform measurements remain open |
| HR-02 | 27; HR-01 | Classify CSS/compatible image changes and publish them without Java or TeaVM compilation/remount. HTML shell/bootstrap/entry/vendor changes use an explicit restart path. Detect add/delete/rename and preserve errors/last-good output; demonstrate latency against HR-01 | 🟡 CSS/static-text/resource update paths and restart boundaries merged in PR98; measured CSS p95 meets the proposed local budget |
| HR-03 | 27; HR-01 | Persistent isolated development JVM with typed versioned session protocol, resolved Maven model/toolchain and bounded build queue. CLI proves repeated source-only edits without Maven subprocesses; configuration changes invalidate/restart explicitly. Record process/protocol ADR | 🟡 persistent isolated worker and bounded versioned protocol merged in PR98; source-only saves avoid Maven, unsupported build configurations fall back explicitly |
| HR-04 | 27; HR-03 | Reuse JX analysis and warm javac/file-manager infrastructure with in-memory sources/bytecode where supported. API/constant/generic/processor changes invalidate dependants; add/delete/rename and error recovery agree with clean Maven diagnostics and behavior | 🟡 reusable javac/JX state and six clean-Maven equivalence scenarios merged in PR98; arbitrary generators and broader build combinations remain outside fast mode |
| HR-05 | 27; HR-04 | TeaVM development caches on the pinned release; qualify cache/loader invalidation and async bridge behavior. Materialize files where required by supported APIs; retain explicit fallback and compare warm output behavior against clean builds | 🟡 pinned TeaVM cache reuse, 257-generation rollover and deletion reset merged in PR98; indefinite retention and broader applications remain unqualified |
| HR-06 | 27; HR-05 | Persistent bundler context, vendor reuse and immediate generation notification with bounded reconnect fallback. Atomic newest-successful publication; compatible functional hook checkpoints, old app retained on compile errors and lazy-module retention boundaries. Native class remount is the default refresh contract; advanced class preservation remains separate | 🟡 persistent bundling, generation notification, compatible functional state and last-good error recovery merged in PR98; broader retention/platform qualification remains open |
| HR-07 | 24; HR-06, M1-28 | IntelliJ saved/unsaved document snapshots through the service, revision-matched diagnostics and native Java editing retained. No compiler work on UI thread; test cancellation, multi-file changes, disposal, trust and stale-result rejection | 🟡 shared revision-aware IntelliJ preview service merged in PR98; actual SDK document/lifecycle checks pass, unsaved latency/memory and broad native Java parity remain open |
| HR-08 | 25; HR-07 protocol | VS Code consumes the same service and buffer contract, with equivalent correctness and latency checks; no separate build implementation | 🟡 equivalent VS Code service adapter merged in PR98 and installed VSIX exercised; broader unsaved-buffer qualification remains open |
| HR-09 | 26; HR-07 protocol, TurboJ project integration | TurboJ connects its native .jx editor to the same service. Preserve native Java analysis and prove versioned source changes; this connection alone does not close all GA-26 editing/debugging requirements | 🟡 native Swing/document service adapter merged in TurboJ PR1 at d1bc232; semantic editing, released distribution and broader GA-26 qualification remain open |
| HR-10 | 27/28; HR-06–08 | Initial latency and 100-update qualification: starter CSS p95 ≤200 ms, Java/.jx p95 ≤1 s, Todo/100 components ≤2 s as proposed targets; compatible functional hook state survives, no replay or cleanup regressions, bounded caches and retained generations. Assert ordinary Counter retention and compile-error recovery; qualify class remount separately, without crediting advanced class preservation. Record achieved budgets before enforcing them | 🟡 bounded 100-update/memory and clean-build checks merged in PR98; Todo/100-component Java and CSS budgets met locally, reliable starter/Counter Java p95 ≤1 s remains open |

The targets above have measured local results in the linked qualification record;
the starter/Counter Java p95 remains above its one-second target in that run.
HR work preserves the complete Maven Verify gate; it changes the
interactive development loop. M1-28 includes the early editor measurement; M7-04
extends qualification rather than deferring all latency work until beta.

## Language and developer experience

Requested by Luca on 21 November 2026. These follow the parity track; each is one
change with compiler or editor tests, a bench case written in the new form, and
the old form kept working. Order and milestone are set at a later review.

| Task | Change | Notes | Status |
| --- | --- | --- | --- |
| DX-01 | **Components without the class envelope.** A `.jx` file may declare `public static View Name(...)` at top level; the compiler generates the `@Component` class, its `JX` descriptor and, from the parameters, the props record | To be implemented in the `.jx` compiler, so it does not depend on Java's compact source files. To settle in the task: one component per file or several, how props are declared (parameters or a record), and how Java code refers to the generated class | ⬜ planned |
| DX-02 | **Object-literal syntax in markup.** `style={{color: "rgb(255, 0, 0)", opacity: 0.5}}` lowers to the typed `Style` API; the same literal form is considered for other typed values | String values need quotes: an unquoted `rgb(255, 0, 0)` cannot be told apart from a Java call. Keys are checked against the target type; an unknown key is a compile error at the `.jx` position | ⬜ planned |
| DX-03 | **`var` and static imports as the documented style.** `var right = useState(0);` with `import static jx.Hooks.*` | Already compiles today (checked on a bench case on 21 November 2026). The task is to cover it with compiler and bench tests, confirm the hook-placement checks and both editors handle unqualified hook calls, and switch the examples and guide to this form | ⬜ planned |
| DX-04 | **`console.log`.** A `jx.browser.Console` API whose static import gives `console.log(...)`, `warn`, `error` and `debug` in ordinary Java | `import static jx.browser.Console.console;` makes `console.log("x")` valid Java with no language change. Values are formatted on the Java side; the bench keeps its own log for assertions | ⬜ planned |
| DX-05 | **Documentation on hover in IntelliJ, then VS Code.** Hovering a component tag shows the component's Javadoc and its props with types; hovering a prop shows the record component's documentation; hovering an HTML attribute or event such as `onClick` shows its meaning and the handler type; hovering inside Java expressions keeps the native Java documentation | Component and prop documentation comes from the same compiler metadata that completion uses. Attribute and event documentation needs the DOM schema planned for the parity track (R-25), so that part lands with or after it | ⬜ planned |

## Test tooling

Requested by Luca on 21 November 2026.

| Task | Change | Notes | Status |
| --- | --- | --- | --- |
| TT-01 | **Cherry Test configuration.** A `cherry-test.yaml` at the repository root so one run covers unit tests (Maven modules), integration tests (Spring example, Maven plugin, language server), functional browser tests (bench, runtime, counter, todo, hot reload) and produces one browsable report | Uses Cherry Test's `maven` and `playwright` adapters. The Playwright configurations must write their JSON results and screenshots where the adapter expects them; that wiring is settled by trial runs in the task. Done on 22 November 2026: unit tests of five Maven modules with JaCoCo coverage and CRAP scores (baseline in the [tooling guide](tooling.md)). Open: integration and browser test kinds | 🟡 partial |
| TT-02 | **Visual tests.** Screenshot comparisons for the examples and for bench cases whose result is visual (style, SVG, hidden activity, hoisted styles), run as Cherry Test's `visual` kind, with expected, actual and difference images in the report | Baseline images are recorded per platform; the first set is macOS Chrome, and CI needs its own Linux set | ⬜ planned |
| TT-03 | **A bench gallery page.** A page that lists every bench case with links to open it on the JX side and on the React reference side, served by the existing bench server | For looking at cases by hand; it adds no assertions | ⬜ planned |
| TT-04 | **PIT mutation testing through Cherry Test.** Changed Java files are mutated by PIT on every Cherry Test run, with the result in the same report | The installed Cherry Test 0.3.16 has no built-in PIT; it needs the newer Cherry Test. Updating the installed tool is Luca's decision. After the update, check that the existing configuration starts PIT and record the first score | ⛔ blocked on the Cherry Test update |
| TT-05 | **Cherry Test without a `mvn` on the `PATH`.** A plain `cherry-test` run works in a fresh clone | Cherry Test looks for `mvnw` in each module's directory, and JX has one wrapper at the root. Either Cherry Test looks for the wrapper in parent directories (a change in Cherry Test), or the JX setup documents and checks an installed Maven | ⬜ planned |
| TT-06 | **Quality thresholds in the gate.** A run fails when coverage of changed code, a CRAP score or the PIT score is worse than an agreed limit | Today the figures are reported and nothing fails. Needs agreed limits first: a CRAP limit for new or changed methods, a coverage floor for changed lines, and a PIT threshold once TT-04 runs. Browser-side code is measured by the bench, not by these figures | ⬜ planned; limits to be agreed |
