# Candidate class checkpoint preflight

R-28-04b3 bounded vertical, based on `ba77b43`, implemented locally in `a3c1539`.
Integration and publication remain pending. Hidden commit support is separate.

## Contract before implementation

A candidate declares a typed immutable registry of checkpointed class descriptors.
These must be the same declared descriptor instances used by the candidate app;
the registry does not automatically establish coverage of dynamic rendering.
Before disposing the old root, the actual development loader validates every
captured class payload using that candidate generation's codec and exact state
schema. Missing registry, unknown or ambiguous signature/schema, oversized input,
throwing decoder and invalid decoded state reject the update while preserving the
old live DOM, state and event handlers. A candidate with no captured class state
does not require this export. No decoded Java object crosses a generation.

The registry uses the existing checkpoint signature and codec schema as its
explicit identity; a changed/removed signature is conservatively rejected by this
slice rather than silently reset. Registry construction does not instantiate
components. Decode is pure and deterministic by the existing StateCodec contract;
normal restoration decodes again in the same candidate runtime. This preflight
does not establish incoming owner presence, arbitrary application startup success,
or hidden/discarded commit safety.

The application exports `JxClassCheckpoints.validate` and uses a neutral TeaVM
entrypoint with no application static initializer. TeaVM's exported-method
wrappers initialize the configured entry class; putting an export on another
class alone does not isolate application initialization. The compiling consumer
therefore separates entrypoint, registry/descriptor/codec declarations, and the
application's main/DOM initialization. The proof must show no candidate main,
application initializer or DOM mutation during successful and rejected preflight.
This is an explicit authoring contract, not an isolation guarantee for arbitrary
user initializers or codecs. Compiler discovery/generated entrypoints remain a
separate integration task.

## Acceptance

- JVM registry contracts: unique schema identity, exact nullable/Presence state
  validation, bounds, explicit failures and no component factory invocation.
- Actual old/new TeaVM generations and native React through the existing dev
  loader: rejected candidate preserves the old node and can still update it;
  corrected candidate restores its latest state and continues interacting.
- Nullable aggregate and absent/undefined/present-null/value remain distinct.
- Missing registry and malformed/unknown class entries fail before dispose.
- Existing functional-only updates retain their current entrypoint contract.

## Explicit consumer

Declare the candidate registry separately from the class that starts the app:

```java
@JSClass(name = "JxClassCheckpoints")
public final class CandidateRegistry {
    private static final ClassCheckpointRegistry REGISTRY =
        new ClassCheckpointRegistry(List.of(CounterTypes.TYPE));

    @JSExport
    public static void validate(JSObject checkpoint) {
        ClassCheckpointPreflight.validate(REGISTRY, checkpoint);
    }
}

@JSExportClasses(CandidateRegistry.class)
public final class BrowserEntry {
    public static void main(String[] arguments) {
        Application.main(arguments);
    }
}
```

Configure TeaVM's `mainClass` as the neutral `BrowserEntry`. Its class initializer
must not initialize `Application`; the descriptor/codec declarations must also be
pure. The browser Maven goal discovers the optional `JxClassCheckpoints` export
and passes it through the development bundle to the loader. Export discovery does
not invoke the validator or an accessor-valued `validate` property. Initial
startup and functional-only checkpoints need no class registry. This explicit
setup is demonstrated by `RuntimeEntry`, `CheckpointCandidateRegistry`,
`CheckpointCandidateTypes`, and `CheckpointCandidateApplication`.

The loader retains its existing failed-update recovery. A preflight failure does
not set the teardown-started flag, so a later update captures the still-live
application's latest state. It requires synchronous validation, and rejects a
missing registry for non-empty captured class state. Unknown/changed class
identities require a deliberate fresh-page reset in this bounded slice; they are
not silently accepted as compatible.

## Execution

26 November 2026:

| Check | Actual result |
| --- | --- |
| Existing loader, new compiled candidate regression | 3 failures: throwing/invalid candidate removed the old DOM; missing registry was accepted |
| Final reactor package including Maven plugin and real TeaVM | 190 JVM checks pass: 92 core, 17 React, 7 Elm, 59 compiler, 15 Maven; 15.444 s |
| New ESM runtime cases | 5 pass in 3.5 s: four Chrome scenarios plus one pure export-discovery contract |
| Remaining runtime cases after neutral-entry change | 47 Chrome checks pass in 10.1 s |
| Actual browser Maven goal, shared vendor and independent generated IIFE generations | Same five checks pass in 3.1 s |

The six new JVM contracts exercise registry ownership, exact identity, capacities,
UTF-16 payload bounds, strict and nullable/Presence schemas, unchanged exception
identity, recovery, and no component construction/encoding. The browser controls
prove old node identity and interaction after rejected decode, corrected runtime
restoration of the latest state, distinct null/Absent/Undefined/PresentNull/value,
and successful/malformed preflight without candidate main/application initializer
or any observed DOM mutation. The candidate constructor's value 41 cannot mask a
null restoration. Unknown signature/schema, duplicate path, malformed payload,
oversized payload and missing export are explicit failures.

The local plugin was installed into this worktree's private Maven repository
after its tests passed, with tests skipped only for the packaging/install repeat.
No shared SNAPSHOT coordinates were overwritten. Reproduce the optional generated
bootstrap transport after building and installing that plugin locally:

```sh
./mvnw -B -ntp -Dmaven.repo.local="$PWD/.cache/maven-repository" \
  -f tests/runtime-browser/pom.xml \
  dev.jx:jx-maven-plugin:0.1.0-SNAPSHOT:browser -Djx.hotReload=true \
  -Djx.browserDirectory="$PWD/tests/runtime-browser/target/preflight-maven-site" \
  -Djx.browserMetadataDirectory="$PWD/tests/runtime-browser/target/preflight-maven-metadata"
PREFLIGHT_MAVEN=1 RUNTIME_PORT=59192 node_modules/.bin/playwright test \
  -c tests/runtime-browser/playwright.config.js \
  tests/runtime-browser/tests/class-checkpoint-preflight.spec.js
```

Normal `npm run test:runtime` exercises the ESM transport; the extra Maven
transport is a separately executed qualification, not an added CI step. Local
logs use `/private/tmp/jx-class-checkpoint-preflight-` with `red-build.log`,
`red-results`, `final-build.log`, `final-results`, `runtime-results`,
`maven-bootstrap.log`, and `maven-results` suffixes.

Independent source review found no concrete defect in the declared boundary;
metadata/link checks, baseline ledger structure, gate-step alignment and diff
whitespace checks passed. These checks do not replace the pending publication gate.

No full conformance matrix, mutation campaign, push gate or Verify ran for this
standalone slice. The loader-preflight-bypass mutation was subsequently executed
on the later integrated source as recorded below. The
subsequent [protocol-4 integration](class-checkpoint-hot-integration.md) preserves
the root-binding checks and passes 208 JVM tests, all 71 runtime checks and the
five checks against an actual Maven-generated hot bootstrap. The original
standalone version-2 evidence above is retained separately. Compiler registry discovery/generated neutral
entrypoints, incoming owner presence, hidden/discarded work and arbitrary
initializer/codec safety remain separate open requirements.

## Focused loader mutation on the later integrated source

On `89e71df`, **126 JVM checks** and actual TeaVM compilation passed in 5.588 s,
followed by all five preflight and five Pure checkpoint checks in Chrome (3.9 s).
The `loader-preflight-bypass` mutation changes the non-empty-class branch in
`jx-dev-client.js` to `if (false && checkpoint.classes.length)`. The actual loader
is loaded by the unchanged test harness; no simulated replacement algorithm is
used.

The mutation was **killed**, with three failures and two passes in 14.1 s.
Throwing and invalid candidate decoders lost the old live DOM, while a missing
registry was incorrectly accepted. Direct registry validation and export
discovery remained green. Restoring the loader returned the combined selection
to **10 passes in 3.4 s**. Source and compiled TeaVM/browser output were restored
before releasing the exclusive mutation window.

This closes the prepared focused mutation, not the full conformance, incoming
ownership, hidden/discarded state, release gate or Verify requirements. The
preflight test used the ESM transport; the earlier actual Maven bootstrap proof
remains separate. No pair or historical conformance mutation credit is added.
The simultaneous Pure qualification has its own [complete record](pure-class-checkpoint.md#mutation-qualification-after-retained-view-integration),
including an older target that survived after its path was superseded.

Logs use `/private/tmp/jx-checkpoint-mutants-` with `baseline-build.log`,
`initial.log`, `preflight.log`, `restored-build.log`, and `baseline.log` (restored).
