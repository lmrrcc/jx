# Typed native drag effects

R-31 option-level source `6acd0e9`, based on event-file source `3b7957c`,
26 November 2026. Focused qualification passed; publication remains pending.
The Java consumer is `DragEffects.jx`; the independent React consumer and shared
spec are `reference/cases/drag-effects.jsx` and `specs/drag-effects.spec.js`.
This adds drag feedback/allowed-operation properties, not a complete
`DataTransfer` object model.

## Contract

`Event.DropEffect` exposes `NONE`, `COPY`, `LINK`, `MOVE` and `UNKNOWN`.
`Event.EffectAllowed` exposes the nine standard spellings through typed constants,
including combinations and `UNINITIALIZED`, plus `UNKNOWN`. `keyword()` returns
the exact case-sensitive native spelling and rejects `UNKNOWN`.
`fromNative(null)` returns null; an unrecognized non-null value returns `UNKNOWN`.
Thus absent transfer, native `none`, initial `uninitialized`, and an unknown value
are distinct. Unknown-value decoding is a JVM contract test, not an observed
future browser feature.

`dropEffect()` / `effectAllowed()` read the actual drag transfer in the handler.
An event without `dataTransfer` returns null, including a clipboard event with a
separate `clipboardData`. `setDropEffect` / `setEffectAllowed` reject null with
`NullPointerException` and `UNKNOWN` with `IllegalArgumentException` before native
access. A valid value on an unrelated event throws `IllegalStateException`.
Existing adapters compile unchanged and the four default methods explicitly
throw `UnsupportedOperationException`; they do not claim a supported empty store.

The React adapter calls native `DataTransfer` accessors. It does not cache an
event, create a replacement store, emulate a write, alter permissions or change
native errors into successful values. Browser access rules remain authoritative.
The [HTML drag-and-drop standard](https://html.spec.whatwg.org/multipage/dnd.html#the-datatransfer-interface)
defines the property values and permits `effectAllowed` writes only in read/write
mode; `dropEffect` selection also depends on the allowed operation and event
cancellation. The separate
[drag data store modes](https://html.spec.whatwg.org/multipage/dnd.html#the-drag-data-store)
explain why dragover data is protected and drop data is readable. This API must
be used synchronously during the handler, like the rest of `Event`.

## Native oracle and differential consumer

The first test ran only the native React consumer before the Java implementation:
**1/1 passed in 2.6 seconds**. Playwright `dragTo` produces physical mouse events
and browser-created `DragEvent`s. The spec independently observes `isTrusted`
for start/over/drop/end; it does not dispatch a fabricated drag store or set a
predicted effect on the test's behalf. The initial too-narrow title filter
selected no tests; it was corrected before this execution and earns no credit.

The fixture demonstrates:

- All nine allowed-operation values and four feedback values can be assigned and
  read back during dragstart; the native initial state is uninitialized/none.
- A copy/move drag selects move, cancels dragover/drop, reads the actual payload at
  drop and finishes with move. Writes to effectAllowed during dragover and drop
  remain unchanged; dragover cannot read the protected payload.
- Requesting move when only copy is allowed prevents drop and ends with none.
- Failing to cancel dragover prevents drop even when the requested effect is
  allowed; cancelling dragstart prevents all later drag phases.
- Ordinary clicks and clipboard events have no drag effects. A clipboard's own
  native transfer properties remain unchanged.

The UI retains only one string per phase, replacing repeated dragover observations;
the test's trust/call-count maps also have a fixed set of keys. No growing event
log or native event is retained. All observed values come from real browser reads.
The final guard probe wraps only the public property setters to count calls and
delegates every call to the original intrinsic. Java additionally tries four
invalid typed inputs and checks their precise exceptions; the same 5 drop-effect
and 10 allowed-effect writes as native React prove no invalid call reached the
native setter. This Java validation is intentionally distinct from JavaScript's
native handling of arbitrary strings.

## Qualification

The initial selected reactor passes **213 JVM tests** plus real TeaVM compilation
in **42.348 seconds**, followed by **24/24 Chrome checks in 27.0 seconds**. This
earlier run predates the extra invalid-input and clipboard assertions above.

The final selected reactor passes **216 JVM tests** (107 core, 17 React,
73 compiler and 19 Maven plugin), plus real TeaVM compilation, in **1 minute
30 seconds**. It includes the three new value/legacy-adapter contracts.
The final shared browser run passes **24/24 in 51.8 seconds**: the new drag case,
existing transfer-events and event-files regressions in all eight React/JX projects,
including the final invalid-input and clipboard assertions. Development/StrictMode
client, hydration and lazy mode run the actual interactive journey; static mode
compares initial server HTML only. Durations are check execution times under
concurrent build load, not application or development-loop latency measurements.
`CheckBaseline`, `CheckAgentSetup` and `git diff --check` also pass; the first two
check evidence/instruction structure, not additional runtime behavior.

Commands from the repository root:

```sh
./mvnw -B -ntp -Dmaven.repo.local=.cache/maven-repository \
  -pl tests/conformance -am package -l /private/tmp/jx-drag-effects-package-final.log
npm run build:bench
npm run build:bench-server
npm run build:bench-lazy
BENCH_PORT=59194 npx playwright test -c tests/conformance/playwright.config.js \
  -g 'drag-effects:|transfer-events:|event-files:' --workers=1
```

No complete conformance matrix, mutation campaign, publication gate or CI Verify
has run for this slice. The complete result tables and interaction pair counts
are unchanged. Qualification is Chrome on the current platform; modifier-key
negotiation across operating systems, cross-window/external-application drags,
touch/keyboard drag initiation, visual cursor feedback, custom drag images, transfer-item mutation,
clipboard permissions and other engines remain separate. Drag payloads remain
untrusted application input; this is not server authorization or upload handling.
