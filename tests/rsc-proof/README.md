# Java Server Components: Flight feasibility proof

The separate [Server Functions consumer](../../docs/evidence/server-functions.md)
adds typed client-submitted actions. Build it with the Maven reactor for
`tests/rsc-proof/server,tests/rsc-proof/client`, then run
`npm run test:server-functions`. Its production webpack host uses the explicit
fixture-only authentication key in its dedicated Playwright configuration and
defaults to loopback port 59185. The [postback extension](../../docs/evidence/server-form-postback.md)
adds native no-JavaScript POST, permalink, Node/Web Stream HTML and hydration of
the exact submission through a separate normal-React SSR worker. It is a bounded,
buffered fixed-tree proof. The original read-only Flight proof below remains separate.

`test:server-functions` now runs six Node checks, 54 production Chrome checks,
then 18 checks against
actual development React via `test:server-functions:strict`. The second target
verifies StrictMode effect reconnects without replaying native submissions; the
compiled proof assets are left in development mode. The mode applies consistently
to the client, Flight process, SSR worker and test decoder. Automatic path identity
and explicit permalinks both have observable hydration witnesses.

The [suspended-hydration replay proof](../../docs/evidence/server-form-progressive-replay.md)
adds four checks in each React build. Two client-action submissions wait behind
a public Suspense/use boundary, preserve their captured form fields, then invoke
the real typed server action in order. DOM identity survives and no mutation is
duplicated. Passing a Server Function directly retains native POST metadata and
has a distinct pre-hydration path; the proof does not claim it queues identically.

This fixture compiles `ServerPage.jx` and `Counter.jx` into **separate TeaVM
programs**. The server runs under Node's `react-server` condition. The official
`react-server-dom-webpack` renderer emits Flight; its browser decoder loads a
registered client chunk and actual React renders the Java counter. The shared
`CounterProps` record has one source definition, compiled into each runtime.
Only its explicitly encoded native fields cross Flight.

The framework entry point is `ReactServerComponents.element(View)`. It installs
the React hook adapter and returns an element for the host transport; it neither
renders eagerly nor starts an HTTP server. See the compiling Java consumer in
[`ServerEntry`](server/src/main/java/jx/fixture/rsc/server/ServerEntry.java).
Server components can suspend on `Hooks.use(Promise)` while React owns the
request's dispatcher. Client-only hooks and class components remain invalid.

Run from the repository root after `npm ci`:

```sh
./mvnw -B -ntp -Dmaven.repo.local=.cache/maven-repository -pl tests/rsc-proof/server,tests/rsc-proof/client -am package
npm run test:rsc
```

`test:rsc` builds the framework host and the official webpack client manifest,
runs 54 Node checks and twenty-two Chrome checks (eleven against ordinary React and
eleven against JX). The loopback browser host defaults to port **4873**; `RSC_PORT` can
override it. It does not accept remote function calls. A test-only POST gate
settles request-scoped promises using random control tokens, bounded inputs and
an exact same-origin check; it expires with the existing bounded Flight stream.

The [typed Promise slice](../../docs/evidence/flight-promise-props.md) adds a
shared `DeferredProps` contract with `PromiseSlot<P,T>` and an explicit result
codec. It exercises pending/success/null/rejection, repeated adapter decoding of
the same native promise, retained DOM and two concurrent requests. The generated
Java export also passes real normal-React SSR checks; two production Flight tests
verify native strings and server-only error diagnostics. It does not establish
arbitrary Promise/File/temporary-reference codecs or producer cancellation.

The [request-owned cancellation example](../../docs/evidence/flight-request-cancellation.md)
uses the existing public `cacheSignal` bridge. The host starts the controlled
read before rendering; its owner connects cleanup to React's lifetime and excludes
late results. Actual stream abort, browser abort, navigation-away, independent
requests and pre-render cleanup are exercised. This is an explicit composition,
not automatic cancellation of arbitrary producers or a production streaming host.

The [typed File slice](../../docs/evidence/flight-file-props.md) adds a shared
`FileSlot` with an explicit byte limit. Actual Flight carries the bytes as Blob;
the contract preserves filename/timestamp separately. Binary/empty files, stable
adapter identity, bounded fresh byte reads, malformed envelopes and sender bounds
are exercised. Receiver limits run after Flight allocation. Upload authority,
larger/streaming files remain separate. The
[Java-only factory](../../docs/evidence/java-file-factory.md) is exercised by the
same actual browser consumer: it creates bytes without native-object arguments,
mutates its source array and reads fresh copies. Its metadata follows native File
normalization and rejects inexact timestamp conversion.

The [Date/Instant slice](../../docs/evidence/flight-date-props.md) transports exact
millisecond Java instants through actual native Flight Date values. Epoch,
negative milliseconds and both Date range endpoints pass native/JX browser
comparisons. Sender precision/range, native brand, getter rejection and changed
payload rejection are exercised. Immutable `Instant` semantics do not qualify
native Date mutability or identity differences between equal-valued objects.

The follow-up [DateValue handle slice](../../docs/evidence/flight-date-handles.md)
qualifies those receiving identity/mutation semantics with a separate typed API.
Its native oracle records that raw Invalid Date becomes null and repeated sender
Date aliases decode separately. A declared date envelope recovers invalid values;
it does not claim raw Flight behavior that the oracle disproves. Valid/invalid
browser journeys, alias mutation and exact setter rejection are compared with
real native React.

The [temporary-reference owner](../../docs/evidence/temporary-reference-design.md)
keeps a private native set per Java exchange and resolves only its own registered
identities after EOF. Its independent native control and Java consumer exercise
overlap, wrong-set responses, deadlines, disposal, observer errors and reader-lock
cleanup through real HTTP/Flight. The slow-body Node regression proves an early
release cannot consume an undecoded request. This is a read-only forwarding proof;
the authenticated Server Function host remains a separate integration task.

The [BigInt/BigInteger slice](../../docs/evidence/flight-bigint-props.md) sends actual
native BigInt values from Java through Flight, with a shared magnitude bound.
Node comparisons cover zero, signed-long and 4096-bit endpoints; browser journeys
verify exact addition, equal-value hook bailouts, stable memo/dependency lifecycles
and the distinction between native BigInt and Number. Values are immutable;
native object identity and collection graphs remain separate contracts.

The [binary-value slice](../../docs/evidence/flight-binary-values.md) carries native
ArrayBuffer and Uint8Array values through shared typed slots. Java factories copy
input immediately, while received handles retain native object identity and expose
only their declared span. Real Flight/browser comparisons prove alias mutation,
distinct equal values, fresh copies and memo identity after repeated adaptation.
Node tests cover malformed layout/brands, detached backing, ceilings and resized
fixed-view failure/recovery. Pooled backing bytes are never exposed, and a span
ceiling is neither a wire budget nor a total retention quota.

The [additional binary kinds](../../docs/evidence/flight-binary-kinds.md) cover
DataView and the remaining declared typed arrays, including Float32/Float64 and
BigInt64/BigUint64. A 22-slot Java consumer and matching native React component
prove alias mutations and receiving identities across Flight. The native oracle
and Java sender/receiver tests preserve exact special float and 64-bit integer
bits, empty spans and offsets. Aligned factories reinterpret copied bytes;
malformed kinds/layouts and invalid spans reject before shared decoding.
Nullable native slots, typed element convenience APIs and collection graphs
remain open.

The default is below Linux's [default automatic client-port range](https://docs.kernel.org/networking/ip-sysctl.html#ip-variables)
(32768–60999). PR71 Verify attempt 1 completed all 28 Node checks but its browser
host could not bind the old default 59182 (`EADDRINUSE`); no browser assertion ran.
An automatic client-port collision is a plausible explanation, not an identified
owner of that failed CI socket. Port 4873 avoids that default range while keeping
explicit port overrides and normal bind failures visible. No existing server is
reused and no check is skipped or retried by the fixture.

The tests establish:

- Actual Flight bytes and a browser round trip; no substitution with HTML SSR.
- A separately loaded Java client counter that still updates offline.
- Two simultaneously suspended Java server renders completed in reverse order,
  with data isolated to each request. Gates, not elapsed delays, control completion.
- Rejected data and an unknown client reference produce Flight errors; abort
  closes a suspended stream and late data cannot append output.
- A generated, bounded manifest; malformed manifests and chunk paths fail closed.
- Browser chunks **and source maps** exclude the server application and its source.
  A positive control checks the server artifact really contains that application.
- Malformed HTTP requests are rejected and server files are not served as assets.
- Eight differential Node checks (four per side) exercise request-scoped cache
  values, failures, promises, recursive invocation, native key equality and cache
  lifetime notifications. Identical keys in concurrent requests produce distinct
  values; completion of one request does not end another request's scope.
- Twelve differential Node checks keep request cache values and native cache signals
  across `Async.await`, `Promise.map` and rejection recovery. They cover separate
  externally settled promises, one Java promise observed by two requests, and new
  request observers registered after that shared promise has already settled.
- An isolated Node child verifies that a throwing Java observer reports the original
  exception once, without starving sibling observers or the cached native thenable,
  changing their delivery order, or creating an unhandled rejection.

The original server smoke failed because `React` eagerly initialized a client
error-boundary class absent from server-conditioned React. The adapter now
initializes that class only when a boundary is composed. Ordinary client behavior
remains covered by the existing browser gate.

This is R-30-01 evidence, **not complete RSC support**. The two client references
and props codecs are fixture-owned; general manifest generation, directive-based
Java module separation, typed server functions, authorization, version-skew
behavior and production transport/error
redaction remain open. Development Flight can contain server diagnostic metadata;
do not deploy this proof as a production endpoint. These requests carry public
fixture values, so the isolation check is not authenticated G0 isolation evidence.

React's protocol integration is pinned to the exact runtime version. See
[ADR 0007](../../docs/decisions/0007-react-server-components.md) for the build
choice and remaining slices. These dedicated proof results are separate from
the differential capability ledger: they do not automatically mark its RSC rows
supported or add interaction-pair credit.

## Typed server cache

`ReactCache.cache` accepts Java `Supplier`, `Function` and `BiFunction` and returns
the corresponding typed function. The actual React cache owns values, failures,
promises and request expiry; JX does not maintain a process-wide result cache.
The compiling [CacheProbe](server/src/main/jx/jx/fixture/rsc/server/CacheProbe.jx)
demonstrates these contracts, including a recursive function and nested failure.
Null results are cached; callbacks preserve their original typed Java arguments.

Keys use native strings/characters, booleans and boxed primitive numbers. Other
objects, including records and arbitrary-precision numbers, use identity. Inexact
long keys fail before lookup. The pinned React 19.3.1 cache uses native Map semantics
for primitives: NaN matches itself, and positive/negative zero share an entry.
Its request table keys the source function: two wrappers of the **same function
instance** share that source's cache, while distinct functions do not. The initial
reference test exposed this distinction from the description in React's cache
documentation. These are tested runtime semantics, not a promise about future
React versions; dependency upgrades must rerun the differential checks.

`ReactCache.cacheSignal()` returns null outside server rendering, or a read-only
`CacheSignal`. `onAbort` returns an idempotent cleanup and notifies immediately
when the scope already ended. Completion, failure and abort are all tested, as is
removal of a pending listener. `nativeSignal()` exposes the original standard
AbortSignal to explicit host bindings. Ending a React cache does not automatically
cancel arbitrary Java promises or HTTP work: the owner must propagate that signal.
This API is not the still-pending G0 cancellation/useResource implementation.

The typed adapter currently supports zero, one or two arguments. A record key
uses identity, not automatic tuple/value equality. Java wrappers of a native
signal need not have Java reference identity. Production streaming,
GC/retention measurement and the
main capability-matrix RSC qualification remain separate checks.

## Async request ownership

The first paired `await`/`map` regression passed in ordinary React and failed in
JX: the Java promise queued each observer only when another job settled it, so
the observer inherited the resolver's request context. React's cache and cache
signal were consequently unavailable after the Java continuation resumed.

`AsyncRuntime.reaction` now captures a scheduling operation when the observer is
registered. The React adapter registers a native Promise reaction immediately,
then resolves that promise directly at settlement. This retains the host context
without adding another microtask before callback delivery. It does not read React
private dispatchers or introduce a process-global request map. Existing runtimes
can use the default `defer` implementation; subscriptions made before runtime
installation keep their deferred bootstrap behavior and have no host context to
capture at registration.

All twelve differential context checks now pass. The ten JVM Promise checks and
sixteen Chrome runtime checks also pass, including the existing throwing-observer
regression. Browser observer failures use the host's `reportError`; Node's fallback
reports an uncaught microtask error. The child-process test explicitly observes
that error and must not be used as a production exception-recovery pattern.

A pending promise owns its registered observers and their captured context until
settlement or collection. Aborting a Flight request does not itself detach arbitrary
Java promise observers or cancel external work. Cancellation, bounded retention
under abandoned requests, production deployment and authenticated isolation retain
their separate G0 acceptance criteria. Node documents the relevant native promise
context behavior in [asynchronous context tracking](https://nodejs.org/api/async_context.html).
