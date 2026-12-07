import {Component, createContext, useCallback, useContext, useDebugValue, useEffect, useEffectEvent,
  useId, useInsertionEffect, useLayoutEffect, useMemo, useReducer, useRef, useState, useTransition, useOptimistic} from 'react';
import {log} from '../bench.js';
import {makeSource} from '../controlled-snapshot-resources.js';

const requests = ['FIRST', 'SECOND', 'PEER', 'HANDLED', 'REMOVED', 'FRESH', 'FAILED', 'RECOVER'];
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
  return {
    owner(name) {
      let period = null;
      const active = () => period !== null && period.active;
      const owns = operation => active() && period === operation.period && period.current.get(operation.request) === operation;
      return {
        owns,
        activate() {
          if (active() || owners >= 4) throw new Error('Duplicate/excess optimistic owner');
          period = {active: true, current: new Map()}; owners++;
        },
        begin(request) {
          if (!active() || period.current.size >= 2 || !requests.includes(request) || operations.has(request))
            throw new Error('Invalid optimistic operation');
          const operation = {period, request, consumer: gate(), transport: gate()};
          period.current.set(request, operation); operations.set(request, operation);
          operation.transport.promise.then(value => {
            if (owns(operation)) operation.consumer.resolve({cancelled: false, request: value});
            else log('optimistic ignored ' + name + ' ' + request);
          }, failure => {
            if (owns(operation)) operation.consumer.reject(failure);
            else log('optimistic ignored ' + name + ' ' + request);
          });
          log('optimistic task start ' + name + ' ' + request);
          return operation;
        },
        finish(operation) {
          if (period === operation.period && period.current.get(operation.request) === operation)
            period.current.delete(operation.request);
        },
        dispose() {
          if (!active()) return;
          period.active = false; owners--;
          const previous = [...period.current.values()]; period.current.clear();
          for (const operation of previous) operation.consumer.resolve({cancelled: true, request: operation.request});
        }
      };
    },
    settle(request, failed = false) {
      const operation = operations.get(request);
      if (!operation || !operation.transport.pending()) throw new Error('No pending optimistic transport');
      if (failed) operation.transport.reject(new RequestFailure('optimistic rejection ' + request));
      else operation.transport.resolve(request);
    },
    audit: () => `owners=${owners};consumers=${[...operations.values()].filter(value => value.consumer.pending()).length};transports=${[...operations.values()].filter(value => value.transport.pending()).length}`
  };
}
const Policy = createContext(Object.freeze({name: 'default', base: 0, delta: 1}));
const itemText = items => items.map(item => item.request + ':' + item.amount).join(',');
function useProjection(name, initial, resources) {
  const policy = useContext(Policy);
  const [draft, setDraft] = useState(String(initial));
  const [confirmed, setConfirmed] = useState(initial);
  const [count, dispatch] = useReducer((previous, amount) => previous + amount, initial * 2);
  const [receipts, setReceipts] = useState([]);
  const [failure, setFailure] = useState('');
  const owner = useMemo(() => resources.tasks.owner(name), [resources, name]);
  const [ready, setReady] = useState(false);
  useEffect(() => { owner.activate(); setReady(true); return () => owner.dispose(); }, [owner]);
  const base = useMemo(() => Object.freeze({
    total: policy.base + confirmed + count + receipts.reduce((sum, receipt) => sum + receipt.amount, 0),
    items: receipts
  }), [policy, confirmed, count, receipts]);
  const [projection, add] = useOptimistic(base, (previous, receipt) => {
    // Pure replay: authoritative confirmation may already contain this operation.
    if (previous.items.some(item => item.request === receipt.request)) return previous;
    return Object.freeze({total: previous.total + receipt.amount, items: Object.freeze([...previous.items, receipt])});
  });
  const [pending, start] = useTransition();
  const items = itemText(projection.items), confirmedItems = itemText(base.items);
  const view = useMemo(() => Object.freeze({total: projection.total, items, rows: projection.items,
    confirmedItems}), [projection.total, items, confirmedItems]);
  const execute = useCallback((request, amount) => {
    if (!requests.includes(request) || typeof amount !== 'string' || !/^[0-9]{1,2}$/.test(amount)
      || Number(amount) > 20) throw new Error('Invalid optimistic submission');
    const receipt = Object.freeze({request, amount: Number(amount) + policy.delta});
    log(`optimistic submit ${name} ${request}/${policy.name}:${policy.delta}|${amount}`);
    start(async () => {
      const operation = owner.begin(request);
      add(receipt);
      try {
        const outcome = await operation.consumer.promise;
        if (outcome.cancelled || !owner.owns(operation)) { log('optimistic cancelled ' + name + ' ' + request); return; }
        setReceipts(previous => previous.some(item => item.request === request) ? previous : Object.freeze([...previous, receipt]));
        log('optimistic confirmed ' + name + ' ' + request);
      } catch (error) {
        if (!(error instanceof RequestFailure) || request !== 'HANDLED') throw error;
        if (owner.owns(operation)) setFailure(error.message);
        log('optimistic handled ' + name + ' ' + request);
      } finally { owner.finish(operation); }
    });
  }, [owner, name, policy, start, add]);
  const diagnostic = `${base.total}=>${view.total}|${pending}|${view.items}`;
  const id = useId(), [geometry, setGeometry] = useState('unmeasured');
  const target = view.rows.length ? view.rows.at(-1).request : 'base';
  const phase = target === 'base' || base.items.some(item => item.request === target) ? 'confirmed' : 'provisional';
  const targetId = id + '-' + target;
  useInsertionEffect(() => {
    const sheet = document.createElement('style');
    sheet.dataset.insertionOwner = 'optimistic-' + name;
    sheet.textContent = `#${CSS.escape(targetId)}[data-width="${20 + view.total}"]{box-sizing:content-box;width:${20 + view.total}px;color:rgb(10, 20, 30);}`;
    document.head.appendChild(sheet); log('optimistic insert ' + name + ' ' + view.total + '|' + view.items);
    return () => { sheet.remove(); log('optimistic remove ' + name + ' ' + view.total + '|' + view.items); };
  }, [name, targetId, view]);
  useLayoutEffect(() => {
    const node = document.getElementById(targetId), css = getComputedStyle(node);
    const observed = target + '|' + phase + '|' + css.width + '|' + css.color;
    setGeometry(observed); log('optimistic measure ' + name + ' ' + observed);
    return () => log('optimistic unmeasure ' + name + ' ' + observed);
  }, [name, targetId, target, phase, view]);
  const committed = useRef(null);
  useLayoutEffect(() => { committed.current = diagnostic; }, [diagnostic]);
  useDebugValue(committed, current => 'optimistic/' + name + '=' + current.current);
  const receive = useEffectEvent(message => log(`optimistic notify ${name} ${diagnostic}|${message}`));
  useEffect(() => resources.source.observe(receive), [owner, resources]);
  useEffect(() => {
    log('optimistic observe ' + name + ' ' + diagnostic);
    const close = resources.source.observe(message => log(`optimistic status ${name} ${diagnostic}|${message}`));
    return () => { close(); log('optimistic unobserve ' + name + ' ' + diagnostic); };
  }, [name, view, diagnostic, resources]);
  const exportProjection = useCallback(() => log('optimistic export ' + name + ' ' + view.total + '|' + view.items), [name, view]);
  return {name, id, target, geometry, draft, setDraft, count, confirmed, base, view, pending, ready,
    diagnostic, failure, execute, exportProjection,
    confirm: () => setConfirmed(previous => previous + 5), reduce: () => dispatch(3)};
}
function Field({editor}) {
  const allowed = editor.name === 'a-first' ? ['FIRST', 'SECOND', 'HANDLED', 'FAILED', 'RECOVER']
    : editor.name === 'a-second' ? ['REMOVED', 'FRESH'] : editor.name === 'b-second' ? ['PEER'] : [];
  const [request, setRequest] = useState(allowed[0] ?? 'FIRST');
  return <form data-testid={'optimistic-' + editor.name} aria-busy={editor.pending}
    aria-description={'Projection ' + editor.view.total} onSubmit={event => {
    event.preventDefault();
    editor.execute(request, editor.draft);
  }}>
    <label>{editor.name + ' amount'}<input name="amount" maxLength={2} value={editor.draft} onChange={event => editor.setDraft(event.target.value)}/></label>
    <p data-testid={'optimistic-' + editor.name + '-draft'}>{editor.draft + ':' + editor.count + ':' + editor.confirmed}</p>
    <p data-testid={'optimistic-' + editor.name + '-base'}>{editor.base.total + '|' + itemText(editor.base.items)}</p>
    <p data-testid={'optimistic-' + editor.name + '-projection'}>{editor.view.total + '|' + editor.view.items}</p>
    <p data-testid={'optimistic-' + editor.name + '-diagnostic'}>{editor.diagnostic}</p>
    <p data-testid={'optimistic-' + editor.name + '-failure'}>{editor.failure}</p>
    <p data-testid={'optimistic-' + editor.name + '-geometry'}>{editor.geometry}</p>
    <div style={{marginLeft: editor.view.total, ...(editor.pending ? {paddingLeft: 7} : {})}}
      data-testid={'optimistic-' + editor.name + '-style'}>
      <p id={editor.id + '-base'} data-width={20 + editor.view.total} data-testid={'optimistic-' + editor.name + '-row-base'}>Current base {editor.base.total}</p>
      {editor.view.rows.map(row => <p key={row.request} id={editor.id + '-' + row.request}
        data-width={20 + editor.view.total} data-testid={'optimistic-' + editor.name + '-row-' + row.request}
        data-phase={editor.base.items.some(item => item.request === row.request) ? 'confirmed' : 'provisional'}>{row.request + ':' + row.amount}</p>)}
    </div>
    <button type="button" onClick={editor.confirm}>Confirm base</button>
    <button type="button" onClick={editor.reduce}>Reduce base</button>
    <button type="button" disabled={editor.pending || editor.view.total > 55} onClick={editor.exportProjection}>Export projection</button>
    {allowed.length > 0 && <><select aria-label={editor.name + ' request'} name="request" value={request}
      onChange={event => setRequest(event.target.value)}>{allowed.map(value => <option key={value} value={value}>{value}</option>)}</select>
      <button type="submit" disabled={!editor.ready}>Queue {request}</button></>}
  </form>;
}
function Owner({name, resources}) {
  const first = useProjection(name + '-first', 1, resources), second = useProjection(name + '-second', 10, resources);
  return <article data-testid={'optimistic-owner-' + name}><Field editor={first}/><Field editor={second}/></article>;
}
class Boundary extends Component {
  state = {failure: null};
  static getDerivedStateFromError(failure) { return {failure}; }
  render() { return this.state.failure ? <p role="alert">{'failed ' + this.props.name + ': ' + this.state.failure.message}</p> : this.props.children; }
}
export function CombinedOptimisticHooks() {
  const resources = useMemo(() => ({tasks: makeTasks(), source: makeSource()}), []);
  const [alpha, setAlpha] = useState(() => Object.freeze({name: 'alpha', base: 10, delta: 2}));
  const beta = useMemo(() => Object.freeze({name: 'beta', base: 100, delta: 5}), []);
  const [a, setA] = useState(true), [b, setB] = useState(true), [epoch, setEpoch] = useState(0), [audit, setAudit] = useState('uninspected');
  return <main>
    <button onClick={() => setAlpha(Object.freeze({name: 'alpha', base: 20, delta: 4}))}>Change policy</button>
    <button onClick={() => setAlpha(Object.freeze({name: 'alpha', base: 30, delta: 4}))}>Advance base</button>
    <button onClick={() => resources.source.notify('probe')}>Notify</button>
    <button onClick={() => setAudit(resources.tasks.audit() + '; ' + resources.source.audit())}>Audit</button>
    <button onClick={() => setA(false)}>Remove alpha</button>
    <button onClick={() => setA(true)}>Restore alpha</button>
    <button onClick={() => { setEpoch(previous => previous + 1); setA(true); }}>Reset alpha</button>
    <button onClick={() => { setA(false); setB(false); }}>Close all</button>
    <p data-testid="optimistic-audit">{audit}</p>
    {requests.map(request => <div key={request}><button onClick={() => resources.tasks.settle(request)}>Resolve {request}</button>
      <button onClick={() => resources.tasks.settle(request, true)}>Reject {request}</button></div>)}
    {a && <Policy value={alpha}><section key={epoch}><Boundary name="alpha"><Owner name="a" resources={resources}/></Boundary></section></Policy>}
    {b && <Policy value={beta}><section><Boundary name="beta"><Owner name="b" resources={resources}/></Boundary></section></Policy>}
  </main>;
}
