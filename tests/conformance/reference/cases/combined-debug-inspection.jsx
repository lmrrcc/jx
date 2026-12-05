import {createContext, useCallback, useContext, useDebugValue, useEffect, useEffectEvent,
  useId, useInsertionEffect, useLayoutEffect, useMemo, useReducer, useRef, useState, useSyncExternalStore} from 'react';
import {log} from '../bench.js';

const Scope = createContext('default');
const Tag = createContext('default');

function makeStore(name, value) {
  const initial = Object.freeze({value, revision: 0});
  let current = initial, opened = 0, closed = 0, observed = 0, released = 0;
  const readers = new Set(), observers = new Set();
  return {
    name,
    snapshot: () => current,
    serverSnapshot: () => initial,
    subscribe(listener) {
      if (readers.size >= 8) throw new Error('Too many inspection readers');
      readers.add(listener); opened++;
      return () => { if (readers.delete(listener)) closed++; };
    },
    observe(listener) {
      if (observers.size >= 8) throw new Error('Too many inspection observers');
      observers.add(listener); observed++;
      return () => { if (observers.delete(listener)) released++; };
    },
    publish() {
      current = Object.freeze({value: current.value + 1, revision: current.revision + 1});
      for (const reader of [...readers]) reader();
    },
    notify() { for (const observer of [...observers]) observer('notice'); },
    audit: () => `${name} ${readers.size}/${observers.size} opened ${opened}/${observed} closed ${closed}/${released}`
  };
}

function label(owner, kind, value) {
  if (Error.stackTraceLimit !== globalThis.__benchInitialStackLimit)
    throw new Error('Formatter observed changed diagnostic configuration');
  log(`format ${owner} ${kind}`);
  return `inspect/${owner}/${kind}=${value}`;
}

function useInspectable(owner, initial, source, policy, fault) {
  const scope = useContext(Scope), tag = useContext(Tag);
  const [value, setValue] = useState(() => { log(`initialize state ${owner}`); return initial; });
  const [count, dispatch] = useReducer((previous, amount) => {
    log(`reduce ${owner} ${amount}`); return previous + amount;
  }, initial, seed => { log(`initialize reducer ${owner}`); return seed * 2; });
  const snapshot = useSyncExternalStore(source.subscribe, source.snapshot, source.serverSnapshot);
  const derived = useMemo(() => {
    log(`calculate ${owner} ${value}:${count}:${snapshot.value}:${policy}`);
    return Object.freeze({text: `${value}:${count}:${snapshot.value}:${policy}`,
      width: 20 + value + count + snapshot.value + policy});
  }, [value, count, snapshot, policy]);
  const candidate = Object.assign(() => log(`invoke ${owner} ${policy}`), {revision: policy});
  const callback = useCallback(candidate, [policy]);
  const publishedCallback = useRef(null);
  useLayoutEffect(() => {
    publishedCallback.current = callback;
    log(`callback commit ${owner} ${callback.revision}`);
    return () => { if (publishedCallback.current === callback) publishedCallback.current = null; };
  }, [owner, callback]);
  const [status, setStatus] = useState('pending');
  const [receipt, setReceipt] = useState('none');
  const [geometry, setGeometry] = useState('unmeasured');
  const id = useId();
  const receive = useEffectEvent(message => {
    log(`deliver ${owner} ${policy} ${message}`);
    setReceipt(`${policy}:${message}`);
  });
  useEffect(() => {
    const close = source.observe(message => receive(message));
    log(`observe ${owner} ${source.name}`);
    setStatus(source.name + ' live');
    return () => { close(); log(`release ${owner} ${source.name}`); };
  }, [owner, source]);
  useInsertionEffect(() => {
    const sheet = document.createElement('style');
    sheet.dataset.insertionOwner = 'debug-' + owner;
    sheet.textContent = `#${CSS.escape(id)}[data-width="${derived.width}"]{box-sizing:content-box;width:${derived.width}px;color:rgb(10, 20, 30);}`;
    document.head.appendChild(sheet);
    log(`insert ${owner} ${derived.width}`);
    return () => { sheet.remove(); log(`remove ${owner} ${derived.width}`); };
  }, [id, owner, derived]);
  useLayoutEffect(() => {
    const width = getComputedStyle(document.getElementById(id)).width;
    log(`measure ${owner} ${width}`);
    setGeometry(width);
    return () => log(`unmeasure ${owner} ${width}`);
  }, [id, owner, derived]);

  useDebugValue(value, current => {
    const formatted = label(owner, 'state', current);
    if (fault) throw new Error('Inspection formatter fixture failure');
    return formatted;
  });
  useDebugValue(count, current => label(owner, 'reducer', current));
  useDebugValue(derived, current => label(owner, 'memo', current.text));
  // The native inspector returns a fresh useCallback candidate while replaying
  // hooks. Label the action published by the last real layout commit instead.
  useDebugValue(publishedCallback.current, current => label(owner, 'callback', current.revision));
  useDebugValue(scope, current => label(owner, 'scope', String(current)));
  useDebugValue(tag, current => label(owner, 'tag', String(current)));
  useDebugValue(snapshot, current => label(owner, 'store', current.value + ':' + current.revision));
  useDebugValue(status, current => label(owner, 'effect', current));
  useDebugValue(receipt, current => label(owner, 'event', current));
  useDebugValue(derived, current => label(owner, 'rule', current.width));
  useDebugValue(geometry, current => label(owner, 'layout', current));
  return {owner, id, value, count, derived, scope, tag, status, receipt, geometry,
    increment: () => setValue(previous => previous + 1), dispatch: () => dispatch(3), callback};
}

function Field({editor}) {
  return <section data-testid={editor.owner}>
    <div id={editor.id} data-width={editor.derived.width} data-testid={editor.owner + '-geometry'}>{editor.geometry}</div>
    <p data-testid={editor.owner + '-snapshot'}>{editor.value + ':' + editor.count + ':' + editor.derived.text}</p>
    <p data-testid={editor.owner + '-context'}>{String(editor.scope) + '|' + String(editor.tag)}</p>
    <p data-testid={editor.owner + '-status'}>{editor.status + '|' + editor.receipt}</p>
    <button onClick={editor.increment}>Advance state</button>
    <button onClick={editor.dispatch}>Dispatch action</button>
    <button onClick={editor.callback}>Call callback</button>
  </section>;
}

function Owner({name, source, policy, fault}) {
  const first = useInspectable(name + '-first', 1, source, policy, fault);
  const second = useInspectable(name + '-second', 10, source, policy, fault);
  return <article data-testid={'debug-' + name}>
    <Field editor={first} /><Field editor={second} />
  </article>;
}

export function CombinedDebugInspection() {
  const sources = useMemo(() => ({primary: makeStore('primary', 1), secondary: makeStore('secondary', 10)}), []);
  const [policy, setPolicy] = useState(1), [scope, setScope] = useState('inner');
  const [alternate, setAlternate] = useState(false), [shown, setShown] = useState(true);
  const [fault, setFault] = useState(false);
  const [audit, setAudit] = useState('uninspected');
  return <main>
    <button onClick={() => setPolicy(2)}>Change policy</button>
    <button onClick={() => setScope(null)}>Set null context</button>
    <button onClick={() => setScope('changed')}>Change context</button>
    <button onClick={() => setAlternate(true)}>Switch source</button>
    <button onClick={() => sources.primary.publish()}>Publish primary</button>
    <button onClick={() => sources.secondary.publish()}>Publish secondary</button>
    <button onClick={() => sources.primary.notify()}>Notify primary</button>
    <button onClick={() => sources.secondary.notify()}>Notify secondary</button>
    <button onClick={() => setAudit(sources.primary.audit() + '; ' + sources.secondary.audit())}>Audit sources</button>
    <button onClick={() => setShown(false)}>Close inspected owners</button>
    <button onClick={() => setFault(true)}>Fail formatter</button>
    <button onClick={() => setFault(false)}>Recover formatter</button>
    <p data-testid="debug-source-audit">{audit}</p>
    {shown && <>
      <Scope value="outer"><Tag value="tagged"><Scope value={scope}>
        <Owner name="a" source={alternate ? sources.secondary : sources.primary} policy={policy} fault={fault} />
      </Scope></Tag></Scope>
      <Owner name="b" source={sources.primary} policy={3} fault={false} />
    </>}
  </main>;
}
