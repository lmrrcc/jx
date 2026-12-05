import {createContext, useCallback, useContext, useEffect, useEffectEvent, useId,
  useInsertionEffect, useLayoutEffect, useMemo, useReducer, useRef, useState, useSyncExternalStore} from 'react';
import {log} from '../bench.js';

function store(name, value) {
  const initial = Object.freeze({value, revision: 0});
  let current = initial, opened = 0, closed = 0, observed = 0, released = 0;
  const readers = new Set(), observers = new Set();
  return {
    snapshot: () => current,
    serverSnapshot: () => initial,
    subscribe(callback) {
      if (readers.size >= 8) throw new Error('Too many fixture readers');
      readers.add(callback); opened++;
      return () => { if (readers.delete(callback)) closed++; };
    },
    observe(callback) {
      if (observers.size >= 8) throw new Error('Too many fixture observers');
      observers.add(callback); observed++;
      return () => { if (observers.delete(callback)) released++; };
    },
    publish() {
      current = Object.freeze({value: current.value + 1, revision: current.revision + 1});
      for (const callback of [...readers]) callback();
    },
    notify(message) { for (const callback of [...observers]) callback(message); },
    audit: () => `${name} ${readers.size}/${observers.size} opened ${opened}/${observed} closed ${closed}/${released}`
  };
}

const Environment = createContext(null);
function signals(name) {
  const listeners = new Set();
  let opened = 0, closed = 0;
  return {
    subscribe(listener) {
      if (listeners.size >= 8) throw new Error('Too many layout listeners');
      listeners.add(listener); opened++;
      return () => { if (listeners.delete(listener)) closed++; };
    },
    emit() { for (const listener of [...listeners]) listener(); },
    audit: () => `${name} ${listeners.size} opened ${opened} closed ${closed}`
  };
}
const computed = id => {
  const element = document.getElementById(id);
  if (!element) throw new Error('Missing insertion target');
  const css = getComputedStyle(element);
  return `${css.width}|${css.color}`;
};

function useEditor(name, label, bias) {
  const environment = useContext(Environment);
  const snapshot = useSyncExternalStore(environment.store.subscribe,
    environment.store.snapshot, environment.store.serverSnapshot);
  const [draft, setDraft] = useState(0);
  const [count, dispatch] = useReducer((previous, amount) => previous + amount, 0);
  const id = useId(), input = useRef(null), installed = useRef(null);
  const width = 20 + environment.step * snapshot.value + bias + draft + count;
  const rule = useMemo(() => Object.freeze({width, color: environment.color}), [width, environment.color]);
  const factory = useCallback(() => {
    const node = document.createElement('style');
    node.dataset.insertionOwner = name;
    node.textContent = `#${CSS.escape(id)}[data-width="${rule.width}"]{box-sizing:content-box;width:${rule.width}px;color:${rule.color};}`;
    document.head.appendChild(node);
    return node;
  }, [id, name, rule]);
  const diagnostic = useEffectEvent(() => log(`diagnostic ${name} ${label} ${rule.width}`));
  const measure = useCallback(() => `${rule.width} ${computed(id)}`, [rule, id]);
  const notification = useEffectEvent(() => log(`layout notice ${name} ${label} ${measure()}`));

  // Declaration order deliberately opposes commit order.
  useLayoutEffect(() => {
    log(`layout ${name} ${measure()} draft=${input.current.value}`);
    return () => log(`layout cleanup ${name} ${rule.width}`);
  }, [measure]);
  useLayoutEffect(() => environment.signals.subscribe(() => notification()), [environment.signals]);
  useEffect(() => {
    log(`passive ${name} ${rule.width} ${computed(id)}`);
    return () => log(`passive cleanup ${name} ${rule.width}`);
  }, [rule]);
  useEffect(() => environment.store.observe(message => log(`notice ${name} ${message} ${computed(id)}`)),
    [environment.store, id, name]);
  useInsertionEffect(() => {
    const sheet = factory();
    installed.current = sheet;
    log(`insert ${name} ${rule.width}`);
    diagnostic();
    return () => {
      sheet.remove();
      if (installed.current === sheet) installed.current = null;
      log(`remove ${name} ${rule.width}`);
    };
  }, [factory]);

  return {draft, setDraft, count, id, input, width,
    queueState() {
      setDraft(previous => previous + 1);
      setDraft(previous => previous + 1);
      log(`queued state ${name} ${draft}`);
    },
    queueReducer() {
      dispatch(environment.step); dispatch(environment.step);
      log(`queued reducer ${name} ${count}`);
    },
    inspect() { log(`handle ${name} ${Boolean(installed.current?.isConnected)} ${computed(id)}`); }
  };
}

function Field({name, label, editor}) {
  return <section data-testid={name}>
    <label htmlFor={editor.id}>{label + ' ' + name}</label>
    <input type="number" min="0" max="20" id={editor.id} ref={editor.input}
      data-width={editor.width} value={String(editor.draft)} onChange={event => editor.setDraft(Number(event.target.value))} />
    <p data-testid={name + '-count'}>{editor.count}</p>
    <p data-testid={name + '-width'}>{editor.width}</p>
    <button onClick={() => editor.queueState()}>Queue state</button>
    <button onClick={() => editor.queueReducer()}>Queue reducer</button>
    <button onClick={() => editor.inspect()}>Inspect rule</button>
  </section>;
}

function Owner({owner, label, bias}) {
  const first = useEditor(owner + '-first', label, bias);
  const second = useEditor(owner + '-second', label, bias);
  return <li data-testid={'style-owner-' + owner}>
    <Field name={owner + '-first'} label={label} editor={first} />
    <Field name={owner + '-second'} label={label} editor={second} />
  </li>;
}

function Scope({owner, label, bias, environment}) {
  return <Environment value={environment}><Owner owner={owner} label={label} bias={bias} /></Environment>;
}

export function CombinedInsertionOwnership() {
  const stores = useMemo(() => ({primary: store('primary', 1), secondary: store('secondary', 10),
    primarySignals: signals('primary'), secondarySignals: signals('secondary')}), []);
  const [step, setStep] = useState(1), [bias, setBias] = useState(0);
  const [alternate, setAlternate] = useState(false), [reversed, setReversed] = useState(false);
  const [shownA, setShownA] = useState(true), [shownB, setShownB] = useState(true);
  const [shownAll, setShownAll] = useState(true);
  const [epoch, setEpoch] = useState(0), [label, setLabel] = useState('Editor');
  const [audit, setAudit] = useState('uninspected');
  const [layoutAudit, setLayoutAudit] = useState('uninspected');
  const selected = useMemo(() => ({store: alternate ? stores.secondary : stores.primary, step,
    signals: alternate ? stores.secondarySignals : stores.primarySignals,
    color: step === 1 ? 'rgb(10, 20, 30)' : 'rgb(40, 50, 60)'}), [stores, alternate, step]);
  const sibling = useMemo(() => ({store: stores.primary, signals: stores.primarySignals, step: 3, color: 'rgb(10, 20, 30)'}), [stores]);
  const outer = useMemo(() => ({store: stores.primary, signals: stores.primarySignals, step: 9, color: 'rgb(40, 50, 60)'}), [stores]);
  const owners = reversed ? ['c', 'b', 'a'] : ['a', 'b', 'c'];
  return <Environment value={outer}><main>
    <button onClick={() => setStep(2)}>Change a policy</button>
    <button onClick={() => setBias(4)}>Change a bias</button>
    <button onClick={() => setLabel('Renamed')}>Rename a</button>
    <button onClick={() => setAlternate(true)}>Switch a source</button>
    <button onClick={() => stores.primary.publish()}>Publish primary</button>
    <button onClick={() => stores.secondary.publish()}>Publish secondary</button>
    <button onClick={() => stores.primary.notify('primary')}>Notify primary</button>
    <button onClick={() => stores.secondary.notify('secondary')}>Notify secondary</button>
    <button onClick={() => stores.primarySignals.emit()}>Signal primary</button>
    <button onClick={() => stores.secondarySignals.emit()}>Signal secondary</button>
    <button onClick={() => setReversed(value => !value)}>Reverse styles</button>
    <button onClick={() => setShownA(value => !value)}>Toggle a</button>
    <button onClick={() => setShownB(value => !value)}>Toggle b</button>
    <button onClick={() => setShownAll(false)}>Clear owners</button>
    <button onClick={() => setEpoch(value => value + 1)}>Replace a key</button>
    <button onClick={() => setAudit(stores.primary.audit() + '; ' + stores.secondary.audit())}>Inspect stores</button>
    <button onClick={() => setLayoutAudit(stores.primarySignals.audit() + '; ' + stores.secondarySignals.audit())}>Inspect layout</button>
    <p data-testid="insertion-audit">{audit}</p>
    <p data-testid="layout-audit">{layoutAudit}</p>
    <ul>{owners.filter(owner => shownAll && (owner !== 'a' || shownA) && (owner !== 'b' || shownB)).map(owner =>
      <Scope key={owner === 'a' ? owner + ':' + epoch : owner} owner={owner}
        label={owner === 'a' ? label : 'Sibling'} bias={owner === 'a' ? bias : 0}
        environment={owner === 'a' ? selected : sibling} />)}</ul>
  </main></Environment>;
}
