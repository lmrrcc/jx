import {createFromFetch, createFromReadableStream, encodeReply} from 'react-server-dom-webpack/client.browser';
import {createRoot, hydrateRoot} from 'react-dom/client';
import {createElement, useEffect} from 'react';
const side = new URL(location.href).searchParams.get('side');
const csrf = document.querySelector('meta[name="csrf"]').content;
async function callServer(id, args) {
  const response = await fetch('/action?side=' + encodeURIComponent(side), {
    method: 'POST', credentials: 'same-origin', headers: {'X-JX-Action': id, 'X-JX-CSRF': csrf,
      'X-JX-Build': 'notes-proof-v1', 'X-JX-Schema': id === 'notes.save.v1' ? 'note-state.v1' : 'note-preview-input.v1/note-preview-output.v1',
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
  function Committed({children}) { useEffect(() => { document.documentElement.dataset.hydrated = 'true'; }, []); return children; }
  const tree = createElement(Committed, null, envelope.tree);
  if (side === 'jx') {
    const java = await import('./jx-client.js');
    java.hydratePostback(tree, envelope.formState, message => globalThis.__postbackErrors.push(message));
  } else hydrateRoot(document.getElementById('app'), tree, {formState: envelope.formState,
    onRecoverableError: error => globalThis.__postbackErrors.push(error.message), onUncaughtError: error => globalThis.__postbackErrors.push(error.message)});
} else createRoot(document.getElementById('app')).render(await createFromFetch(fetch('/flight?side=' + encodeURIComponent(side)), {callServer}));
