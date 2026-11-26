# Candidate class checkpoint preflight

R-28-04b3 bounded vertical, based on `ba77b43`. Implementation and execution are
pending. Hidden commit support remains a separate open task.

## Contract before implementation

A candidate declares a typed immutable registry of checkpointed class descriptors.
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

## Execution

Pending. No preflight support or integration gate is claimed yet.
