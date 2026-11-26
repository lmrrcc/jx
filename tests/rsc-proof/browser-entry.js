// Framework browser host: the application components on the JX side are Java.
import {cloneElement, createElement, Fragment, use, useState, Suspense} from 'react';
import {createRoot} from 'react-dom/client';
import {createFromFetch} from 'react-server-dom-webpack/client.browser';
const parameters = new URLSearchParams(location.search);
const query = new URLSearchParams({side: parameters.get('side') || 'jx', request: parameters.get('request') || 'alpha'});
if (parameters.has('mode')) query.set('mode', parameters.get('mode'));
const model = createFromFetch(fetch('/flight?' + query));
function Page() {
  const tree = use(model);
  const [pulse, setPulse] = useState(0);
  if (parameters.get('mode') !== 'promise') return tree;
  // Reconstruct only the native props wrapper, preserving the exact Flight
  // promise. This forces the generated adapter to decode again, unlike a child
  // state update that React may handle without reinvoking its parent adapter.
  return createElement(Fragment, null,
    createElement('button', {onClick: () => setPulse(value => value + 1)}, 'Rerender Flight props'),
    createElement('output', {'data-testid': 'flight-props-pulse'}, pulse), cloneElement(tree));
}
globalThis.__rscCaught = [];
createRoot(document.getElementById('app'), {onCaughtError(error) {
  globalThis.__rscCaught.push({message: String(error.message), digest: error.digest || null});
}}).render(createElement(Suspense, {fallback: 'Loading Flight'}, createElement(Page)));
