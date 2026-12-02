# React option integration qualification

25 November 2026. The tested source is `cc929bb` on the temporary integration
branch. This record qualifies the combined source; it does not replace focused
pull requests, their local push gates or exact-head Verify checks.

## Combined boundaries

| Boundary | Original source | Evidence |
| --- | --- | --- |
| Nullable/sparse class state and checkpoint admission | `50fde0a`, `1ff6ac6`, `c205ca2` | [nullable state](class-nullable-state.md) |
| Committed class journal and compiled protocol attestation | `a3e4e26` | [journal](class-checkpoint-journal.md) |
| Raw class props, native defaults and direct `.jx` authoring | `7195939` | [defaults](class-default-props.md) |
| Typed functional/class element copies | `32f0349` | [copies](component-clones.md) |
| Native Writable delivery and HTTP disconnects | `5643be9` | [delivery](server-native-writable.md) |
| ViewTransition callbacks, names and animation handles | `70d5494` | [transitions](view-transition-options.md) |
| Ordered file form values and bounded binary reads | `e0f5305` | [files](form-data-files.md) |
| Deprecated/UNSAFE class lifecycle callbacks | `d4cf202` | [legacy lifecycles](class-legacy-lifecycles.md) |

The integration keeps both immutable defaults and legacy policies in every class
descriptor modifier. Native constructors receive both default metadata and the
six independently declared lifecycle flags. React still owns default resolution,
legacy suppression, pending-state queues and reconciliation. Raw clone overrides
remain separate from initial input. Typed component-copy factories and raw class
factories coexist without changing the old factories' binary return descriptors.
An independent source review found no blocker in these conflict resolutions.

## Executed checks

`./mvnw -B -ntp -Dmaven.repo.local=.cache/maven-repository
-pl tests/conformance,tests/runtime-browser -am package` passed in 42.326 seconds:
82 core, 17 React, 7 Elm, 59 compiler and 15 Maven-plugin tests, **180 JVM tests**.
TeaVM built the browser and server applications. This selected reactor did not
run the language-server or packaged IDE checks.

`BENCH_UPDATE=1 BENCH_PORT=59190 npm run test:bench` passed **1,041 checks with
223 not-applicable cells across 158 case IDs**, in 4.1 minutes:

| Mode | React | JX |
| --- | --- | --- |
| Client, including Node-only cases | 156/156 | 155/155 |
| Hydration | 116/116 | 116/116 |
| Static HTML | 122/122 | 122/122 |
| Lazy route | 127/127 | 127/127 |

The reviewed result diff adds eleven previously unrecorded case rows and changes
no existing row. The two copy witnesses were already registered by their source
commit: all **64/6,328** registered interaction pairs still pass in every declared
mode. The remaining 6,264 candidate pairs have no complete evidence; co-occurrence
in this integration does not add pair credit.

`npm run build:runtime` and `npm run test:runtime` pass **32 Chrome checks** in
8.3 seconds, including checkpoint admission, root ownership, portals and omitted
incoming owners. These are not the separate real Maven rebuild hot-workflow suite.

`CheckAgentSetup`, `CheckBaseline` and `git diff --check` pass. Baseline checks
validate evidence structure, not runtime behavior.

## Scoped mutations

The first isolated campaign at evidence commit `e296d4a` (production source
`cc929bb`) passed its unmodified JX baseline, then finished with **8 killed,
0 survived, 0 unusable**, exit 0:

| Mutant | Detecting cases |
| --- | --- |
| `class-null-state-emptified` | class-nullable-derived, class-nullable-state |
| `class-own-undefined-deleted` | class-defaults, class-nullable-derived, class-nullable-state |
| `class-defaults-dropped` | class-defaults, class-defaults-authoring |
| `class-default-null-omitted` | class-defaults, class-defaults-authoring |
| `class-clone-default-eager` | class-defaults |
| `component-clone-props-ignored` | component-clones |
| `component-clone-ref-lost` | component-clones |
| `class-legacy-unsafe-mount-aliased` | class-legacy, class-legacy-interrupted, class-legacy-server, class-legacy-suppression |

Command: `java tools/MutateBench.java --only
class-null-state-emptified,class-own-undefined-deleted,class-defaults-dropped,class-default-null-omitted,class-clone-default-eager,component-clone-props-ignored,component-clone-ref-lost,class-legacy-unsafe-mount-aliased
--keep`. Log: `/private/tmp/jx-react-options-mutations-first.log`; retained scratch
suffix: `jx-mutation-3306759765052529558`. Each mutant compiled before the browser
failure was credited. This does not rerun the historical full mutation catalog.

The second isolated campaign at evidence commit `4dcaf41` (the same production
source `cc929bb`) also passed its unmodified JX baseline and finished with
**8 killed, 0 survived, 0 unusable**, exit 0:

| Mutant | Detecting cases |
| --- | --- |
| `view-transition-update-dropped` | view-transition-errors, view-transition-lifecycle |
| `view-transition-types-dropped` | view-transition-lifecycle, view-transition-shared |
| `view-transition-cleanup-dropped` | view-transition-errors, view-transition-lifecycle, view-transition-shared |
| `view-transition-name-identity-lost` | view-transition-shared |
| `form-file-high-bit-dropped` | form-files |
| `form-file-identity-recreated` | form-files |
| `form-file-buffer-brand-unchecked` | form-files |
| `class-legacy-next-context-stale` | class-legacy |

Command: `java tools/MutateBench.java --only
class-legacy-next-context-stale,view-transition-update-dropped,view-transition-types-dropped,view-transition-cleanup-dropped,view-transition-name-identity-lost,form-file-high-bit-dropped,form-file-identity-recreated,form-file-buffer-brand-unchecked
--keep`. Log: `/private/tmp/jx-react-options-mutations-second.log`; retained scratch
suffix: `jx-mutation-11555765560754670867`. All eight mutations compiled and failed
the intended behavioral assertions. The scratch runner reuses its detailed log;
the campaign summary records every outcome, not separate retained logs per mutant.

## Remaining qualification

The two scoped campaigns cover sixteen selected regressions, not the full
historical catalog. Class journal mutations still require the actual hot/runtime
harness and must not be credited from the conformance-only runner.

This candidate does not include ServerFunctions/postback branches or the follow-up
legacy `.jx` declarations. Their evidence remains separate. No full historical
mutation campaign, additional browser, installed IDE, production performance,
G0 completion, starter or new compiler-daemon hot-reload claim is made here.
