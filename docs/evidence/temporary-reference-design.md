# R-30 temporary references: exact request ownership

`ReactTemporaryReferences<T>` implements one bounded browser-owned exchange
through actual React Flight. T remains in its Java generation; the server can
forward opaque placeholders but cannot invoke the original values. This is a
read-only forwarding proof. R-30 and authenticated action-host integration remain
partial.

## Native contract and typed ownership

Two native Node controls execute encodeReply → decodeReply → Flight rendering →
createFromReadableStream. A callback returns with its original identity. An empty
receiving set produces undefined; a different populated set can resolve that
other request's callback because native IDs are request-local. Passing the React
option alone does not establish isolation. The pinned createFromNodeStream entry
does not forward this option.

The Java owner privately retains its native set and exact registered values.
Typed Reference handles contain no T. Encode is single-use; receive accepts one
native Response. Exact owner/schema headers are checked before decoder creation;
the root repeats those fields, and each returned token must match a registered
identity. Correlation IDs grant no server authority.

Capacity is 1–32 values, deadline 1–10,000 ms, and each request/response payload at
most 64 KiB. Schema IDs match `[a-z][a-z0-9.-]{0,127}`. Oversized registration
lists reject before element reads or copying. Incoming bytes are checked before
enqueueing into Flight; this is not a general hard network/allocation budget.
Construction and transport occur outside rendering.

The decoded-root observer reports validated owner/schema/layout only, exposes no
T and does not imply completion. Values resolve only after both root validation
and full EOF. Success, failure, deadline and close clear retained ownership.
Cancelled readers release their lock without awaiting an underlying cancellation
promise. An observer's original Java exception remains the rejection cause.

## Executable proof

[TemporaryPanel.jx](../../tests/rsc-proof/client/src/main/jx/jx/fixture/rsc/client/TemporaryPanel.jx)
is ordinary Java application logic. [TemporaryTransport](../../tests/rsc-proof/client/src/main/java/jx/fixture/rsc/client/TemporaryTransport.java)
is the framework-native fetch adapter. A separate native React control uses the
same real read-only host, independently of the Java registry.

Four differential Chrome scenarios prove:

- Concurrent owners, reverse-order completion, exact callback identity and no
  invocation after decoded root while EOF remains held.
- Another live request's actual proxies, unknown placeholders, byte/deadline
  limits, foreign handles and oversized registration all reject; the other
  request stays usable.
- Disposal before decoding and after decoding/before EOF, replacement,
  unmount/remount, late-output rejection and actual reader-lock release.
- A throwing decoded observer preserves its exact exception, closes the unfinished
  stream, invokes no callbacks and allows a fresh request.

A real HTTP regression holds the POST body, releases early, completes the body,
then releases successfully. The early response is 409 without consuming the
operation. Before the ready guard it was 400 and left the request permanently
marked rendered.

Qualification exposed three further defects: TeaVM's async JSBody fallback
omitted the imported namespace; cancelled readers retained their lock; importing
the browser-only package broke Node SSR on module load. The bridge now supplies
the namespace through a simple compiled getter, releases the reader, and selects
the public conditional `/client` export for both environments.

## Qualification status

Source `deb9f5e` follows native oracle `6203bd4` (equivalent to `e179664`).
Final local qualification on 26 November 2026:

- 181 JVM tests (85 core, 4 React, 66 compiler, 26 Maven) and independent TeaVM
  entries passed; the final package took 34.923 seconds.
- Slow-body HTTP failed with 400, then passed with 409 and a subsequent successful
  real Flight response.
- Four native/JX reader regressions failed, then all eight temporary-reference
  Chrome checks passed in 3.8 seconds.
- The final integrated command passed all 65 Node checks (26 normal React and 39
  server-conditioned) and all 42 Chrome checks in 31.9 seconds, including the eight
  new differential ownership checks. Both Node SSR and browser imports are real.
- Structural checks pass: 67 documents, 337 links, 78 capability rows and the
  inherited 16-step gate definition. These are metadata checks, not a push gate.
  Full main integration, mutation, push gate and Verify remain pending.

No feature-pair credit or accepted non-applicability is added. Generated action
contracts, authenticated mutation-host integration, arbitrary object/collection
graphs, cross-generation checkpoints, production transport/rolling ABI and broader
retention qualification remain open. Browser evidence is Chrome only.

React's [Server Function argument documentation](https://react.dev/reference/rsc/use-server#serializable-parameters-and-return-values)
does not advertise arbitrary client callbacks as ordinary serialized arguments.
Temporary references provide opaque forwarding, not server invocation permission.
Framework APIs retain React's [version-pinning requirement](https://react.dev/reference/rsc/server-components).
