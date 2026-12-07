import {Component, Suspense, use, useCallback, useDebugValue, useEffect, useId,
  useInsertionEffect, useLayoutEffect, useMemo, useReducer, useRef, useState,
  useSyncExternalStore, useTransition} from 'react';
import {log} from '../bench.js';
import {makeSource} from '../controlled-snapshot-resources.js';

// Independent native consumer of controlled immutable resource replies.
const requests = ['FIRST', 'PEER', 'OLD', 'SELECTED', 'AFTER_STYLE', 'REMOVED', 'FRESH', 'FAILED', 'RECOVER'];
const slots = ['first', 'second'];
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
  const reply = attempt => Object.freeze({request: attempt.request, slot: attempt.slot,
    label: attempt.capture.policy.label, delta: attempt.capture.policy.delta,
    amount: attempt.capture.amount,
    width: 20 + attempt.capture.policy.delta + Number(attempt.capture.amount) + (attempt.slot === 'second' ? 5 : 0),
    margin: attempt.capture.policy.margin ? attempt.capture.policy.delta + (attempt.slot === 'second' ? 1 : 0) : null,
    padding: attempt.capture.policy.margin ? 7 : 9});
  return {
    owner(name, slot) {
      if (!slots.includes(slot)) throw new Error('Invalid resource slot');
      let active = false, current = null;
      const owns = attempt => active && current === attempt;
      const cancel = () => {
        const previous = current; current = null;
        if (previous) previous.consumer.resolve({cancelled: true, receipt: reply(previous)});
      };
      return {
        activate() { if (active || owners >= 4) throw new Error('Duplicate/excess resource owner'); active = true; owners++; },
        begin(request, capture) {
          const key = request + '/' + slot;
          if (!active || !requests.includes(request) || operations.has(key)) throw new Error('Invalid resource request');
          if (!/^[0-9]{1,2}$/.test(capture.amount) || Number(capture.amount) > 20
              || !Number.isInteger(capture.policy.delta) || capture.policy.delta < 1 || capture.policy.delta > 9)
            throw new Error('Invalid captured resource inputs');
          cancel();
          const attempt = {request, slot, capture, transport: gate(), consumer: gate()};
          current = attempt; operations.set(key, attempt);
          attempt.transport.promise.then(receipt => {
            if (owns(attempt)) attempt.consumer.resolve({cancelled: false, receipt});
            else log('resource ignored ' + name + ' ' + key);
          }, failure => {
            if (owns(attempt)) attempt.consumer.reject(failure);
            else log('resource ignored ' + name + ' ' + key);
          });
          log('resource start ' + name + ' ' + key);
          return attempt;
        },
        finish(attempt) { if (current === attempt) current = null; },
        dispose() { if (active) { active = false; owners--; cancel(); } }
      };
    },
    settle(request, slot, failed) {
      const attempt = operations.get(request + '/' + slot);
      if (!attempt || !attempt.transport.pending()) throw new Error('Resource is not pending');
      if (failed) attempt.transport.reject(new Error('rejected ' + request + '/' + slot));
      else attempt.transport.resolve(reply(attempt));
    },
    audit: () => 'owners=' + owners + ';consumers=' + [...operations.values()].filter(value => value.consumer.pending()).length
      + ';transports=' + [...operations.values()].filter(value => value.transport.pending()).length
  };
}

function useReceipt(name, operation, promise, owner, source) {
  const snapshot = useSyncExternalStore(source.subscribe, source.snapshot, source.serverSnapshot);
  const [count, setCount] = useState(0), [total, add] = useReducer((previous, amount) => previous + amount, 0);
  const {receipt} = use(promise);
  if (receipt.request !== operation.request || receipt.slot !== operation.slot) throw new Error('Mismatched resource receipt');
  const view = useMemo(() => Object.freeze({text: `${receipt.request}/${receipt.slot}/${receipt.label}:${receipt.delta}|${receipt.amount}|${count}|${total}|${snapshot.value}@${snapshot.revision}`,
    width: receipt.width + count + total + snapshot.value}), [receipt, count, total, snapshot]);
  const callback = useCallback(message => log('resource notify ' + name + ' ' + view.text + '|' + message), [name, view]);
  useEffect(() => {
    log('resource observe ' + name + ' ' + view.text);
    const close = source.observe(callback);
    return () => { close(); log('resource unobserve ' + name + ' ' + view.text); };
  }, [name, source, view, callback]);
  const id = useId(), [geometry, setGeometry] = useState('unmeasured'), committed = useRef(null);
  useInsertionEffect(() => {
    const sheet = document.createElement('style'); sheet.dataset.insertionOwner = 'resource-' + name;
    sheet.textContent = `#${CSS.escape(id)}[data-width="${view.width}"]{box-sizing:content-box;width:${view.width}px;color:rgb(10,20,30)}`;
    document.head.appendChild(sheet); log('resource insert ' + name + ' ' + view.text);
    return () => { sheet.remove(); log('resource remove ' + name + ' ' + view.text); };
  }, [id, name, view]);
  useLayoutEffect(() => {
    const css = getComputedStyle(document.getElementById(id));
    setGeometry(css.width + '|' + css.color); committed.current = view.text;
    log('resource layout ' + name + ' ' + view.text);
    return () => log('resource unlayout ' + name + ' ' + view.text);
  }, [id, name, view]);
  useDebugValue(committed, value => 'resource/' + name + '=' + value.current);
  useEffect(() => { owner.finish(operation); }, [owner, operation]);
  return {name, id, receipt, view, geometry, increment: () => setCount(previous => previous + 1), add: () => add(3)};
}
function Panel({editor}) {
  const style = {paddingLeft: editor.receipt.padding};
  if (editor.receipt.margin !== null) style.marginLeft = editor.receipt.margin;
  return <section id={editor.id} data-testid={editor.name} data-width={editor.view.width} style={style}
    aria-description={editor.receipt.request + '/' + editor.receipt.slot + '/' + editor.receipt.label}>
    <p data-testid={editor.name + '-quote'}>{editor.view.text}</p>
    <p data-testid={editor.name + '-geometry'}>{editor.geometry}</p>
    <button onClick={editor.increment}>Increment {editor.name}</button>
    <button onClick={editor.add}>Add {editor.name}</button>
  </section>;
}
function Scene({name, selection, owners, source}) {
  const first = useReceipt(name + '-first', selection.first, selection.firstPromise, owners[0], source);
  const second = useReceipt(name + '-second', selection.second, selection.secondPromise, owners[1], source);
  return <section data-testid={'resource-scene-' + name} style={{minWidth: 340}}><Panel editor={first}/><Panel editor={second}/></section>;
}
class Boundary extends Component {
  state = {failure: null};
  static getDerivedStateFromError(failure) { return {failure}; }
  render() { return this.state.failure ? <p role="alert">{this.state.failure.message}</p> : this.props.children; }
}
function Scope({name, resources}) {
  const owners = useMemo(() => slots.map(slot => resources.tasks.owner(name + '-' + slot, slot)), [name, resources]);
  const [ready, setReady] = useState(false);
  useEffect(() => { owners.forEach(owner => owner.activate()); setReady(true); return () => owners.forEach(owner => owner.dispose()); }, [owners]);
  const [policy, setPolicy] = useState(() => Object.freeze({label: name === 'a' ? 'alpha' : 'beta', delta: name === 'a' ? 2 : 5, margin: true}));
  const [draft, setDraft] = useState(name === 'a' ? '1' : '10'), [current, setCurrent] = useState(null), [epoch, setEpoch] = useState(0);
  const [pending, start] = useTransition();
  const select = useCallback((request, transitioned) => {
    const capture = Object.freeze({policy, amount: draft});
    // Validate before starting either of the two bounded operations.
    if (!/^[0-9]{1,2}$/.test(draft) || Number(draft) > 20) throw new Error('Invalid resource amount');
    const first = owners[0].begin(request, capture), second = owners[1].begin(request, capture);
    const selected = Object.freeze({first, second});
    log('resource command ' + request + '|' + policy.label + ':' + policy.delta + '|' + draft);
    if (transitioned) start(() => setCurrent(selected)); else setCurrent(selected);
  }, [owners, policy, draft, start]);
  const selection = useMemo(() => current && Object.freeze({first: current.first, second: current.second,
    firstPromise: current.first.consumer.promise, secondPromise: current.second.consumer.promise}), [current]);
  return <article data-testid={'resource-scope-' + name} aria-busy={pending}>
    <input aria-label={name + ' resource amount'} value={draft} maxLength={2} onChange={event => setDraft(event.target.value)}/>
    <p data-testid={'resource-policy-' + name}>{policy.label + ':' + policy.delta}</p>
    <button disabled={!ready} onClick={() => select(name === 'a' ? 'FIRST' : 'PEER', false)}>Mount {name}</button>
    {name === 'a' && <>
      <button onClick={() => setPolicy(Object.freeze({label: 'alpha', delta: 4, margin: true}))}>Policy old</button>
      <button onClick={() => setPolicy(Object.freeze({label: 'alpha', delta: 6, margin: false}))}>Policy selected</button>
      <button onClick={() => setPolicy(Object.freeze({label: 'alpha', delta: 7, margin: true}))}>Policy styled</button>
      <button onClick={() => select('OLD', true)}>Select old</button>
      <form onSubmit={event => { event.preventDefault(); select('SELECTED', true); }}><button type="submit">Submit resource</button></form>
      <button onClick={() => select('AFTER_STYLE', true)}>Select styled</button>
      <button onClick={() => select('REMOVED', true)}>Select removal</button>
      <button onClick={() => select('FRESH', false)}>Mount fresh</button>
      <button onClick={() => select('FAILED', false)}>Select failure</button>
      <button onClick={() => { select('RECOVER', false); setEpoch(previous => previous + 1); }}>Reset alpha</button>
    </>}
    {selection && <section key={epoch}><Boundary><Suspense fallback={<p role="status" data-testid={'resource-fallback-' + name}>Loading {name}</p>}>
      <Scene name={name} selection={selection} owners={owners} source={resources.source}/>
    </Suspense></Boundary></section>}
  </article>;
}
export function CombinedUseResources() {
  const resources = useMemo(() => ({tasks: makeTasks(), source: makeSource()}), []);
  const [a, setA] = useState(true), [b, setB] = useState(true), [audit, setAudit] = useState('uninspected');
  return <main>
    <button onClick={resources.source.increment}>Publish source</button>
    <button onClick={() => resources.source.notify('probe')}>Notify</button>
    <button onClick={() => setAudit(resources.tasks.audit() + '; ' + resources.source.audit())}>Audit</button>
    <button onClick={() => setA(false)}>Remove alpha</button>
    <button onClick={() => setA(true)}>Restore alpha</button>
    <button onClick={() => { setA(false); setB(false); }}>Close all</button>
    <p data-testid="resource-audit">{audit}</p>
    {requests.flatMap(request => slots.map(slot => <span key={request + '/' + slot}>
      <button onClick={() => resources.tasks.settle(request, slot, false)}>Resolve {request} {slot}</button>
      <button onClick={() => resources.tasks.settle(request, slot, true)}>Reject {request} {slot}</button>
    </span>))}
    {a && <Scope name="a" resources={resources}/>}
    {b && <Scope name="b" resources={resources}/>}
  </main>;
}
