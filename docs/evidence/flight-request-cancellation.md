# R-30-04c3: request-owned Flight cancellation

This is a bounded composition of existing `ReactCache.cache` and
`CacheSignal.onAbort` APIs with the typed Promise-props boundary. It does not add
an automatic promise cancellation API. Source is prepared; JVM/TeaVM, Node and
browser qualification are pending until executed.

## Intended observable contract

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

## Limits

`StreamRequest` is an executable ownership example, not a public general task
runner. It runs on the server JavaScript event loop. The source promise is handled
before rendering; cancellation retires the consumer and calls the explicitly
provided release callback. A producer that cannot stop can still complete later,
so the owner also excludes late results. This does not cancel arbitrary Java
promises, roll back server writes or detach arbitrary foreign promise observers.

The host limits concurrent streams to eight, output to 1 MiB and lifetime to ten
seconds. Test control tokens are random, same-origin and request-scoped. The
read-only test receipts retain at most 32 owners for ten seconds; they are not a
production session store. Disconnect cleanup retires the active control and
settles the deliberately late test source, releasing its remaining callbacks.

No broad production streaming, proxy buffering/backpressure, upload, rolling ABI,
authenticated application integration, router invalidation or feature-pair claim
follows from this example. The earlier Spring session and resource/task tracks
remain separate; no Task API is copied or started from rendering here.
