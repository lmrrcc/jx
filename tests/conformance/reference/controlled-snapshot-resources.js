import {log} from './bench.js';

export const requests = ['FIRST', 'SECOND', 'PEER', 'UPDATED', 'REMOVED', 'FRESH', 'FAILED', 'RECOVER', 'SUPERSEDED', 'REPLACEMENT'];
export class RequestFailure extends Error {}

export function makeTasks() {
  const operations = new Map();
  let owners = 0;
  const gate = () => {
    let resolve, reject, pending = true;
    const promise = new Promise((yes, no) => { resolve = yes; reject = no; });
    return {promise, pending: () => pending,
      resolve(value) { if (pending) { pending = false; resolve(value); } },
      reject(error) { if (pending) { pending = false; reject(error); } }};
  };
  const operation = request => {
    const current = operations.get(request);
    if (!current) throw new Error('Request has not started: ' + request);
    return current;
  };
  return {
    owner(name) {
      let active = false, current = null;
      const owns = attempt => active && current === attempt;
      const cancel = () => {
        const old = current;
        current = null;
        if (old) old.consumer.resolve({cancelled: true, request: old.request});
      };
      return {
        activate() {
          if (active || owners >= 4) throw new Error('Duplicate/excess snapshot owner');
          active = true; owners++;
        },
        begin(request) {
          if (!active || !requests.includes(request) || operations.has(request)) throw new Error('Invalid snapshot request');
          cancel();
          const attempt = {request, transport: gate(), consumer: gate()};
          current = attempt; operations.set(request, attempt);
          attempt.transport.promise.then(value => {
            if (owns(attempt)) attempt.consumer.resolve({cancelled: false, request: value});
            else log('snapshot ignored ' + name + ' ' + request);
          }, failure => {
            if (owns(attempt)) attempt.consumer.reject(failure);
            else log('snapshot ignored ' + name + ' ' + request);
          });
          log('snapshot start ' + name + ' ' + request);
          return attempt;
        },
        owns,
        finish(attempt) { if (current === attempt) current = null; },
        dispose() { if (active) { active = false; owners--; cancel(); } }
      };
    },
    settle(request, failed) {
      const attempt = operation(request);
      if (!attempt.transport.pending()) throw new Error('Transport already settled: ' + request);
      if (failed) attempt.transport.reject(new RequestFailure('rejected ' + request));
      else attempt.transport.resolve(request);
    },
    audit: () => 'owners=' + owners + ';consumers=' + [...operations.values()].filter(attempt => attempt.consumer.pending()).length
      + ';transports=' + [...operations.values()].filter(attempt => attempt.transport.pending()).length
  };
}

export function makeSource() {
  const initial = Object.freeze({value: 1, revision: 0});
  let current = initial, opens = 0, closes = 0, observes = 0, releases = 0;
  const readers = new Set(), observers = new Set();
  return {
    snapshot: () => current, serverSnapshot: () => initial,
    subscribe(listener) {
      if (readers.size >= 8) throw new Error('Too many snapshot readers');
      readers.add(listener); opens++;
      return () => { if (readers.delete(listener)) closes++; };
    },
    observe(listener) {
      if (observers.size >= 8) throw new Error('Too many snapshot observers');
      observers.add(listener); observes++;
      return () => { if (observers.delete(listener)) releases++; };
    },
    increment() {
      current = Object.freeze({value: current.value + 1, revision: current.revision + 1});
      for (const reader of [...readers]) reader();
    },
    notify(message) { for (const observer of [...observers]) observer(message); },
    audit: () => `source ${readers.size}/${observers.size} opened ${opens}/${observes} closed ${closes}/${releases}`
  };
}
