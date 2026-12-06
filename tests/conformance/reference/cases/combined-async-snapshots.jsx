import {createContext, useCallback, useContext, useDebugValue, useEffect, useEffectEvent,
  useId, useInsertionEffect, useLayoutEffect, useMemo, useReducer, useState, useSyncExternalStore} from 'react';
import {log} from '../bench.js';

const Scope = createContext(Object.freeze({name: 'default', delta: 1}));
const requests = ['FIRST', 'SECOND', 'PEER', 'UPDATED', 'REMOVED', 'FRESH', 'FAILED', 'RECOVER', 'SUPERSEDED', 'REPLACEMENT'];
class RequestFailure extends Error {}

function makeTasks() {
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

function makeSource() {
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

function useCaptured(name, initial, tasks, source) {
  const policy = useContext(Scope);
  const [value, setValue] = useState(initial), [count, dispatch] = useReducer((old, amount) => old + amount, initial * 2);
  const snapshot = useSyncExternalStore(source.subscribe, source.snapshot, source.serverSnapshot);
  const quote = useMemo(() => {
    const text = `${policy.name}:${value}:${count}:${snapshot.value}@${snapshot.revision}`;
    log('snapshot derive ' + name + ' ' + text);
    return Object.freeze({text, width: 20 + value + count + snapshot.value + policy.delta});
  }, [value, count, policy, snapshot]);
  const lifetime = useMemo(() => tasks.owner(name), [tasks, name]);
  const [ready, setReady] = useState(false), [pending, setPending] = useState('idle');
  const [receipt, setReceipt] = useState('none'), [notification, setNotification] = useState('none');
  const [geometry, setGeometry] = useState('unmeasured');
  const id = useId();
  const receive = useEffectEvent(message => {
    if (message.startsWith(name + '|')) {
      const observed = message + '|current=' + policy.name + ':' + policy.delta;
      setNotification(observed); log('snapshot notify ' + observed);
    }
  });
  useEffect(() => {
    lifetime.activate();
    const stop = source.observe(receive);
    setReady(true);
    return () => { stop(); lifetime.dispose(); };
  }, [lifetime, source]);
  const start = useCallback(request => {
    const captured = Object.freeze({name, value, count, policy, snapshot, quote});
    const attempt = lifetime.begin(request);
    setPending('waiting ' + request);
    void (async () => {
      try {
        const outcome = await attempt.consumer.promise;
        if (outcome.request !== request) throw new Error('Mismatched snapshot result');
        if (!outcome.cancelled && lifetime.owns(attempt)) {
          const text = `${name}|${value}:${count}|${policy.name}:${policy.delta}`
            + `|${snapshot.value}@${snapshot.revision}|${quote.text}`;
          setValue(current => current + captured.policy.delta);
          dispatch(captured.value);
          source.increment();
          setReceipt(text); source.notify(text);
          log('snapshot publish ' + request + ' ' + text);
          lifetime.finish(attempt); setPending('idle');
        } else log('snapshot cancelled ' + name + ' ' + request);
      } catch (error) {
        if (!(error instanceof RequestFailure)) throw error;
        if (lifetime.owns(attempt)) {
          setReceipt('failed ' + error.message); setPending('idle'); lifetime.finish(attempt);
          log('snapshot failure ' + name + ' ' + request);
        }
      }
    })().catch(error => { queueMicrotask(() => { throw error; }); });
  }, [value, count, policy, snapshot, quote, lifetime, source]);
  useInsertionEffect(() => {
    const sheet = document.createElement('style');
    sheet.dataset.insertionOwner = 'snapshot-' + name;
    sheet.textContent = `#${CSS.escape(id)}[data-width="${quote.width}"]{box-sizing:content-box;width:${quote.width}px;color:rgb(10, 20, 30);}`;
    document.head.appendChild(sheet); log('snapshot insert ' + name + ' ' + quote.width);
    return () => { sheet.remove(); log('snapshot remove ' + name + ' ' + quote.width); };
  }, [id, name, quote]);
  useLayoutEffect(() => {
    const width = getComputedStyle(document.getElementById(id)).width;
    setGeometry(width); log('snapshot layout ' + name + ' ' + width);
    return () => log('snapshot unlayout ' + name + ' ' + width);
  }, [id, name, quote]);
  useDebugValue(receipt, current => { log('snapshot format ' + name); return 'async/' + name + '=' + current; });
  return {name, id, value, count, policy: policy.name + ':' + policy.delta,
    snapshot: snapshot.value + '@' + snapshot.revision, quote, geometry, pending, receipt,
    notification, ready, edit: () => setValue(previous => previous + 1), reduce: () => dispatch(3), start};
}

const allowed = name => name === 'a-first' ? ['FIRST', 'UPDATED', 'FAILED', 'RECOVER', 'SUPERSEDED', 'REPLACEMENT']
  : name === 'a-second' ? ['SECOND', 'REMOVED', 'FRESH'] : name === 'b-second' ? ['PEER'] : [];

function Field({editor}) {
  return <section data-testid={'async-' + editor.name}>
    <div id={editor.id} data-width={editor.quote.width} data-testid={'async-' + editor.name + '-geometry'}>{editor.geometry}</div>
    <p data-testid={'async-' + editor.name + '-value'}>{editor.value + ':' + editor.count}</p>
    <p data-testid={'async-' + editor.name + '-quote'}>{editor.quote.text}</p>
    <p data-testid={'async-' + editor.name + '-policy'}>{editor.policy}</p>
    <p data-testid={'async-' + editor.name + '-store'}>{editor.snapshot}</p>
    <p data-testid={'async-' + editor.name + '-pending'}>{editor.pending}</p>
    <p data-testid={'async-' + editor.name + '-receipt'}>{editor.receipt}</p>
    <p data-testid={'async-' + editor.name + '-notification'}>{editor.notification}</p>
    <button onClick={editor.edit}>Edit value</button><button onClick={editor.reduce}>Dispatch action</button>
    {allowed(editor.name).map(request => <button key={request} disabled={!editor.ready}
      onClick={() => editor.start(request)}>Start {request}</button>)}
  </section>;
}

function Owner({name, tasks, source}) {
  const first = useCaptured(name + '-first', 1, tasks, source);
  const second = useCaptured(name + '-second', 10, tasks, source);
  return <article data-testid={'async-owner-' + name}><Field editor={first}/><Field editor={second}/></article>;
}

export function CombinedAsyncSnapshots() {
  const resources = useMemo(() => ({tasks: makeTasks(), source: makeSource()}), []);
  const [policy, setPolicy] = useState(() => Object.freeze({name: 'alpha', delta: 2}));
  const beta = useMemo(() => Object.freeze({name: 'beta', delta: 5}), []);
  const [a, setA] = useState(true), [b, setB] = useState(true), [audit, setAudit] = useState('uninspected');
  return <main>
    <button onClick={() => setPolicy(Object.freeze({name: 'alpha', delta: 4}))}>Change alpha policy</button>
    <button onClick={() => resources.source.increment()}>Publish source</button>
    <button onClick={() => setAudit(resources.tasks.audit() + '; ' + resources.source.audit())}>Audit tasks</button>
    <button onClick={() => setA(false)}>Remove alpha</button><button onClick={() => setA(true)}>Restore alpha</button>
    <button onClick={() => { setA(false); setB(false); }}>Close all</button>
    <button onClick={() => resources.source.notify('a-first|after-close')}>Notify closed</button>
    <p data-testid="async-audit">{audit}</p>
    <section aria-label="Snapshot transport controls">{requests.map(request => <div key={request}>
      <button onClick={() => resources.tasks.settle(request, false)}>Resolve {request}</button>
      <button onClick={() => resources.tasks.settle(request, true)}>Reject {request}</button>
    </div>)}</section>
    {a && <Scope value={policy}><Owner name="a" tasks={resources.tasks} source={resources.source}/></Scope>}
    {b && <Scope value={beta}><Owner name="b" tasks={resources.tasks} source={resources.source}/></Scope>}
  </main>;
}
