# Typed Date/Instant Flight boundary (local qualification)

The native proof passes: actual Flight preserves Date milliseconds at epoch,
negative one millisecond and both native Date range boundaries. A DateSlot maps
that wire type to immutable Java `Instant`, with exact millisecond precision and
the native ±8,640,000,000,000,000 millisecond range. Non-null inputs outside that
range or carrying finer precision fail explicitly; no nanoseconds are rounded.

Native brand/validity checks precede the Java data codec. Weak per-generation
adaptation preserves the same Java Instant identity for repeated decoding of the
same Date; mutation of an already adapted native Date is rejected. This is an
immutable Java value contract, not a mutable JavaScript Date facade or automatic
support for arbitrary Java time classes.

The contract is owned by the shared
[`DateProps`](../../tests/rsc-proof/contract/src/main/java/jx/fixture/rsc/DateProps.java)
JAR; the independently compiled server constructs an `Instant` in ordinary Java,
and [`DateViewer.jx`](../../tests/rsc-proof/client/src/main/jx/jx/fixture/rsc/client/DateViewer.jx)
receives it after actual Flight transport. The native React control constructs a
native `Date` with the same epoch milliseconds. A host rerender clones the public
React element to exercise repeated adapter decoding, followed by a local hook
update. Both retain the actual DOM node and unchanged receiving value identity.

On 2026-11-26, source `86ef8d7` passed:

- `./mvnw -B -ntp -Dmaven.repo.local=.cache/maven-repository -pl tests/rsc-proof/client,tests/rsc-proof/server -am package`: **178 JVM tests** (84 core, 2 React, 66 compiler, 26 Maven plugin) and the independent TeaVM server/browser builds, **40.845 s**.
- `npm run test:rsc`: **58 Node tests** (23 normal React, 35 server-conditioned) and **30 Chrome tests**, **16.2 s** for Chrome. This adds four Node checks and eight native/JX browser checks to the previously qualified File factory slice.
- Invalid native Date values, prototype fakes and proxies, mismatched slot metadata and accessor fields fail before an intentionally invalid Java label decoder. An own `getTime` getter is never invoked. Sender nanoseconds, range overflow, epoch-millisecond overflow and null are rejected rather than rounded or fabricated.

The native-only transport proof uses public `renderToPipeableStream` and
`createFromReadableStream`. React documents Date among serializable client props
in [its client-boundary reference](https://react.dev/reference/rsc/use-client#serializable-types-returned-by-server-components);
the range and millisecond representation follow
[ECMAScript time values](https://tc39.es/ecma262/multipage/numbers-and-dates.html#sec-time-values-and-time-range).
Local logs are `/private/tmp/jx-flight-date-build.log` and
`/private/tmp/jx-flight-date-rsc-results.log`.

R-30 stays **partial**. `Instant` is a Java value type: distinct native Date objects
with equal milliseconds are not guaranteed distinct Java identities, and mutation
is deliberately rejected instead of exposing native Date setters. A separate
identity-bearing mutable Date contract remains open; this slice does not establish
that behavior or arbitrary Java time-class support. Temporary-reference ownership,
other native values, rolling ABI and broader deployment remain open. No feature
or interaction-pair credit, accepted exclusion, mutation result, integration gate
or Verify result is inferred from these local tests.

The follow-up [DateValue handle slice](flight-date-handles.md) locally qualifies
that separate native identity/mutation boundary while retaining this immutable
Instant API. Its declared invalid envelope is an explicit transport extension;
the native oracle does not preserve raw Invalid Date.
