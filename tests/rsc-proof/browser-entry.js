// Framework browser host: the application components on the JX side are Java.
import {Children, cloneElement, createElement, Fragment, isValidElement, use, useState, Suspense} from 'react';
import {createRoot} from 'react-dom/client';
import {createFromFetch} from 'react-server-dom-webpack/client.browser';
const parameters = new URLSearchParams(location.search);
if (parameters.get('mode') === 'temporary') {
  const tree = parameters.get('side') === 'reference'
    ? createElement((await import('./temporary-reference-client.js')).TemporaryApp)
    : (await import('./client/target/browser/application.js')).temporaryApplication();
  createRoot(document.getElementById('app')).render(tree);
} else {
const query = new URLSearchParams({side: parameters.get('side') || 'jx', request: parameters.get('request') || 'alpha'});
if (parameters.has('mode')) query.set('mode', parameters.get('mode'));
if (parameters.has('file')) query.set('file', parameters.get('file'));
if (parameters.has('date')) query.set('date', parameters.get('date'));
if (parameters.has('dates')) query.set('dates', parameters.get('dates'));
if (parameters.has('integer')) query.set('integer', parameters.get('integer'));
const request = new AbortController();
const model = createFromFetch(fetch('/flight?' + query, {signal: request.signal}));
function Page() {
  const tree = use(model);
  const [pulse, setPulse] = useState(0);
  if (!['promise', 'stream', 'file', 'date', 'dates','integer','binary','binary-kinds'].includes(parameters.get('mode'))) return tree;
  // Reconstruct only the native props wrapper, preserving the exact Flight
  // promise/file/date payload. This forces the generated adapter to decode again, unlike a child
  // state update that React may handle without reinvoking its parent adapter.
  return createElement(Fragment, null,
    createElement('button', {onClick: () => setPulse(value => value + 1)}, 'Rerender Flight props'),
    parameters.get('mode') === 'stream' ? createElement('button', {onClick: () => request.abort()}, 'Cancel Flight request') : null,
    createElement('output', {'data-testid': 'flight-props-pulse'}, pulse),
    // Flight may defer the element itself while a Blob completes. Let public
    // React Children traversal resolve it before cloning; never inspect lazy internals.
    ['promise', 'file', 'date', 'dates','integer','binary','binary-kinds'].includes(parameters.get('mode'))
      ? Children.map(tree, child => isValidElement(child) ? cloneElement(child) : child) : tree);
}
globalThis.__rscCaught = [];
createRoot(document.getElementById('app'), {onCaughtError(error) {
  globalThis.__rscCaught.push({message: String(error.message), digest: error.digest || null});
}}).render(createElement(Suspense, {fallback: 'Loading Flight'}, createElement(Page)));
}
