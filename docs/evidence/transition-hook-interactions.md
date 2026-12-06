# Transition hook ownership — R-27-12

6 December 2026. This tranche follows the async snapshot consumer. It exercises
fifteen individually assessed relationships with `useTransition`; their contracts
and required client/hydration/lazy modes are unchanged. Static mode compares only
initial markup. Registrations and focused checks supply no pair credit without
the complete coherent matrix.

## Consumer and native behavior

`combined-transition-hooks` has independent React and Java/.jx implementations.
Each of two owners calls the custom hook twice, with separate urgent state and
reducer values, an immutable selected scene, and a real hook-owned transition.
The scene is passed through an actual Context provider to a descendant. A shared
immutable store publishes while actions wait on controlled transport gates.

The hook action returns the actual asynchronous completion. Its post-await scene
selection enters a standalone transition. The native renderer coordinates
overlapping async actions: resolving the peer and second actions first does not
commit their scenes while the first action remains pending. Urgent count/reducer
edits and store publications stay visible and survive the final selected commit.
This follows the observed native behavior; the fixture promises no independent
completion of overlapping transitions.

Each hook's bounded local consumer can settle on disposal or replacement while
the transport remains outstanding. Late transport settlement cannot publish into
a new owner. Ten enum-named operations reuse the preceding fixture's typed Java
transport helper. The native reference's independently implemented transport and
store helpers are extracted unchanged and shared by the two reference consumers.
No new public cancellation or scheduling API is introduced.

## Observable contracts

| Witness | Shared observation |
| --- | --- |
| `transition-hook-custom` | Repeated hook calls retain their own urgent values and action ownership; removal settles the old consumer without changing a replacement. |
| `transition-hook-provider` | A pending scene keeps its committed provider value; selected completion changes only that scope and preserves urgent edits. |
| `transition-hook-nested` | Standalone post-await updates follow native entanglement while three hook actions complete in reverse order. |
| `transition-hook-callback` | A later invocation uses changed starter dependencies and commits the current selected policy without resetting urgent state. |
| `transition-hook-debug` | The unmodified official inspector reports committed pending and scene values without completing actions or changing resources. |
| `transition-hook-effect` | A passive status observer follows pending and committed scene changes; urgent-only changes retain it, and completion/removal release it. |
| `transition-hook-insertion` | Pending selection retains the actual stylesheet; selected commitment replaces its policy rule and obsolete work installs nothing. |
| `transition-hook-layout` | Urgent geometry updates while destination work waits, then final layout measures the selected scene with pending false. |
| `transition-hook-memo` | Pending-only updates retain the cached quote; urgent inputs and committed selection replace it without exposing obsolete values. |
| `transition-hook-reducer` | Urgent actions accumulate during pending selection and survive commitment without crossing hook owners. |
| `transition-hook-state` | Urgent local edits survive settlement, rejection/recovery and supersession on the current mounted owner. |
| `transition-hook-store` | Every current reader sees store publications while pending, and final selection retains the latest snapshot. |
| `transition-hook-attributes` | Native `aria-busy` and disabled export state follow pending ownership; urgent editing stays enabled and native clicks cannot execute a disabled export. |
| `transition-hook-mouse` | Actual clicks remain responsive during pending work, and selected completion preserves their urgent edits without duplicate publication. |
| `transition-hook-style` | Typed inline margins retain the committed scene policy during pending work and update only with selected commitment on the same DOM node. |

Native inspection can replay `useTransition` with synthetic return values. The
diagnostic therefore formats a ref populated by a real layout commit, as in the
accepted callback diagnostic consumer. Actual DOM, computed CSS and passive
notifications independently verify that committed snapshot. No test supplies a
hook tree or invokes a formatter manually.

The scenario covers handled rejection followed by a successful action, removal
and remount, replacement before old transport completion, repeated inspection,
and complete closure of owners, consumers, transports, styles and subscriptions.

## Verification status

Before the DOM extension, the draft Java hook and three .jx components pass actual
compiler lowering and javac. That isolated native client scenario passes in **5.3 seconds** with the
configured 20-second deadline and zero retries. This preliminary run uses one
actual worker for its one case and has no canonical qualification reporter.
Receipts are `jx-r27-transition-draft-compilation.log` and
`jx-r27-transition-native-draft.log`.

Six mutation candidates target the returned action promise, current starter
dependencies, post-await transition context, passive observer dependencies,
disabled export policy and premature inline styling. The integrated runner's classification, progress and exact
selection guards pass `--check`; native Playwright test discovery selects exactly
the four JX projects for this case. These are selection checks, not browser
execution. Receipts are `jx-r27-transition-runner-check.log` and
`jx-r27-transition-selection-list.log`.

The eight-module Maven reactor passes in 1 minute 13 seconds. Its first browser
run exposes a fixture construction error: the Java consumer supplied a color
outside `InsertionStyles.Rule`'s allowed values, so all three interactive JX modes
fail before mounting. The reference and the preceding async consumer pass. The
fixture now uses an existing allowed color on both sides; the helper validation,
framework runtime, deadlines and retry settings are unchanged.

After rebuilding the conformance module in 25.423 seconds, **all 16 focused
React/JX outcomes pass in 37.2 seconds** across client, hydration, static and lazy
modes. This includes all eight preceding async outcomes after extracting the
shared native helpers. Receipts are `jx-r27-transition-focused.log` (initial
failure) and `jx-r27-transition-focused-confirmation.log` (passing correction).
The integrated runner checks also pass, including exact selection and real
process boundaries; receipt: `jx-r27-transition-runner-confirmation.log`.

The complete scoped mutation campaign passes in scratch
`jx-mutation-5158063538032799422`. **Six compiled mutants are assertion-detected,
zero survive and zero are unusable.** Both the full JX baseline and restored-source
runs pass all **612 checks and 112 declared mode exclusions / 724 outcomes**.
Every mutated run declares all four modes of the selected case; all three
interactive modes fail the relevant assertion and static markup still passes.
Individual deadlines, two workers and zero retries are unchanged.

| Mutant | Actual detected observation |
| --- | --- |
| `transition-hook-promise-dropped` | `idle` appears while the owned action must remain `pending`. |
| `transition-hook-stale-starter` | The selected scene is `UPDATED/alpha:2` instead of the current `UPDATED/alpha:4`. |
| `transition-hook-post-await-urgent` | `PEER/beta:5` appears before the shared actions settle, replacing the required committed `initial/beta:5`. |
| `transition-hook-stale-observer` | Notifications report `false` for all three pending owners. |
| `transition-hook-export-enabled` | Export is enabled while pending ownership requires it disabled. |
| `transition-hook-urgent-style` | Computed margin becomes `4px` while the committed scene still requires `2px`. |

The command exits zero only after successful full restoration. Receipt:
`jx-r27-transition-mutations.log`; the retained scratch contains `baseline.log`,
each `mutant-<id>.log`, and `restored.log`, so later builds cannot overwrite
earlier assertion evidence. These JX-only checks supply no pair credit.

The complete matrix passes **eight coherent shards**, with **1,225 checks and
223 declared mode exclusions / 181 cases / 1,448 outcomes**. It qualifies
**261/6,328 pairs**, an increase of **fifteen** over PR107's accepted 246, with
**5,265 missing, zero failed and 802 non-applicable**. The golden diff is exactly
one new case and fifteen witness rows; every earlier outcome is unchanged.
Static markup supplies no transition interaction credit.

This pre-commit run is `502b13d7-a33b-462a-918b-66a48fd98b50`, based on
`10e674c52832d2ce94fdd12150b132876f12afa7` plus working source digest
`eba9f2cc4bd9168c2485a2e7d5d631142b0b2c78d4cc37a3125c57da202d4e92`.
Its inventory digest is
`ded1390b56bc653b84a080a52eec97d713629ac63a1e9436741889117a1d1c04`, tool digest
`95b218cdef0cf837606fe8dcce7be24840451a0fb26bee903f01403d28ca47d1`, and build digest
`ca0929df95cc43b796f901dd8cb4e366a46c48f9725942f207d164d8f0e61bf3`.
Receipt: `jx-r27-transition-matrix.log`.

PR107 merged as `512b59fd` after its final 41-step local gate and both CI workflows
passed; its tree matches the tested head. This new tranche is carried forward
unchanged on that accepted baseline.

## Accepted delivery

[PR108](https://github.com/lmrrcc/jx/pull/108) merged as `bede6881` after all
**41 local Verify steps passed in 1,360 seconds** on
`47d718e359e8799df23aa754abfcd51b38bfa754`. Both
[push Verify](https://github.com/lmrrcc/jx/actions/runs/47674569248) and
[PR Verify](https://github.com/lmrrcc/jx/actions/runs/47674645865) pass, including
all eight shards and `framework`. The merged tree equals the tested head:
`0d3bdeaab56769c42a1eefd97f13934b2bdb5140`.

The exact local receipt is run `7e5e7cf6-1058-4f86-9c2e-9a1355a39b48`, source
`4aef495c1e8178bfe66d9cb82872ac1c24a56cb7b4a84d0ca2816da968b352c8` and build
`d54f69bf2658f09811868cfd4703d772dbaaab36095a075b73e42bdf5bfef113`; inventory
and local tools match the pre-commit digests above. The PR test-merge report at
`0aac93047eb4d7e23189eaa3045c8560f4d47ccb` has the identical source/inventory,
run `e137dd05-b000-4c8c-bb69-f56f515c3142`, tools
`f2bf4ad9269d56e16d13f0ef64e0eef66528f16fc988244e22c2d3dc90984eaf`, and build
`18428a577afae00485daf44d92cfa96be65ecebd9a193d240c5af41ea35a1815`.
Both receipts confirm 261 qualified, 5,265 missing, zero failed and 802 excluded.

The first push attempt correctly failed at fresh-starter artifact staging with
`No space left on device`, before that browser check. A bounded cleanup removed
only enumerated regenerable caches in earlier proof copies. All 14,592 noncache
files retained matching SHA-256 hashes. The full unchanged-commit confirmation
then passed; no runtime, deadline or retry change was made for this failure.
Receipts: `jx-r27-transition-push.log`, `jx-r27-cache-cleanup.log` and
`jx-r27-transition-push-confirmation.log`.

The explicit exact-commit `aggregate --qualify` check correctly fails solely
because 261 is below 6,202 (`jx-r27-transition-98-gate.log`). The 98% target,
remaining R-27 campaign and broader GA gates stay open.
