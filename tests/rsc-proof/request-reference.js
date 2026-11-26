import {cache, cacheSignal, createElement} from 'react';

// Public React request caching owns the signal; the producer is started by the
// fixture host before rendering. No producer or retained handle enters props.
const requestMessage = cache(owner => {
  owner.attach(cacheSignal());
  return owner.promise;
});

export function createRequest(request, sourcePromise, release) {
  if (!(sourcePromise instanceof Promise) || typeof release !== 'function')
    throw new TypeError('A native source promise and release callback are required');
  let active = true, completed = false, cancelled = false;
  let ignored = 0, released = 0, attached = 0, detached = 0, signalAborts = 0;
  let boundSignal = null, unsubscribe = null, releaser = release;
  let resolve, reject;
  const promise = new Promise((accept, fail) => { resolve = accept; reject = fail; });
  // close() may precede the first render. Observe that rejection without
  // replacing the original promise subsequently forwarded through Flight.
  promise.catch(() => {});

  function cleanup() {
    const failures = [];
    const detach = unsubscribe;
    unsubscribe = null;
    try { detach?.(); } catch (error) { failures.push(error); }
    const callback = releaser;
    releaser = null;
    if (callback) {
      released++;
      try { callback(); } catch (error) { failures.push(error); }
    }
    if (failures.length === 1) throw failures[0];
    if (failures.length > 1) throw new AggregateError(failures, 'Request cleanup failed');
  }

  function settle(success, value, cancellation = false) {
    active = false;
    completed = !cancellation;
    cancelled = cancellation;
    try { cleanup(); }
    catch (error) {
      reject(success ? error : new AggregateError([value, error], 'Request and cleanup failed'));
      return;
    }
    if (success) resolve(value);
    else reject(value);
  }

  function close() {
    if (active) settle(false, new Error('Stream request cancelled'), true);
  }

  function attach(signal) {
    if (!signal) throw new Error('A React render request signal is required');
    if (boundSignal !== null) {
      if (boundSignal !== signal) throw new Error('A request owner cannot cross React render requests');
      return;
    }
    boundSignal = signal;
    if (!active) return;
    let listening = true;
    const onAbort = () => { signalAborts++; close(); };
    unsubscribe = () => {
      if (!listening) return;
      listening = false;
      signal.removeEventListener('abort', onAbort);
      detached++;
    };
    signal.addEventListener('abort', onAbort, {once: true});
    attached++;
    // Match CacheSignal.onAbort's documented immediate notification when the
    // scope has already ended; this counter observes notifications, not events.
    if (signal.aborted) onAbort();
  }

  // A late result observes the retired owner but cannot settle its promise again.
  sourcePromise.then(value => {
    if (!active) { ignored++; return; }
    settle(true, value);
  }, error => {
    if (!active) { ignored++; return; }
    settle(false, error);
  });

  const owner = {promise, attach};
  function Root({client}) {
    return createElement(client, {request, message: requestMessage(owner)});
  }
  return {
    render(client) { return createElement(Root, {client}); },
    close,
    snapshot() { return {active, completed, cancelled, ignored, released, attached, detached, signalAborts}; },
  };
}
