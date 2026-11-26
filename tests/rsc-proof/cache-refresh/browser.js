import * as React from 'react';
import {createRoot} from 'react-dom/client';
import {flushSync} from 'react-dom';
import {createFromFetch} from 'react-server-dom-webpack/client.browser';

const {createElement: h, Suspense, use, useRef, useState, unstable_useCacheRefresh} = React;
const session = new URL(location.href).searchParams.get('session');
const controls = new Map();
let clientCalls = 0;
const clientCached = React.cache(() => ({sequence: ++clientCalls}));
const first = clientCached(), second = clientCached();
document.querySelector('#public-contract').textContent = JSON.stringify({
  version: React.version, clientCacheReuses: first === second,
  clientSignal: React.cacheSignal(), publicReader: Object.hasOwn(React, 'unstable_getCacheForType'),
  publicBoundary: Object.hasOwn(React, 'unstable_Cache'),
});

function request(side, phase) {
  return createFromFetch(fetch('/flight?' + new URLSearchParams({session, side, phase})));
}
function Result({value}) { return use(value); }
function Panel({side, initial}) {
  const [count, setCount] = useState(0), [value, setValue] = useState(initial);
  const refresh = unstable_useCacheRefresh(), firstRefresh = useRef(refresh);
  const cacheReuses = clientCached() === clientCached();
  controls.set(side, {refresh, load() { setValue(request(side, '1')); }});
  return h('section', {'data-testid': side},
    h('button', {onClick: () => setCount(n => n + 1), 'data-testid': 'count-' + side}, String(count)),
    h('output', {'data-testid': 'identity-' + side}, String(refresh === firstRefresh.current)),
    h('output', {'data-testid': 'client-cache-' + side}, String(cacheReuses)),
    h('output', {'data-testid': 'client-signal-' + side}, String(React.cacheSignal())),
    h(Suspense, {fallback: h('p', null, 'loading-' + side)}, h(Result, {value})));
}
const roots = new Map();
for (const side of ['a', 'b']) {
  const root = createRoot(document.getElementById(side)); roots.set(side, root);
  root.render(h(Panel, {side, initial: request(side, '0')}));
}
// Probe controls invoke only public React APIs. The refresh path does not invoke
// fetch, replace the Flight thenable, mutate app state or inspect private Fiber.
globalThis.cacheRefreshProbe = {
  refresh(side) { flushSync(() => controls.get(side).refresh()); },
  load(side) { flushSync(() => controls.get(side).load()); },
  detach(side) { flushSync(() => roots.get(side).unmount()); roots.delete(side); },
  detachedRefresh(side) { flushSync(() => controls.get(side).refresh()); },
};
