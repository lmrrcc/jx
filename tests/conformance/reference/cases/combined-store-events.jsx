import {createContext, memo, Suspense, use, useContext, useEffect, useEffectEvent, useId, useLayoutEffect, useMemo, useRef, useState, useSyncExternalStore, useTransition} from 'react';
import {log} from '../bench.js';

function createStore(name, value) {
  const initial = Object.freeze({value, revision: 0});
  let current = initial;
  const readers = new Set();
  const observers = new Set();
  let readerOpens = 0, readerCloses = 0, observerOpens = 0, observerCloses = 0;
  return {
    snapshot: () => current,
    serverSnapshot: () => initial,
    subscribe(listener) {
      if (readers.size >= 8) throw new Error('Too many fixture readers');
      readers.add(listener); readerOpens++;
      return () => { if (readers.delete(listener)) readerCloses++; };
    },
    observe(observer) {
      if (observers.size >= 8) throw new Error('Too many fixture observers');
      observers.add(observer); observerOpens++;
      return () => { if (observers.delete(observer)) observerCloses++; };
    },
    increment() {
      current = Object.freeze({value: current.value + 1, revision: current.revision + 1});
      for (const listener of [...readers]) listener();
    },
    notify(message) { for (const observer of [...observers]) observer(message); },
    audit: () => `${name} ${readers.size}/${observers.size} opened ${readerOpens}/${observerOpens} closed ${readerCloses}/${observerCloses}`
  };
}

const Environment = createContext(null);
const StoreEventReader = memo(function StoreEventReader({owner, label}) {
  const environment = useContext(Environment);
  const snapshot = useSyncExternalStore(environment.store.subscribe, environment.store.snapshot, environment.store.serverSnapshot);
  const [draft, setDraft] = useState('');
  const [receipt, setReceipt] = useState('none');
  const notices = useRef(0);
  const id = useId();
  const input = useRef(null);
  const quote = useMemo(() => ({value: environment.policy + ':' + snapshot.value}), [environment.policy, snapshot]);
  const onNotice = useEffectEvent(message => {
    notices.current++;
    const next = `${label}|${quote.value}|${draft}|${notices.current}`;
    setReceipt(next);
    log('notice ' + owner + ' ' + message + ' ' + next);
  });
  useEffect(() => environment.store.observe(message => onNotice(message)), [environment.store]);
  useLayoutEffect(() => {
    log('commit ' + owner + ' ' + quote.value + ' ' + input.current.value);
  }, [quote, draft]);
  if (environment.gate) use(environment.gate.value);
  return <section data-testid={'store-reader-' + owner}>
    <label htmlFor={id}>{label}</label>
    <input id={id} ref={input} value={draft} onChange={event => setDraft(event.target.value)} />
    <p data-testid={'store-snapshot-' + owner}>{snapshot.value + '@' + snapshot.revision}</p>
    <p data-testid={'store-quote-' + owner}>{quote.value}</p>
    <p data-testid={'store-receipt-' + owner}>{receipt}</p>
    <p data-testid={'store-notices-' + owner}>{notices.current}</p>
  </section>;
});

function createGate() {
  let finish;
  const value = new Promise(resolve => { finish = () => resolve('committed'); });
  return {value, finish};
}

export function CombinedStoreEvents() {
  const stores = useMemo(() => ({primary: createStore('primary', 1), secondary: createStore('secondary', 10)}), []);
  const [alternate, setAlternate] = useState(false);
  const [shown, setShown] = useState(true);
  const [epoch, setEpoch] = useState(0);
  const [label, setLabel] = useState('Reader a');
  const [policy, setPolicy] = useState('light');
  const [gate, setGate] = useState(null);
  const outstanding = useRef(null);
  const [audit, setAudit] = useState('uninspected');
  const [pending, startTransition] = useTransition();
  const selected = useMemo(() => ({store: alternate ? stores.secondary : stores.primary, policy, gate}), [stores, alternate, policy, gate]);
  const sibling = useMemo(() => ({store: stores.primary, policy: 'light', gate: null}), [stores]);
  useEffect(() => () => outstanding.current?.finish(), []);
  return <main>
    <button onClick={() => stores.primary.increment()}>Publish primary</button>
    <button onClick={() => stores.secondary.increment()}>Publish secondary</button>
    <button onClick={() => stores.primary.notify('primary')}>Notify primary</button>
    <button onClick={() => stores.secondary.notify('secondary')}>Notify secondary</button>
    <button onClick={() => setPolicy('dark')}>Change policy</button>
    <button onClick={() => setLabel('Renamed a')}>Rename reader</button>
    <button onClick={() => setAlternate(true)}>Switch a to secondary</button>
    <button onClick={() => setEpoch(value => value + 1)}>Replace reader key</button>
    <button onClick={() => setShown(value => !value)}>Toggle reader a</button>
    <button onClick={() => {
      outstanding.current?.finish();
      const next = createGate();
      outstanding.current = next;
      startTransition(() => { setPolicy('amber'); setGate(next); });
    }}>Stage policy</button>
    <button onClick={() => outstanding.current?.finish()}>Commit policy</button>
    <button onClick={() => setAudit(stores.primary.audit() + '; ' + stores.secondary.audit())}>Inspect subscriptions</button>
    <p data-testid="store-audit">{audit}</p>
    <p data-testid="policy-pending">{pending ? 'pending' : 'idle'}</p>
    <Environment.Provider value={selected}>
      <Suspense fallback={<p data-testid="store-fallback">Loading policy</p>}>
        {shown ? <StoreEventReader key={epoch} owner="a" label={label} /> : null}
      </Suspense>
    </Environment.Provider>
    <Environment.Provider value={sibling}><StoreEventReader owner="b" label="Reader b" /></Environment.Provider>
  </main>;
}
