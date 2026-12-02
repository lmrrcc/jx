# Cache refresh boundary audit

Initial source audit: 25 November 2026. Native runtime oracle added 26 November
2026 on R30 base `11e732a`, using React/React DOM/react-server-dom-webpack 19.3.1.
R-29-03 remains open: this is evidence of the current public boundary, not an
acceptance of a reduced server-cache invalidation contract or a JX implementation.

The current public endpoints cannot substantiate server-cache invalidation merely
by binding `unstable_useCacheRefresh`:

- `react/cjs/react.production.js:405` implements client `cache(fn)` as direct
  invocation; `cacheSignal()` returns null. Its public refresh hook delegates to
  the client renderer.
- `react-dom/cjs/react-dom-client.production.js:5627` schedules replacement of the
  nearest renderer cache owner. It does not invoke Flight or an HTTP revalidation
  endpoint. The associated cache-access dispatcher is internal, not an API JX may
  read to manufacture a cache observer.
- `react/cjs/react.react-server.production.js` exports `cache` and `cacheSignal`,
  but no `unstable_useCacheRefresh`. The server renderer's internal hook slot
  (`react-server-dom-webpack-server.node.production.js:686`) returns a function
  that throws when called; reaching that slot directly would use private internals.
- Normal HTML SSR (`react-dom-server.node.production.js:3868`) returns an
  unsupported refresh function too. A no-op Java binding would not establish the
  requested invalidation or ownership contract.

The [public cache reference](https://react.dev/reference/react/cache) describes
cache invalidation between server requests. The
[cacheSignal reference](https://react.dev/reference/react/cacheSignal) explicitly
limits the current signal to Server Components and leaves future client behavior
open. The older [React working-group proposal](https://github.com/reactwg/react-18/discussions/25)
does not establish a present public client cache API in this pin.

The pinned primary source makes the build distinction explicit:
[ReactCacheClient](https://github.com/facebook/react/blob/v19.3.1/packages/react/src/ReactCacheClient.js)
selects direct invocation when
[`disableClientCache`](https://github.com/facebook/react/blob/v19.3.1/packages/shared/ReactFeatureFlags.js)
is true. The
[server entry exports](https://github.com/facebook/react/blob/v19.3.1/packages/react/src/ReactServer.js)
do not expose the refresh hook. These files explain the measurements below;
the fixture does not access or patch their private dispatchers, flags or Fiber.

## Native runtime oracle

[`tests/rsc-proof/cache-refresh`](../../tests/rsc-proof/cache-refresh) uses public
React, React DOM and Flight APIs only. It creates two separate client roots and
two actual HTTP Flight requests. Each server render calls the same cached function
twice, obtains the same object within that request, and observes a distinct token
and `cacheSignal` lifetime from the other request. A controlled Suspense gate keeps
each render alive while the client calls the native hook's returned function
through public `flushSync`.

Both development and production observations are:

| Operation | Observed result |
| --- | --- |
| Client `cache(fn)` twice during a component render | Distinct results; it is not a public client memoization cache |
| Client `cacheSignal()` during render | Null |
| Public namespace membership | Neither `unstable_getCacheForType` nor `unstable_Cache` is exported |
| Native refresh while both Flight requests are suspended | No new request or token; neither server cache signal aborts; the local counter, exact DOM node and hook callback identity survive |
| Release the server gates | Each request finishes and its cache signal aborts once, with zero host-initiated stream aborts |
| Native refresh after completion | No new Flight request or server-cache token |
| Explicitly create a new Flight request for root A | Fresh server token with repeated-read deduplication; root B's DOM and token remain unchanged |
| Invoke a retained refresh callback after its root unmounts | No new transport request or error in this fixture |
| DOM SSR | Obtaining the hook's function succeeds; invoking it during or after the render throws the native unsupported-refresh error |
| `react-server` public entry | Cache/signal are exported; the refresh hook is absent |

The positive new-request control is deliberately separate from the native refresh
path. It does **not** attribute framework refetch to `unstable_useCacheRefresh`.
No cache invalidation event is inferred from a root render, and no private cache
reader is installed to manufacture an observable result.

The host counts every `/flight` ingress before duplicate/key rejection within its
bounded fixture budget. An explicit duplicate request returns 409 and increments
that counter without adding an accepted request, proving that rejected transport
attempts cannot hide behind an unchanged cache-entry count. On a successfully
finished response, cleanup does not call `stream.abort`; a separate `hostAborts`
counter must remain zero while the native cache signal reports one abort. These
checks were added after review of the first oracle in `35e747b`.

Four Node checks pass (two contracts in each build mode). The Chrome check passes
once in development (2.7 s test / 4.3 s including host startup) and once in
production (2.7 s / 5.2 s) after those witness corrections. The host bundles through webpack 5.108.4 and the browser
runner is Playwright 1.65.1 with Chrome, one worker on isolated port 59194. The
initial esbuild-only harness could not supply Flight's webpack runtime; the final
fixture uses the actual supported bundler. A mixed development-server/production-
client attempt correctly failed with native React error 504, so final runs use
matching server and client build modes. No Java code, Maven build, JX binding,
full conformance run, mutation result or new pair credit is claimed.

Reproduce with the already installed pinned npm dependencies:

```sh
CACHE_REFRESH_PORT=59194 npm run test:cache-refresh-oracle
```

This script is an isolated oracle; adding it does not change the current Verify
step list or claim that it ran through the full RSC or publication gate.

## Remaining implementation decision

R-29-03 remains open. A meaningful future vertical slice needs an explicit public
resource/router owner: one cache per verified Flight request, typed refresh result
and version, cancellation of superseded requests, no stale-result commit, error
retention/retry policy, and isolation between users and roots. New server requests
must prove fresh React cache evaluation while duplicate reads within one request
remain shared. The client refresh hook and that framework-owned revalidation must
be distinguished, not presented as the same operation. Neither private dispatcher
access nor replacing React cache with a custom memoizer is an acceptable shortcut.

A direct typed hook handle could forward to the actual native function and qualify
its stable identity, hook rules and DOM-SSR rejection. That would be honest API
coverage, but still would not satisfy R-29-03's exercised server-cache owner and
invalidation requirement. An R30 resource/router revalidation owner must be a
separate contract: it explicitly creates a fresh Flight request and owns request
versioning, cancellation and stale-result rejection. A public upstream integration
point that connects native refresh to that owner remains unidentified in this pin.
No internal dispatcher access, experimental-build substitution or custom no-op
binding is used to declare completion.

The earlier automatic form-path/StrictMode work proceeded separately while this
boundary remained open. This oracle does not reverse that work or mark R-29-03 done.
