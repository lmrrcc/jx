# Selected resource replies and conditional Context — R-27-17

7 December 2026. Nineteen individually assessed contracts, with independent
native React and Java/.jx consumers. Required modes are client, hydration and
lazy. Static comparison covers initial markup without interaction credit. The
complete local matrix qualifies all nineteen, reaching **340/6,328**; twelve
compiled mutants are assertion-detected with complete baseline/restoration.
Exact-commit local and CI delivery gates remain required.

## Two distinct contracts

`use-context-selection` uses two Context descriptors with the same default string.
Each scoped reader always calls `useContext` and conditionally calls `use` on the
primary and independent descriptors, then calls ordinary state and reducer hooks
in fixed positions. Both read APIs must agree on the nearest explicit value,
including null. Provider changes cannot alias the descriptors, and disabling then
restoring the conditional reads must preserve each reader's later hook slots and
exact DOM node. The two owners finish with independent state/reducer values 3/9
and 2/6. These observations establish the two Context contracts separately from
the fifteen promise contracts; provider presence in a promise scenario is not
substituted for conditional Context evidence.

Individual review adds two further cross-family obligations to those seventeen:
`jsx:conditional-rendering`/`use` explicitly requires legal conditional reads
before fixed ordinary hook slots, which the same toggle and provider assertions
exercise; `Suspense`/`use` requires nearest initial fallback, no child commitment,
selected reveal, retained transitioned content and actual rejection out of
Suspense into its owning boundary. Its witness spans all three corresponding
assertion blocks. These are explicit assessed contracts, not automatic credit
for other APIs present in the consumer. The distinct `use`/`useTransition`
contract remains unwitnessed here: this scenario's failure is selected urgently,
so rejection of a transition action still deserves its own complete observation.

`combined-use-resources` mounts two parent scopes, each owning two task tokens.
Actual click and submit commands capture an immutable policy and amount outside
rendering, allocate two stable consumer promises and retain two independently
settled transport gates. Nine explicit request groups crossed with two fixed slots
bound the page to eighteen operations and four active owners. Cancellation clears
current ownership before settling the local consumer. Late transport completion
is observable as ignored work; it cannot publish to a removed or replaced owner.

Each transport resolves an immutable receipt containing its request, slot,
captured policy and amount, and derived style properties. Rendering reads that
actual receipt through `use`; it does not copy a selected request name into a
pretend result. Each scene invokes the resource hook twice in fixed positions.
Inside each call, independent state, reducer and store hooks precede the resource
read; value-specific memo, passive observer, insertion rule, layout measurement
and committed diagnostic follow it. If the first resource is ready but the second
still suspends the scene, neither call may commit new resources or partial output.

## Observable sequence

Reverse initial readiness reveals beta only after both of its resources resolve.
Alpha's first resource then resolves alone. A second store publication changes
the source to 3@2 before alpha's second resource resolves, so both released calls
must commit the latest snapshot with exactly one reader each. Initial pending
attempts own no child styles, observers or layout targets.

Alpha increments its two local counters, selects OLD in a transition and keeps
its committed replies usable. Further actual clicks accumulate the first counter
to 2 and its reducer to 6, while the second counter remains 1. Editing amount
before changing policy makes the cached command's policy dependency observable.
Actual form submit captures SELECTED with policy 6/amount 3 and prevents navigation;
the later controlled draft 4 remains current. OLD's local consumers cancel and
its two independently released transports are ignored. SELECTED's first reply
alone cannot commit output, callbacks, diagnostics or CSS. Its second reply
commits both immutable receipts with retained state and the same scene node.

Selected receipts remove the prior inline margins and change padding. A later
AFTER_STYLE selection re-adds margins after both resources resolve. The assertions
read actual computed styles and geometry and retain exact stylesheet handles
through partial readiness. An explicit unique-sheet assertion precedes handle
lookup so an ambiguous locator cannot masquerade as mutation detection.

Removing alpha during REMOVED cancels two local consumers and releases its child
resources. Restoring alpha and starting FRESH creates new local state; late
REMOVED transports remain ignored. Beta's actual DOM and resources stay mounted.
FAILED's second resource resolves before the first rejects with original message
`rejected FAILED/first`. The actual owning boundary reports the failure, releases
alpha resources and preserves its parent's urgent draft. Recovery resets that
boundary with two new stable resources while later draft edits survive readiness.
Final closure requires zero owners, consumers, transports, readers, observers and
styles; exactly nine commands, eighteen starts and four ignored old transports.

## Native characterization

Both independently authored native Strict Mode consumers pass on their first
attempt, using actual browser events, controlled completion, unchanged 20-second
test deadlines and zero retries:

- Conditional Context: **one pass in 2.5 seconds**, 974ms body;
  `jx-r27-use-context-native.log`.
- Selected resource replies: **one pass in 9.4 seconds**, 7.4-second body;
  `jx-r27-use-resource-native.log`.

The native resource scenario uses official DevTools inspection to verify two
committed labels per scene without changing logs, DOM or resource counts.
Twelve candidate mutations target captured policy, composite selection, retained
state/reducer values, subscribed callbacks, diagnostic and geometry freshness,
local cancellation, removed inline styles, stylesheet cleanup, Context identity
and explicit null. No new public framework API is proposed.

## Executed checks

The work is based on accepted [PR112](https://github.com/lmrrcc/jx/pull/112), merge
`28a6c4d1b3d3eeae464173cecc056f97970687d0`, whose tree is identical to its tested
head. The uncommitted consumer moved unchanged onto `codex/r27-use-contracts`.

The 34-module Maven reactor passes through javac and TeaVM in **70 seconds** on
the first attempt. Focused comparison then passes **all 24 outcomes in 32.5
seconds**: both new cases and the preceding suspended commitment consumer, on
React and JX in client, hydration, static and lazy. No compilation or focused
attempt failed. Individual tests keep their 20-second deadline, two workers and
zero retries. That focused run used the shell's default Node 20.20.2; it includes
no case that needs Node 22. Every later check uses Node 26.3.0.

Logs: `jx-r27-use-build.log`, `jx-r27-use-assets.log` and `jx-r27-use-focused.log`.

## Mutation environment correction

The first two campaigns stopped before applying any mutant. Their complete
unmutated baseline failed five server cases (`combined-resource-hydration`,
`combined-server-stream`, `server-native-backpressure`, `server-http-disconnect`,
`server-native-failure`) with `TypeError: Promise.withResolvers is not a function`.
The shell resolved nvm's Node 20.20.2 before Homebrew's Node 26.3.0. The repository
requires Node 22 or later and CI pins 22. Only the second campaign retained its
baseline log: **631 passed, 5 failed, 112 skipped**. The first ran without `--keep`,
and the runner deleted its scratch copy. No source changed between attempts.
Putting Homebrew's Node first fixed the baseline. Neither stopped campaign gives
any mutation credit. Logs: `jx-r27-use-mutations.log` and
`jx-r27-use-mutations-2.log`.

## Mutation observations

The third campaign selects the twelve candidates with `--only` and scopes mutated
runs with `--cases combined-use-resources,use-context-selection`. Its selection
pattern also matched the existing `use-context-default`, so the campaign ran 13
mutants. The complete JX baseline passes **636 checks and 112 declared mode
exclusions / 748 outcomes in 3.1 minutes**. All thirteen mutants compile and fail
explicit assertions: **13 killed, zero survived and zero unusable**. Full unmutated
restoration passes the same **636 checks and 112 exclusions in 3.1 minutes**.
The campaign took 830 seconds. Every timeout line in the mutant logs is the
five-second retry window of a Playwright `expect`; no startup error or whole-test
deadline counts as a detection.

The ten resource mutants fail in client, hydration and lazy, while static passes.
`use-context-descriptor-alias` and `use-context-default` fail in all four modes
because the initial markup already shows the wrong read. `use-context-null-default`
fails in client, hydration and lazy.

| Mutant | Observed counterexample |
| --- | --- |
| `use-resource-stale-policy` | SELECTED captures delta 4 from the earlier policy instead of the edited delta 6. |
| `use-resource-stale-selection` | After the selected readiness the first call still shows FIRST `alpha:2` amount 1 instead of SELECTED `alpha:6` amount 3. |
| `use-resource-lost-state` | The second urgent click leaves the first counter at 1 instead of 2. |
| `use-resource-lost-reducer` | Repeated urgent dispatches leave the reducer at 3 instead of accumulating 6. |
| `use-resource-stale-callback` | Beta's value-specific observers report store revision `2@1` instead of the current `3@2`. |
| `use-resource-stale-debug` | Official inspection reports beta's committed labels at `2@1` instead of `3@2`. |
| `use-resource-stale-layout` | Beta's measured geometry stays at 37px where the committed receipt requires 38px. |
| `use-resource-consumer-retained` | Replacement leaves four pending local consumers instead of two, separately from the four retained transports. |
| `use-resource-margin-retained` | The selected receipt without a margin keeps a 6px inline left margin instead of 0px. |
| `use-resource-sheet-retained` | Selected commitment leaves four connected resource stylesheets instead of two. |
| `use-context-descriptor-alias` | The independent descriptor reads `alpha` from the primary provider instead of its own default `same`. |
| `use-context-null-default` | Conditional `use` returns `same` where the provider's explicit null must be preserved. |
| `use-context-default` (existing framework mutant in `ReactHooks`) | Framework `use(context)` ignores providers: the conditional primary read returns the default `same` instead of the nearest `alpha`. |

All accepted failures were reviewed by hand against the mutant logs. Log:
`jx-r27-use-mutations-3.log`; per-mutant, baseline and restoration logs are under
`mutants/`.

## Coherent matrix

The complete matrix runs every Verify preparation step except `CheckBaseline`,
which correctly rejects the nineteen registrations before their result rows exist,
followed by `BENCH_UPDATE=1 java tools/Conformance.java local`. No rows are
inserted by hand. All eight coherent shards pass **1,273 checks and 223 mode
exclusions / 187 cases / 1,496 outcomes** in 456 seconds end to end, with 5.9
minutes of test execution. Coverage reaches **340/6,328 qualified pairs**,
nineteen more than accepted PR112, with **5,186 missing, zero failed and 802
individually excluded**. The recorded-results diff only adds rows: two case rows
and nineteen witness rows. Every preceding row is byte-for-byte unchanged, and
static markup gives no interaction credit. `CheckBaseline` then passes with 187
cases and 340 witnesses on 340 unique registered pairs.

The run is `873a2863-aed0-4f39-8352-6f81e53d6f6b`, based on accepted merge
`28a6c4d1b3d3eeae464173cecc056f97970687d0` plus working source digest
`2afd9dd1b2fdac22f28271ec0ba507a2a945f88a61d8f714385f787a1c0ed36e`, which includes
the user's unrelated `App.jx` edit. Inventory:
`c79026d8c81ff99a7430ac103aa85385b06153f2ea0c51cd2c7b633fa4fbba49`; tools:
`95b218cdef0cf837606fe8dcce7be24840451a0fb26bee903f01403d28ca47d1`; build:
`32a4bb90f9885265aa82ea9296b8cc8d4740eeb5c79a178dd88742247387f7fd`. Receipt:
`jx-r27-use-matrix.log`.

Exact-commit local and CI delivery gates remain required. The user's unrelated
`App.jx` edit stays outside delivery. R-27, the fixed 6,202 target and broader
GA gates remain open. The distinct `use`/`useTransition` rejection contract
remains unwitnessed.
