import {createContext, useCallback, useContext, useEffect, useEffectEvent, useId,
  useLayoutEffect, useMemo, useReducer, useRef, useState, useSyncExternalStore} from 'react';
import {log} from '../bench.js';

function createStore(name, initialValue) {
  const initial = Object.freeze({value: initialValue, revision: 0});
  let current = initial;
  const readers = new Set(), observers = new Set();
  let opened = 0, closed = 0, observed = 0, released = 0;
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
    increment() {
      current = Object.freeze({value: current.value + 1, revision: current.revision + 1});
      for (const callback of [...readers]) callback();
    },
    notify(message) { for (const callback of [...observers]) callback(message); },
    audit: () => `${name} ${readers.size}/${observers.size} opened ${opened}/${observed} closed ${closed}/${released}`
  };
}

const Environment = createContext(null);

function useEditor(name, label) {
  const {store, step} = useContext(Environment);
  const snapshot = useSyncExternalStore(store.subscribe, store.snapshot, store.serverSnapshot);
  const [draft, setDraft] = useState('');
  const [count, dispatch] = useReducer((previous, delta) => previous + delta, 0);
  const notices = useRef(0);
  const [receipt, setReceipt] = useState('none');
  const id = useId();
  const input = useRef(null);
  const delta = step * snapshot.value;
  const advance = useCallback(() => {
    dispatch(delta);
    setDraft(previous => previous + '!');
  }, [delta]);
  const quote = useMemo(() => ({value: `${label}|${step}|${snapshot.value}|${count}|${draft}`}),
    [label, step, snapshot, count, draft]);
  const notice = useEffectEvent(message => {
    notices.current++;
    setReceipt(quote.value + '|notice=' + notices.current);
    log(`notice ${name} ${message} ${quote.value}`);
  });
  useEffect(() => store.observe(message => notice(message)), [store]);
  useEffect(() => {
    log(`callback setup ${name} ${delta}`);
    return () => log(`callback cleanup ${name} ${delta}`);
  }, [advance]);
  useLayoutEffect(() => {
    log(`layout setup ${name} ${quote.value} dom=${input.current.value}`);
    return () => log(`layout cleanup ${name} ${quote.value}`);
  }, [quote]);
  useEffect(() => {
    log(`passive setup ${name} ${quote.value}`);
    return () => log(`passive cleanup ${name} ${quote.value}`);
  }, [quote]);
  return {draft, setDraft, count, id, input, quote: quote.value, receipt, notices: notices.current, advance};
}

function Field({name, label, editor}) {
  return <section data-testid={name}>
    <label htmlFor={editor.id}>{label + ' ' + name}</label>
    <input id={editor.id} ref={editor.input} value={editor.draft} onChange={event => editor.setDraft(event.target.value)} />
    <p data-testid={name + '-count'}>{editor.count}</p>
    <p data-testid={name + '-quote'}>{editor.quote}</p>
    <p data-testid={name + '-receipt'}>{editor.receipt}</p>
    <p data-testid={name + '-notices'}>{editor.notices}</p>
    <button onClick={() => {
      editor.advance(); editor.advance();
      log(`queued ${name} ${editor.count} ${editor.draft}`);
    }}>Queue two</button>
  </section>;
}

function Owner({owner, label}) {
  const first = useEditor(owner + '-first', label);
  const second = useEditor(owner + '-second', label);
  return <li data-testid={'hook-owner-' + owner}>
    <Field name={owner + '-first'} label={label} editor={first} />
    <Field name={owner + '-second'} label={label} editor={second} />
  </li>;
}

function Scope({owner, label, environment}) {
  return <Environment value={environment}><Owner owner={owner} label={label} /></Environment>;
}

export function CombinedComposedHooks() {
  const stores = useMemo(() => ({primary: createStore('primary', 1), secondary: createStore('secondary', 10)}), []);
  const [step, setStep] = useState(1), [alternate, setAlternate] = useState(false);
  const [reversed, setReversed] = useState(false), [shown, setShown] = useState(true);
  const [epoch, setEpoch] = useState(0), [label, setLabel] = useState('Editor');
  const [audit, setAudit] = useState('uninspected');
  const selected = useMemo(() => ({store: alternate ? stores.secondary : stores.primary, step}), [stores, alternate, step]);
  const sibling = useMemo(() => ({store: stores.primary, step: 3}), [stores]);
  const owners = reversed ? ['b', 'a'] : ['a', 'b'];
  return <main>
    <button onClick={() => setStep(2)}>Change a policy</button>
    <button onClick={() => setAlternate(true)}>Switch a source</button>
    <button onClick={() => stores.primary.increment()}>Publish primary</button>
    <button onClick={() => stores.secondary.increment()}>Publish secondary</button>
    <button onClick={() => stores.primary.notify('primary')}>Notify primary</button>
    <button onClick={() => stores.secondary.notify('secondary')}>Notify secondary</button>
    <button onClick={() => setReversed(value => !value)}>Reverse owners</button>
    <button onClick={() => setShown(value => !value)}>Toggle a</button>
    <button onClick={() => setEpoch(value => value + 1)}>Replace a key</button>
    <button onClick={() => setLabel('Renamed')}>Rename a</button>
    <button onClick={() => setAudit(stores.primary.audit() + '; ' + stores.secondary.audit())}>Inspect hooks</button>
    <p data-testid="composed-audit">{audit}</p>
    <ul>{owners.filter(owner => shown || owner !== 'a').map(owner => <Scope
      key={owner === 'a' ? owner + ':' + epoch : owner} owner={owner}
      label={owner === 'a' ? label : 'Sibling'} environment={owner === 'a' ? selected : sibling} />)}</ul>
  </main>;
}
