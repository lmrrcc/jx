import {createFromFetch, encodeReply} from 'react-server-dom-webpack/client.browser';
import {createRoot} from 'react-dom/client';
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
createRoot(document.getElementById('app')).render(await createFromFetch(fetch('/flight?side=' + encodeURIComponent(side)), {callServer}));
