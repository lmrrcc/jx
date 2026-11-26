import {createFromFetch, createFromReadableStream, encodeReply} from 'react-server-dom-webpack/client.browser';
import {createRoot, hydrateRoot} from 'react-dom/client';
import {createElement, useEffect, StrictMode} from 'react';
import {manifest} from '../client/target/jx/references/public.mjs';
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
if (flight) {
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
  const tree = createElement(Committed, null, envelope.tree);
  if (side === 'jx') {
    const java = await import('./jx-client.js');
    java.runtime.hydrate(tree, envelope.formState, message => globalThis.__postbackErrors.push(message), strict);
  } else hydrateRoot(document.getElementById('app'), strict ? createElement(StrictMode, null, tree) : tree, {formState: envelope.formState,
    onRecoverableError: error => globalThis.__postbackErrors.push(error.message), onUncaughtError: error => globalThis.__postbackErrors.push(error.message)});
} else createRoot(document.getElementById('app')).render(await createFromFetch(fetch('/flight?side=' + encodeURIComponent(side)), {callServer}));
