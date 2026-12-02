import {createFromFetch, createFromReadableStream, encodeReply} from 'react-server-dom-webpack/client.browser';
import {createRoot, hydrateRoot} from 'react-dom/client';
import {createElement, useEffect, StrictMode, Suspense} from 'react';
import {manifest} from '../client/target/jx/references/public.mjs';
import {replayTree, replayGate} from './hydration-replay.js';
const contracts = new Map(manifest.entries.filter(entry => entry.kind === 'FUNCTION' || entry.kind === 'FORM').map(entry => [entry.id, entry]));
const side = new URL(location.href).searchParams.get('side');
const csrf = document.querySelector('meta[name="csrf"]').content;
async function callServer(id, args) {
  const contract = contracts.get(id);
  if (!contract) throw new Error('Server reference is not in this build');
  const response = await fetch('/action?side=' + encodeURIComponent(side), {
    method: 'POST', credentials: 'same-origin', headers: {'X-JX-Action': id, 'X-JX-CSRF': csrf,
      'X-JX-Build': manifest.build, 'X-JX-Schema': contract.kind === 'FORM' ? contract.input : contract.input + '/' + contract.output,
      'X-JX-Operation': crypto.randomUUID()}, body: await encodeReply(args)
  });
  if (!response.ok) throw new Error('Server action rejected: ' + response.status);
  return createFromFetch(Promise.resolve(response), {callServer});
}
const flight = document.getElementById('postback-flight');
if (new URL(location.href).searchParams.get('nativeProbe') === '1') {
  // Explicit native interop witness; ordinary application composition is .jx.
  let release;
  const child = new Promise(resolve => { release = resolve; });
  globalThis.__nativeChildErrors = [];
  globalThis.__releaseNativeChild = () => release(createElement('b', null, 'Resolved child'));
  let tree;
  if (side === 'jx') {
    const java = await import('../client/target/browser/application.js');
    tree = createElement(java.nativePropsProbeModule().byId['probe.native'], {
      __jxClient:'probe.native', __jxSchema:'native-probe.v1', __jxDataSchema:'native-probe-data.v1', __jxProps:'deferred:',
      __jxSlots:[{name:'children',kind:'CHILD',id:'',input:'',output:'',value:child}]
    });
  } else tree = createElement('section', null,
    createElement('p', {'data-testid':'outside-child'}, 'Outside remains committed'),
    createElement(Suspense, {fallback:'Local child pending'}, createElement('output', null, child)));
  createRoot(document.getElementById('app'), {onUncaughtError:error => globalThis.__nativeChildErrors.push(error.message)})
    .render(createElement(StrictMode, null, tree));
} else if (flight) {
  const bytes = Uint8Array.from(atob(flight.textContent), value => value.charCodeAt(0));
  const envelope = await createFromReadableStream(new Response(bytes).body, {callServer});
  globalThis.__postbackErrors = [];
  globalThis.__postbackHydrationEffects = [];
  const strict = new URL(location.href).searchParams.get('strict') === '1';
  function Committed({children}) {
    useEffect(() => {
      globalThis.__postbackHydrationEffects.push('setup');
      document.documentElement.dataset.hydrated = 'true';
      return () => globalThis.__postbackHydrationEffects.push('cleanup');
    }, []);
    return children;
  }
  let content = envelope.tree;
  if (new URL(location.href).searchParams.get('replay') === '1') {
    const gate = replayGate();
    globalThis.__postbackReplay = gate;
    content = replayTree(content, gate);
  }
  const tree = createElement(Committed, null, content);
  if (side === 'jx') {
    const java = await import('./jx-client.js');
    java.runtime.hydrate(tree, envelope.formState, message => globalThis.__postbackErrors.push(message), strict);
  } else hydrateRoot(document.getElementById('app'), strict ? createElement(StrictMode, null, tree) : tree, {formState: envelope.formState,
    onRecoverableError: error => globalThis.__postbackErrors.push(error.message), onUncaughtError: error => globalThis.__postbackErrors.push(error.message)});
} else createRoot(document.getElementById('app')).render(await createFromFetch(fetch('/flight?side=' + encodeURIComponent(side)), {callServer}));
