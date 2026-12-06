// Test-only adapter to the pinned, unmodified official React DevTools backend.
import {readFileSync} from 'node:fs';
import {createRequire} from 'node:module';
import {expect} from '@playwright/test';

const require = createRequire(import.meta.url);
const backend = readFileSync(require.resolve('react-devtools-core/dist/backend.js'), 'utf8');

function connect() {
  globalThis.__benchInitialStackLimit = Error.stackTraceLimit;
  const listeners = new Set(), pending = new Map();
  let sequence = 0;
  ReactDevToolsBackend.initialize();
  ReactDevToolsBackend.connectWithCustomMessagingProtocol({
    onSubscribe: listener => listeners.add(listener),
    onUnsubscribe: listener => listeners.delete(listener),
    onMessage: (event, payload) => {
      if (event !== 'inspectedElement') return;
      const resolve = pending.get(payload.responseID);
      if (!resolve) throw new Error('Unexpected native inspection response');
      pending.delete(payload.responseID);
      resolve(payload);
    }
  });
  globalThis.__benchInspectHooks = selector => {
    if (pending.size >= 4 || listeners.size !== 1) throw new Error('Invalid inspection request ownership');
    const nodes = document.querySelectorAll(selector);
    if (nodes.length !== 1) throw new Error('Expected one committed inspection target');
    const matches = [...__REACT_DEVTOOLS_GLOBAL_HOOK__.rendererInterfaces.entries()]
      .map(([rendererID, renderer]) => ({rendererID, id: renderer.getElementIDForHostInstance(nodes[0])}))
      .filter(match => match.id !== null);
    if (matches.length !== 1 || !Number.isSafeInteger(matches[0].id))
      throw new Error('Expected one native renderer and owner');
    const payload = {...matches[0], requestID: ++sequence, forceFullData: true, path: null};
    return new Promise(resolve => {
      pending.set(payload.requestID, resolve);
      for (const listener of listeners) listener({event: 'inspectElement', payload});
    });
  };
}

/** Install before React starts so the official backend observes the actual renderer. */
export async function attachDevTools(page) {
  await page.addInitScript({content: backend + '\n;(' + connect.toString() + ')();'});
}

/** Inspect the committed owner of a real host node, without invoking hooks ourselves. */
export async function inspectedLabels(page, selector, prefix = 'inspect/') {
  const result = await page.evaluate(target => globalThis.__benchInspectHooks(target), selector);
  expect(result.type).toBe('full-data');
  const labels = [];
  const value = current => {
    if (typeof current === 'string' && current.startsWith(prefix)) labels.push(current);
    else if (Array.isArray(current)) current.forEach(value);
  };
  const visit = hooks => {
    for (const hook of hooks || []) { value(hook.value); visit(hook.subHooks); }
  };
  visit(result.value.hooks.data);
  return labels.sort();
}
