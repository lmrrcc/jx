# Class checkpoints and retained hot bindings: protocol 4 integration

This is a local qualification track, not a publication or a completed R-28-04.
It combines retained native View bindings from `8fcb8a5`, canonical keyed binding
identity and capacity/root-lifetime fixtures with explicit nullable/Presence
codecs, native Pure checkpoints, the hidden-commit investigation and candidate
decoder preflight. Source `acedb6d` passed the combined reactor and runtime;
`b943a84` additionally corrects the hot-workflow's final protocol error assertion.

## Preserved contracts

The class owner clones the original native element. This preserves creation-time
props, defaults, refs and React's creator identity. It allocates attempt metadata
per actual owner invocation, never in the retained binding cache. Both direct
materialization and retained hot bindings carry the same `trackSkipped` policy:
default native Pure has no variable attempt prop or artificial update policy;
an explicit policy keeps the exact-attempt correlation. Root registration is
independent of that policy, so a tokenless Pure in an external root still rejects.

Restore validates decoded state through the incoming descriptor. Null aggregate
state requires explicit nullable admission; non-null state retains the exact
declared schema, including Absent/Undefined/Present distinctions. Codecs remain
explicit and typed. Generated sparse-authoring consumers now verify admitted
checkpoint schema/codec identity and construction purity rather than the earlier
temporary rejection. Strict props and strict aggregate state remain strict.

Protocol 4 distinguishes this combined runtime from the preceding version 3.
Its guards retain version-3 root binding-map checks and version-2 class journal
checks. The actual Maven bootstrap exports the candidate registry validator and
runs it before disposing the active root. The registry/entry must be pure by
contract; this is not a sandbox for arbitrary application initialization.

## Executed checks

- Initial package: two real-javac sparse-authoring probes failed because they
  still required checkpoint rejection. Production and compilation succeeded;
  the probes now check the qualified admission contract without invoking codecs.
- Selected reactor: **208 JVM tests** (102 core, 17 React, 7 Elm, 67 compiler,
  15 Maven) and TeaVM compilation passed in **36.524 seconds**.
- Rebuilt ESM bundle: **71 runtime checks passed in 12.1 seconds**, comprising
  70 Chrome cases and the Node export-discovery contract. This includes retained
  keyed/portal/lifecycle identity, bounded failed-plan recovery, root disposal,
  null/sparse restoration, default/custom Pure, rejected speculative/hidden work,
  external-root refusal and active protocol 1/3 rejection against protocol 4.
- Actual Maven `browser` goal with hot reload enabled: **five preflight checks
  passed in 6.4 seconds** (four Chrome, one export contract). Decoder failure,
  invalid/missing registry, malformed entries and schema errors preserve the old
  interactive DOM. Validation does not initialize the candidate application.

Build logs and Playwright artifacts use
`/private/tmp/jx-class-checkpoint-hot-integration-`, including `build.log`
(the obsolete assertions), `build-green.log`, `runtime-results`,
`plugin-install.log`, `maven-bootstrap.log` and `maven-results`.
The Maven cache is private to this worktree; no shared snapshot coordinates were
installed. The plugin and current core were installed privately only after the
selected reactor passed.

The additional real-runtime drift check initially failed to start because a
plugin-only install omitted the current core JAR from the private cache. Its
owned source clone therefore compiled against an earlier core without the View
construction SPI. This setup failure is separate from the runtime greens above.
After installing the already-tested current core privately, both focused workflow
checks passed in **28.4 seconds** on `b943a84`. Maven/javac/TeaVM compiled the real
runtime with version 4 changed to 3 in an owned fixture source copy. The active
version-4 page rejected it before capture/dispose, retained its DOM and remained
interactive. A genuinely main-only module then failed bundling without publishing
new assets or touching that root. Corrected saves restored the current state and
continued incrementing. Artifacts are in `drift-green-results`; the earlier setup
failure is retained separately in `drift-results`. Both historical error assertions
now correctly expect `active 4, candidate 3`.

## Remaining work

The hidden native proof continues to reject Profiler plus live-instance state as
a safe general own-commit witness. Hidden class preservation remains unimplemented;
no discarded candidate is promoted by a descendant commit. Complete incoming-owner
coverage, automatic registry discovery/generated neutral entrypoints, arbitrary
codec qualification and a general initialization-safety boundary remain open.

No conformance or interaction golden was changed. No combined full conformance,
new mutation campaign, push gate, Verify or publication is claimed here. Existing
slice-specific RED/GREEN and mutation histories remain separate evidence.
