# Atomic functional checkpoint validation

Date: 26 November 2026. Base: published `main` at `248293a`.
Fixture commits: `58ac16f`, `c6ba561`; implementation: `322b903`.
Status: focused local qualification; full Verify and publication pending.

Integration update, 2 December 2026: the shared validator is retained alongside
the newer root ownership, typed class preflight and retained-view guards. The
original path-length reproduction below is historical: the combined runtime
rejects oversized binding identities earlier, during rendering. The current
browser fixture therefore exercises the real hook-capacity boundary: 256 hooks
capture and restore across independent TeaVM generations; 257 reject during
rendering with `JX hot hook capacity exceeded`. The 23 malformed-envelope cases
still prove rejection without changing pending data or readiness. These three
focused cases pass on the combined source in 6.8 seconds; PR99 subsequently accepts
all 92 runtime tests, the complete 25-step gate and both Verify runs. This does not
claim that an oversized identity reaches the capture stage in the current runtime.

This fixes the existing Maven development loop's functional hook/store checkpoint
boundary. It does not implement the persistent compiler or claim an HR milestone.
Advanced class preservation remains the optional extension scheduled after ST/HR;
the class APIs and checks already present on this base are preserved.

## Reproduction before the fix

The fixture-only `58ac16f` reuses the 23 malformed-checkpoint cases first explored
in the separate `0df8059` branch, against unchanged published production. It
captures real hook and Elm-store state, seeds valid incoming data, and then submits
each malformed snapshot. All 23 cases changed incoming data or readiness: 22 were
accepted, while the null-store case threw after partial mutation. This failed
the shared assertion that rejection must leave pending ownership and the exact
readiness promise unchanged.

Adding restore validation alone would introduce a second failure: public
`ComponentType` names can produce owner paths longer than the proposed restore
limit. The fixture-only `c6ba561` supplies a real Java descriptor name yielding an
actual 32,768- or 32,769-code-unit path. The first passes; the second was wrongly
captured. This was a separate RED result, one pass and one failure. It does not
rewrite a runtime registry to manufacture the path.

## Contract

Capture and restore now share one validator for the serialized JSON envelope.
Restore validates every component, hook, store and existing class entry before
clearing any incoming map, changing class restore state or replacing readiness.
Capture validates its final result outside the existing codec-reset catches,
before the loader can dispose the old application.

The functional limits are:

| Value | Bound or rule |
| --- | --- |
| Whole serialized checkpoint | Eight MiB in UTF-8 |
| Functional and class entries combined | 4,096 |
| Functional owner path | Nonempty, at most 32,768 UTF-16 code units; unique across component kinds |
| Functional signature | Nonempty, within the envelope; no new short signature restriction |
| Hook count and kind | At most 256 per frame; nonempty kind at most 64 code units |
| Hook schema | At most 1,024 code units; empty only with a null payload |
| Encoded hook/store state | String at most 1,048,576 code units; an empty string is valid codec output |
| Stores | At most 128; unique nonempty ID and nonempty signature/schema, each at most 1,024 code units |

The empty-schema/null-payload representation of unsupported hooks remains valid.
Existing notices and intentional reset behavior for missing component signatures,
unsupported codecs and changed signatures/schemas remain. Runtime protocol 2,
portable JSON version 1, the optional `classes` section and the published class
validation bounds are unchanged. No advanced class protocol or preflight code is
imported from the older branch.

This validates JSON structure and ownership keys, not a future generation's codec
implementation. JSON serialization is not a sandbox against JavaScript getters,
`toJSON` methods or arbitrary codec side effects. Candidate startup/decoder
failure and the existing recovery behavior remain distinct from structural
validation before teardown.

## Evidence

The new browser file is
[`hot-checkpoint-validation.spec.js`](../../tests/runtime-browser/tests/hot-checkpoint-validation.spec.js).
Its three passing cases prove:

- All 23 malformed snapshots reject without replacing pending functional/store/
  class data or readiness. The exact old counter DOM node remains and its handler
  still updates state. A subsequent valid snapshot restores hook and Elm state in
  an independently imported TeaVM generation.
- The real 32,768-code-unit owner path captures and restores successfully. The
  serialized version-1 snapshot omits the optional class section, and new-generation
  handlers still work.
- The real 32,769-code-unit owner path rejects during capture. Registry identities,
  readiness, the old DOM node and its working counter/store remain intact.

Executed on this branch:

| Check | Actual result |
| --- | --- |
| Unchanged-production package | 104 JVM checks and TeaVM pass, 13.177 s |
| Original malformed-payload browser regression | RED: all 23 rejection/atomicity witnesses fail |
| Fixture-only path-boundary package | 104 JVM checks and TeaVM pass, 5.102 s |
| Unchanged-production path-boundary browser cases | RED: 1 passed / 1 failed, 1.5 s |
| Final package | 104 JVM checks and TeaVM pass, 4.877 s |
| New browser cases | 3 passed, 1.9 s |
| Existing `hot`, `hot-class`, `hot-class-presence` browser files | 29 passed, 11.8 s |

The 104 JVM checks comprise 84 core, 11 React, eight Elm and one browser-module
test. The existing class cases are regression coverage of the published base,
not new advanced-class qualification. Tests used Chrome, one worker and isolated
port 59194. No new conformance pair credit, full conformance run, mutation result,
push gate or CI result is claimed.

Reproduction commands from the repository root:

```sh
./mvnw -B -ntp -Dmaven.repo.local=.cache/maven-repository -pl tests/runtime-browser -am package
npm run build:runtime
env RUNTIME_PORT=59194 node_modules/.bin/playwright test -c tests/runtime-browser/playwright.config.js tests/runtime-browser/tests/hot-checkpoint-validation.spec.js --workers=1
env RUNTIME_PORT=59194 node_modules/.bin/playwright test -c tests/runtime-browser/playwright.config.js tests/runtime-browser/tests/hot.spec.js tests/runtime-browser/tests/hot-class.spec.js tests/runtime-browser/tests/hot-class-presence.spec.js --workers=1
```
