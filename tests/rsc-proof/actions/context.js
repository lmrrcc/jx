import {AsyncLocalStorage} from 'node:async_hooks';
const requests = new AsyncLocalStorage();
export function runRequest(context, body) { return requests.run(Object.freeze(context), body); }
export function verifiedContext(expectedAction) {
  const context = requests.getStore();
  if (!context || context.action !== expectedAction) throw new Error('No verified action request');
  return context;
}
