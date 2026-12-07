import {Component, createContext, useActionState, useCallback, useContext, useDebugValue,
  useEffect, useEffectEvent, useId, useInsertionEffect, useLayoutEffect, useMemo,
  useReducer, useRef, useState, useSyncExternalStore} from 'react';
import {log} from '../bench.js';
import {makeSource} from '../controlled-snapshot-resources.js';

const requests = ['FIRST', 'SECOND', 'PEER', 'INVALID', 'VALID', 'REMOVED',
  'DISPOSED_QUEUED', 'FRESH', 'FAILED', 'REJECTED_QUEUED', 'RECOVER'];
class RequestFailure extends Error {}
function makeQueueTasks() {
  const operations = new Map();
  let owners = 0;
  const gate = () => {
    let yes, no, pending = true;
    const promise = new Promise((resolve, reject) => { yes = resolve; no = reject; });
    return {promise, pending: () => pending,
      resolve(value) { if (pending) { pending = false; yes(value); } },
      reject(failure) { if (pending) { pending = false; no(failure); } }};
  };
  return {
    owner(name) {
      if (!name) throw new Error('Empty queue owner');
      let period = null;
      const active = () => period !== null && period.active;
      return {
        active,
        activate() {
          if (active() || owners >= 4) throw new Error('Duplicate/excess queue owner');
          period = {active: true, current: null}; owners++;
        },
        begin(request) {
          if (!active()) throw new Error('Queue owner is not mounted');
          if (period.current !== null) throw new Error('React started concurrent queue bodies');
          if (!requests.includes(request) || operations.has(request)) throw new Error('Invalid queue request');
          const owner = period;
          const operation = {period: owner, request, transport: gate(), consumer: gate()};
          owner.current = operation; operations.set(request, operation);
          operation.transport.promise.then(value => {
            if (owner.active && owner.current === operation) operation.consumer.resolve({cancelled: false, request: value});
            else log('queue task ignored ' + name + ' ' + request);
          }, failure => {
            if (owner.active && owner.current === operation) operation.consumer.reject(failure);
            else log('queue task ignored ' + name + ' ' + request);
          });
          log('queue task start ' + name + ' ' + request);
          return operation;
        },
        owns(operation) { return active() && period === operation.period && period.current === operation; },
        finish(operation) { if (period === operation.period && period.current === operation) period.current = null; },
        dispose() {
          if (!active()) return;
          period.active = false; owners--;
          const operation = period.current; period.current = null;
          if (operation !== null) operation.consumer.resolve({cancelled: true, request: operation.request});
        }
      };
    },
    settle(request, failed) {
      const operation = operations.get(request);
      if (!operation) throw new Error('Queue request has not started: ' + request);
      if (!operation.transport.pending()) throw new Error('Queue transport already settled: ' + request);
      if (failed) operation.transport.reject(new RequestFailure('queued rejection ' + request));
      else operation.transport.resolve(request);
    },
    audit: () => 'owners=' + owners + ';consumers=' + [...operations.values()].filter(value => value.consumer.pending()).length
      + ';transports=' + [...operations.values()].filter(value => value.transport.pending()).length
  };
}
const PolicyContext = createContext(Object.freeze({name: 'default', delta: 1}));
const initialResult = Object.freeze({total: 0, receipt: 'initial', valid: true});
const resultText = result => result.total + '|' + result.receipt + '|' + (result.valid ? 'valid' : 'invalid');
function captureAmount(text) {
  if (typeof text !== 'string') throw new Error('Missing action amount');
  if (text.length > 3) throw new Error('Action amount exceeds fixture bound');
  if (!/^-?[0-9]{1,2}$/.test(text)) return Object.freeze({text: 'invalid', value: 0, valid: false});
  const value = Number(text);
  return Object.freeze({text, value, valid: value >= 0 && value <= 20});
}
function useQueue(name, initial, tasks, source) {
  const policy = useContext(PolicyContext);
  const [draft, setDraft] = useState(String(initial));
  const [count, dispatch] = useReducer((previous, amount) => previous + amount, initial * 2);
  const snapshot = useSyncExternalStore(source.subscribe, source.snapshot, source.serverSnapshot);
  const owner = useMemo(() => tasks.owner(name), [tasks, name]);
  const [ready, setReady] = useState(false);
  useEffect(() => { owner.activate(); setReady(true); return () => owner.dispose(); }, [owner]);
  const submit = useCallback(async (previous, data) => {
    const request = data.get('request');
    if (!requests.includes(request)) throw new Error('Invalid queue request');
    if (!owner.active()) { log('action ignored ' + name + ' ' + request); return previous; }
    const amount = captureAmount(data.get('amount'));
    const receipt = `${request}/${policy.name}:${policy.delta}|${amount.text}:${count}|${snapshot.value}@${snapshot.revision}`;
    log(`action begin ${name} previous=${previous.total} ${receipt}`);
    const operation = owner.begin(request);
    try {
      const outcome = await operation.consumer.promise;
      if (outcome.cancelled || !owner.owns(operation)) { log('action cancelled ' + name + ' ' + request); return previous; }
      const total = amount.valid ? previous.total + amount.value + policy.delta + count + snapshot.value : previous.total;
      const next = Object.freeze({total, receipt, valid: amount.valid});
      log('action finish ' + name + ' ' + resultText(next));
      return next;
    } finally { owner.finish(operation); }
  }, [owner, name, policy, count, snapshot]);
  const [result, action, pending] = useActionState(submit, initialResult);
  const receipt = useMemo(() => Object.freeze({result, text: resultText(result), width: 20 + result.total + (result.valid ? 0 : 7)}), [result]);
  const id = useId();
  const [geometry, setGeometry] = useState('unmeasured');
  const committed = useRef(null);
  useDebugValue(committed, current => {
    log('action format ' + name);
    return 'action/' + name + '=' + (current.current ?? 'uncommitted');
  });
  const receive = useEffectEvent(message => log(`action notify ${name} ${pending}|${receipt.text}|${message}`));
  useEffect(() => source.observe(receive), [owner, source]);
  useEffect(() => {
    log(`action observe ${name} ${pending}|${receipt.text}`);
    const close = source.observe(message => log(`action status ${name} ${pending}|${receipt.text}|${message}`));
    return () => { close(); log(`action unobserve ${name} ${pending}|${receipt.text}`); };
  }, [owner, source, receipt, pending]);
  const exportReceipt = useCallback(() => log('action export ' + name + ' ' + receipt.text), [name, receipt]);
  useInsertionEffect(() => {
    const sheet = document.createElement('style');
    sheet.dataset.insertionOwner = 'action-' + name;
    sheet.textContent = `#${CSS.escape(id)}[data-width="${receipt.width}"]{box-sizing:content-box;width:${receipt.width}px;color:rgb(10, 20, 30);}`;
    document.head.appendChild(sheet); log('action insert ' + name + ' ' + receipt.text);
    return () => { sheet.remove(); log('action remove ' + name + ' ' + receipt.text); };
  }, [id, name, receipt]);
  useLayoutEffect(() => {
    const css = getComputedStyle(document.getElementById(id));
    setGeometry(css.width + '|' + css.color);
    log('action measure ' + name + ' ' + receipt.text);
    return () => log('action unmeasure ' + name);
  }, [id, name, receipt]);
  useLayoutEffect(() => { committed.current = pending + '|' + receipt.text; }, [pending, receipt]);
  return {name, id, draft, count, current: `${policy.name}:${policy.delta}|${snapshot.value}@${snapshot.revision}`,
    result, action, pending, receipt, geometry, ready,
    edit(text) { if (text.length > 3) throw new Error('Draft exceeds fixture bound'); setDraft(text); },
    reduce: () => dispatch(3), exportReceipt};
}
const allowed = name => name === 'a-first' ? ['FIRST', 'SECOND', 'INVALID', 'VALID', 'FAILED', 'REJECTED_QUEUED', 'RECOVER']
  : name === 'a-second' ? ['REMOVED', 'DISPOSED_QUEUED', 'FRESH'] : name === 'b-second' ? ['PEER'] : [];
function Field({editor}) {
  const valid = editor.receipt.result.valid;
  return <form action={editor.action} data-testid={'action-' + editor.name} aria-busy={editor.pending}>
    <label htmlFor={editor.id + '-field'}>{editor.name + ' amount'}</label>
    <input id={editor.id + '-field'} name="amount" value={editor.draft} maxLength={3}
      aria-invalid={!valid} aria-describedby={valid ? null : editor.id + '-error'}
      onChange={event => editor.edit(event.target.value)}/>
    {valid ? null : <p id={editor.id + '-error'} data-testid={'action-' + editor.name + '-error'}>Amount must be between 0 and 20</p>}
    <p data-testid={'action-' + editor.name + '-draft'}>{editor.draft + ':' + editor.count}</p>
    <p data-testid={'action-' + editor.name + '-current'}>{editor.current}</p>
    <div id={editor.id} data-width={editor.receipt.width} data-testid={'action-' + editor.name + '-result'}
      style={valid ? {marginLeft: editor.receipt.result.total} : {}}>{editor.receipt.text}</div>
    <p data-testid={'action-' + editor.name + '-geometry'}>{editor.geometry}</p>
    <button type="button" onClick={editor.reduce}>Dispatch draft</button>
    <button type="button" disabled={editor.pending || !valid} onClick={editor.exportReceipt}>Export receipt</button>
    {allowed(editor.name).map(request => <button key={request} type="submit" name="request" value={request}
      disabled={!editor.ready}>Queue {request}</button>)}
  </form>;
}
function Owner({name, tasks, source}) {
  const first = useQueue(name + '-first', 1, tasks, source);
  const second = useQueue(name + '-second', 10, tasks, source);
  return <article data-testid={'action-owner-' + name}><Field editor={first}/><Field editor={second}/></article>;
}
class Boundary extends Component {
  state = {error: null};
  static getDerivedStateFromError(error) { return {error}; }
  render() { return this.state.error ? <p role="alert">failed {this.props.name}: {this.state.error.message}</p> : this.props.children; }
}
export function CombinedActionHooks() {
  const resources = useMemo(() => ({tasks: makeQueueTasks(), source: makeSource()}), []);
  const [policy, setPolicy] = useState(() => Object.freeze({name: 'alpha', delta: 2}));
  const beta = useMemo(() => Object.freeze({name: 'beta', delta: 5}), []);
  const [a, setA] = useState(true), [b, setB] = useState(true), [epoch, setEpoch] = useState(0);
  const [audit, setAudit] = useState('uninspected');
  return <main>
    <button onClick={() => setPolicy(Object.freeze({name: 'alpha', delta: 4}))}>Change alpha policy</button>
    <button onClick={() => resources.source.increment()}>Publish source</button>
    <button onClick={() => resources.source.notify('probe')}>Notify receipts</button>
    <button onClick={() => setAudit(resources.tasks.audit() + '; ' + resources.source.audit())}>Audit tasks</button>
    <button onClick={() => setA(false)}>Remove alpha</button><button onClick={() => setA(true)}>Restore alpha</button>
    <button onClick={() => { setEpoch(previous => previous + 1); setA(true); }}>Reset alpha</button>
    <button onClick={() => { setA(false); setB(false); }}>Close all</button>
    <p data-testid="action-audit">{audit}</p>
    <section aria-label="Queue transport controls">{requests.map(request => <div key={request}>
      <button onClick={() => resources.tasks.settle(request, false)}>Resolve {request}</button>
      <button onClick={() => resources.tasks.settle(request, true)}>Reject {request}</button>
    </div>)}</section>
    {a && <PolicyContext value={policy}><section key={epoch}><Boundary name="alpha">
      <Owner name="a" tasks={resources.tasks} source={resources.source}/>
    </Boundary></section></PolicyContext>}
    {b && <PolicyContext value={beta}><section><Boundary name="beta">
      <Owner name="b" tasks={resources.tasks} source={resources.source}/>
    </Boundary></section></PolicyContext>}
  </main>;
}
