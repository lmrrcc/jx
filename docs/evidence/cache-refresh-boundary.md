# Cache refresh boundary audit

25 November 2026, React/React DOM/react-server-dom-webpack 19.3.1. Source audit,
not runtime qualification and not an acceptance of a reduced R-29-03 scope.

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

R-29-03 remains open. A meaningful future vertical slice needs an explicit public
resource/router owner: one cache per verified Flight request, typed refresh result
and version, cancellation of superseded requests, no stale-result commit, error
retention/retry policy, and isolation between users and roots. New server requests
must prove fresh React cache evaluation while duplicate reads within one request
remain shared. The client refresh hook and that framework-owned revalidation must
be distinguished, not presented as the same operation. Neither private dispatcher
access nor replacing React cache with a custom memoizer is an acceptable shortcut.

While that owner is unspecified, the next bounded slice exercises automatic form
path keys and real development StrictMode postback hydration using the existing
public protocol. No cache-refresh API or completion credit is introduced here.
