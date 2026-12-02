# R-30-04c2b3: typed Promise props through Flight

This slice extends the existing shared native-props contract with a declared
`PromiseSlot<P,T>`. It does not complete R-30 or its broader transport/deployment
work. Source `d2ea9ff` is locally qualified on 26 November 2026. Full-stack
integration, scoped mutation, push gate and Verify remain pending.

## Contract and ownership

The shared `DeferredProps` JAR declares one stable slot, its result `WireCodec`
and the data projection. Generated Java companions bind/export the same contract
in independent server and browser TeaVM builds. The ordinary application and
result codec are Java; the host and native React reference are framework fixtures.

React documents [Promise values across the client boundary](https://react.dev/reference/rsc/use-client)
and [stable Promise identity for use](https://react.dev/reference/react/use).
The sender converts the Java promise into a native promise of bounded codec
strings. The receiving adapter reconstructs a Java `Promise<T>` without waiting
for settlement. The `.jx` child calls `Hooks.use` inside its authored Suspense and
error boundary. No producer is started by the codec or render adapter.

Each runtime uses a weak cache keyed by the exact schema-owned slot and source
promise identity. A second decode of the same Flight promise returns the same
Java promise; an unrelated request/slot does not share the decoded value. The
native thenable cache already used by `Hooks.use` then preserves React identity.
These handles belong to one TeaVM generation and are not checkpoint values.

The promise handle is non-null. A resolved Java null requires an explicit codec
representation, distinct from an empty string. Each encoded result is a non-null
string of at most 65,536 UTF-16 code units. Schema drift and bounds are checked
before result decoding, including when settlement occurs after props creation.
Codec errors/rejections propagate into React rather than producing fallback data.

The slot metadata has kind `PROMISE`, an output schema, and empty function ID/input
fields. Envelope/layout validation precedes the data decoder. Native Flight
promises must have a data-method `then` within a bounded prototype walk; accessor
thenables are rejected without invoking the getter. This is not a general object
graph or arbitrary JavaScript thenable adapter. The extra sealed slot and enum
variant require consumers with exhaustive switches to handle the new variant;
older native adapters reject the unfamiliar layout. This remains a pinned-build
protocol, with no rolling-version compatibility claim.

## Executed evidence

- Reactor package: 76 core, 2 React, 66 compiler and 26 Maven plugin tests passed
  (170 total), including three new Promise-slot JVM contracts. Both TeaVM entries
  compiled in the final 30.408-second run, without installing shared coordinates.
  Log: `/private/tmp/jx-flight-promise-native-string-build.log`.
- Normal React Node: 14 tests passed, including two new differential Promise tests
  against the generated Java export and native React. They observe the real SSR
  shell before settlement, then success/null/rejection; malformed metadata and
  accessor fields fail before data decoding, while invalid settled values reach
  SSR `onError` exactly once.
- Production Flight: two new Node tests pass against real production React. They
  transport only native codec strings, including explicit null representation;
  rejected results expose the original private failure to the server callback
  while transmitting only the chosen digest, without its message/source paths.
- Complete `npm run test:rsc`: 44 Node tests (14 normal React and 30 server-mode)
  plus 10 Chrome checks pass. Six browser checks cover the new reference/JX
  Promise scenarios; four preserve the earlier Flight/browser-host regressions.
  The browser portion took 7.1 seconds. This is not the full conformance matrix.

The first actual browser run passed all three native React Promise scenarios but
failed all three JX scenarios after settlement. A focused production Flight test
then reproduced its plain-object rejection: the ordinary Java thenable preserved
the codec's TeaVM `String` object. The sender now converts that result explicitly
with `Interop.text` before exposing it to native Flight. The generic Java promise
adapter retains its existing Java identity semantics. Both the production Node
regression and all three JX browser failures pass after that correction.

The browser regression forces the generated native-props adapter to decode the
same Flight promise again by cloning its actual returned element. A local child
state update alone would not prove this boundary. It also checks real retained
DOM identity, nullable/rejected outcomes and two simultaneous requests with the
same label whose controlled results arrive in reverse order. Its loopback-only
control gate is fixture-owned, token-scoped and removed on stream termination;
the existing stream byte, deadline and concurrency bounds remain enforced.

Reproduce after packaging the two RSC modules:

```sh
./mvnw -B -ntp -Dmaven.repo.local=.cache/maven-repository \
  -pl tests/rsc-proof/client,tests/rsc-proof/server -am package
npm run test:rsc
```

## Remaining R-30 inventory

The earlier data/child/function/form slots and this Promise result codec cover
specific exercised contracts. File/Blob props, temporary references, arbitrary
graphs, general suspended-stream cancellation, transport budgets beyond each
host's explicit bounds, rolling deployment ABI and production application
integration remain separate work. Aborting Flight does not automatically cancel
an arbitrary Java promise producer or detach every pending observer.

Server cache invalidation/router ownership is also separate: the existing
[cache refresh audit](cache-refresh-boundary.md) shows that client renderer cache
refresh alone does not start a Flight request or invalidate a server cache.
Request-context/cache proofs do not close that integration. No new feature-pair
credit or global conformance-count change is awarded for this slice.
