# Branch consolidation — 2 December 2026

The requested repository state is one `main` branch, reached through a verified
pull request. The [head inventory](branch-consolidation.tsv) preserves the exact
local branch tips considered during consolidation. The separate verified Git
bundle `.cache/branch-audit/pre-consolidation.bundle` retains the original refs.
Existing worktree files and the user's starter edit are preserved.

The development stack is accepted in [PR98](https://github.com/lmrrcc/jx/pull/98),
merge `e43f97a`; its eight feature branches and their superseded PRs are retired.
Fifty-five earlier remote branches with accepted PRs were retired first.

The remaining candidate combines the following actual implementations:

- Native editor and functional hook integration (`b4896e7`), including the shared
  development service, tested against the installed VS Code extension and actual
  IntelliJ SDK. Its complete 24-step local push gate passed in 1,214 seconds.
- Typed Flight values and progressive Server Functions (`1b8b615`), native cache
  ownership controls (`491faa3`) and the public root-option probes (`ade9f8f`).
- Runtime creator ownership, typed class checkpoints, candidate preflight,
  native event identity, files and transitions (`0303fa7`). The persistent compiler
  now regenerates the same neutral class entry as Maven on every source snapshot.
- Functional source locations (`7bb95ea`), typed drag effects (`fd79078`) and
  symmetric capture/restore envelope validation (`f4bff96`). Diagnostic metadata
  is excluded from hook fingerprints, retaining compatible state signatures.
- The dated [handoff](../handoff.md), preserved as historical context (`c1a6e6f`).

Earlier publication branches and backup tips are superseded snapshots of these
implementations or of accepted main. Their ancestry is retained without replaying
obsolete implementations or reverting accepted qualification. In particular,
`fix/hot-activity-checkpoints` explicitly records a failing investigation, not a
working hidden-state implementation. Its commit remains historical evidence;
the selected runtime retains explicit rejection for unproved hidden commits.
No failing experiment is represented as an accepted feature.

The selected component-copy contracts, small-scalar schema/compiler tests,
ViewTransition timing consumer, hot binding capacity/retained-key fixtures,
and exported-owner mutation record were compared with their alternate tips.
Current native owner bindings, Pure policies, accepted editor initialization and
published ABI2 contracts take precedence over their earlier variants. The class
context witnesses retain the later seven-assertion registration; the older two
renamed witnesses add no distinct feature-pair credit. Additional historical
event-predicate and creator/copy mutation receipts are preserved in their evidence
pages without attributing a fresh mutation run to this candidate.

Combined verification now includes a passing selected JVM/TeaVM install and both
actual class-save workflows (Maven and persistent compiler), proving preservation,
rejection before teardown and recovery. The complete Chrome matrix passes 1,153
checks with 223 declared mode exclusions across 172 cases in 11.5 minutes. All 83
registered feature pairs have passing witnesses in every declared mode; 6,245 of
the 6,328 active pairs still lack complete evidence. The recorded tables add three
cases and otherwise retain their outcomes; existing appended rows are sorted.

An earlier matrix run hit hydration timeouts during severe host contention and
was interrupted. The same unchanged hydration controls passed after load dropped;
the successful complete run uses the configured assertions, timeouts and two
workers. No timeout or assertion was relaxed. The complete 25-step push gate and
CI are required before this candidate reaches `main`; their eventual PR result
is authoritative for acceptance. Older branch-specific results do not qualify the
new combined tree by themselves.

This consolidation does not close full React parity, general hidden-class
preservation, public artifact publication, cross-platform support or production
pilots. Those remain governed by the [task list](../ga-tasks.md).
