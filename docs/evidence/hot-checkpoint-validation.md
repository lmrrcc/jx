# Atomic checkpoint validation

R-28-04b8, source `0df8059`, follows the protocol-6 exported-owner repair. It
keeps the version-1 checkpoint representation and accepts valid older snapshots
without a `classes` field. Publication/gates and broader hot-state qualification
remain pending.

## Reproduced contract violation

The runtime validated class records, array counts and total byte size, but then
cleared its incoming registries before validating functional frames and stores.
The fixture-only commit `ce4aba7` fails on 23 malformed cases. Twenty-two are
silently accepted; a null store throws after the component registry has already
changed. All 23 change pending state or readiness despite being invalid.

The input cases cover invalid/missing/oversized component paths, signatures and
hook arrays; null hooks; incorrect hook kinds, schemas and payloads; duplicate
component paths; a class/component path collision; and invalid or duplicate store
identities, signatures, schemas and payloads. Before each probe the test records
valid pending data and the current readiness promise. Rejecting an input must
preserve both. The actual old DOM and controls remain usable, and a later valid
replacement restores their latest values in an independent TeaVM generation.

## Change

Validation of every class, functional frame, hook and store completes before any
registry is cleared or populated, the class-restoration phase changes, or a new
readiness promise is installed. One path set rejects duplicates across both
component kinds. Store IDs have a separate uniqueness set. Hooks enforce the
captured schema/payload relationship: an unsupported slot has an empty schema and
null payload; an encoded slot has a nonempty schema and a bounded string payload.
Empty string payloads remain valid for codecs that use them.

Bounds agree with the existing producers: 4,096 combined components, 128 stores,
256 hooks per frame, 32,768-character functional paths, 1,024-character codec and
store identifiers, 1 MiB UTF-16 payload strings and 8 MiB serialized UTF-8 total.
The component signature keeps the existing total-envelope bound; this change does
not impose a smaller new limit on the public descriptor's fingerprint.

This is structural validation of copied checkpoint data. It is not a sandbox
against arbitrary JavaScript getters or `toJSON`, and it cannot validate a future
application codec's semantics before that codec exists. The class preflight
contract and deliberate incompatible-state reset policy are unchanged.

## Executed checks — 26 November 2026

- The focused regression fails against unchanged production `98cd3fa`, using its
  previously built identical runtime bundle. No production edit establishes the
  failure.
- The corrected reactor passes **126 JVM tests** and TeaVM compilation in
  **6.717 seconds**.
- The same browser scenario passes all **23 negative probes**, the preserved DOM
  checks and the valid next-generation restore: **1 test, 1.2 seconds**.
- The complete runtime suite passes **82 checks in 39.3 seconds**. These include
  class preflight, nullable/sparse/Pure state, prior schema changes, exported
  owners, retained views, interop and ordinary runtime behavior.
- Independent source review found no additional blocking defect in this slice.

```sh
./mvnw -B -ntp -Dmaven.repo.local=.cache/maven-repository -pl tests/runtime-browser -am package
npm run build:runtime
env RUNTIME_PORT=59191 node_modules/.bin/playwright test -c tests/runtime-browser/playwright.config.js --workers=1
```

Logs and browser artifacts use `/private/tmp/jx-hot-validation-`. No new
conformance/pair coverage, mutation result, real-Maven drift rerun or Verify result
is claimed here; the preceding slice's actual drift test remains its own evidence.
