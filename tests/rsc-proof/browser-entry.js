// Framework browser host: the application components on the JX side are Java.
import {cloneElement, createElement, Fragment, use, useState, Suspense} from 'react';
import {createRoot} from 'react-dom/client';
import {createFromFetch} from 'react-server-dom-webpack/client.browser';
const parameters = new URLSearchParams(location.search);
const query = new URLSearchParams({side: parameters.get('side') || 'jx', request: parameters.get('request') || 'alpha'});
if (parameters.has('mode')) query.set('mode', parameters.get('mode'));
if (parameters.has('file')) query.set('file', parameters.get('file'));
const request = new AbortController();
const model = createFromFetch(fetch('/flight?' + query, {signal: request.signal}));
function Page() {
  const tree = use(model);
  const [pulse, setPulse] = useState(0);
  if (!['promise', 'stream', 'file'].includes(parameters.get('mode'))) return tree;
  // Reconstruct only the native props wrapper, preserving the exact Flight
  // promise/file payload. This forces the generated adapter to decode again, unlike a child
  // state update that React may handle without reinvoking its parent adapter.
  return createElement(Fragment, null,
    createElement('button', {onClick: () => setPulse(value => value + 1)}, 'Rerender Flight props'),
    parameters.get('mode') === 'stream' ? createElement('button', {onClick: () => request.abort()}, 'Cancel Flight request') : null,
    createElement('output', {'data-testid': 'flight-props-pulse'}, pulse),
    // Server-component output may be a deferred opaque node. Only the earlier
    // direct-client Promise/File fixtures deliberately return clonable elements.
    ['promise', 'file'].includes(parameters.get('mode')) ? cloneElement(tree) : tree);
}
globalThis.__rscCaught = [];
createRoot(document.getElementById('app'), {onCaughtError(error) {
  globalThis.__rscCaught.push({message: String(error.message), digest: error.digest || null});
}}).render(createElement(Suspense, {fallback: 'Loading Flight'}, createElement(Page)));
