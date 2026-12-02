# R-30-04c3: request-owned Flight cancellation

This is a bounded composition of existing `ReactCache.cache` and
`CacheSignal.onAbort` APIs with the typed Promise-props boundary. It does not add
an automatic promise cancellation API. Source `7122ffe` is locally qualified on
26 November 2026. Integration, scoped mutation, push gate and Verify remain
pending; R-30 and broad production streaming remain partial.

## Observable contract

The loopback host starts and owns one read operation before rendering. Its Java
`StreamRequest` keeps a separate consumer promise and releases its producer handle
once on success, failure or cancellation. A request-cached server computation
attaches the public React cache signal once, then returns the already-owned
promise. Rendering starts no external read. Native React provides an independent
reference with the same visible contract.

React documents that [cacheSignal](https://react.dev/reference/react/cacheSignal)
ends on successful rendering, failure or abort. The Node regression calls the
actual Flight stream's `abort` without first invoking host cleanup: the cache
signal must cancel that owner. Another request with the same label remains active
and finishes independently. A deliberately late producer completion cannot append
Flight bytes or change the retired consumer. A separate path closes an operation
before any server component renders, and a producer failure must remain a failure.

The host also closes the owner from its response/error/deadline cleanup, covering
failure before React observes the owner. Browser regressions abort a live fetch
after the client Suspense fallback is visible, and navigate away from a pending
request. A surviving request retains its actual DOM and interactive Java state;
a new mount receives a new owner.

## Executed evidence

| Check | Actual result |
| --- | --- |
| Reactor package and independent TeaVM entries | 170 JVM checks pass (76 core, 2 React, 66 compiler, 26 plugin), 21.289 seconds; no shared-coordinate install |
| New native React/JX Node cases | Four pass: stream abort alone, separate request, late completion/no added bytes, pre-render host cleanup, failure and idempotent release |
| New actual Chrome cases | Four pass: browser fetch abort and navigation-away/remount, for reference and Java clients |
| Complete RSC suite | 48 Node checks (14 normal React and 34 server-mode) plus 14 Chrome checks pass; browser portion 10.3 seconds |

The package log is `/private/tmp/jx-flight-request-final-build.log`. Reproduce with the
two RSC modules and the existing configured command:

```sh
./mvnw -B -ntp -Dmaven.repo.local=.cache/maven-repository \
  -pl tests/rsc-proof/client,tests/rsc-proof/server -am package
npm run test:rsc
```

The initial browser fixture incorrectly cloned the opaque output of a server
component and failed on both reference and JX. The host now renders that node
directly; only the separate direct-client Promise fixture clones its known native
element to force repeated adapter decoding. This was a fixture correction, not
evidence of a framework cancellation defect. No conformance or pair-ledger counts
change for this standalone request protocol example.

## Limits

`StreamRequest` is an executable ownership example, not a public general task
runner. It runs on the server JavaScript event loop. The source promise is handled
before rendering; cancellation retires the consumer and calls the explicitly
provided release callback. A producer that cannot stop can still complete later,
so the owner also excludes late results. This does not cancel arbitrary Java
promises, roll back server writes or detach arbitrary foreign promise observers.
The controlled producer proves the ownership callback and late-result contract;
it does not demonstrate cancellation of a real database query or outbound fetch.

The host limits concurrent streams to eight, output to 1 MiB and lifetime to ten
seconds. Test control tokens are random, same-origin and request-scoped. The
read-only test receipts retain at most 32 owners for ten seconds; they are not a
production session store. Disconnect cleanup retires the active control and
settles the deliberately late test source, releasing its remaining callbacks.

No broad production streaming, proxy buffering/backpressure, upload, rolling ABI,
authenticated application integration, router invalidation or feature-pair claim
follows from this example. The earlier Spring session and resource/task tracks
remain separate; no Task API is copied or started from rendering here.
