import {Component, Suspense, createContext, use, useCallback, useContext, useDebugValue,
  useDeferredValue, useEffect, useEffectEvent, useId, useInsertionEffect,
  useLayoutEffect, useMemo, useReducer, useRef, useState, useSyncExternalStore} from 'react';
import {log} from '../bench.js';
import {makeTasks, makeSource, requests} from '../controlled-snapshot-resources.js';

const PolicyContext = createContext(Object.freeze({name: 'default', delta: 1}));
const initialGate = Object.freeze({request: 'initial', operation: null});
const selectionText = selected => `${selected.gate.request}/${selected.policy.name}:${selected.policy.delta}|${selected.value}:${selected.count}|${selected.snapshot.value}@${selected.snapshot.revision}`;
const selectionWidth = selected => 20 + selected.value + selected.count + selected.snapshot.value + selected.policy.delta;

function usePreview(name, initial, tasks, source) {
  const policy = useContext(PolicyContext);
  const [value, setValue] = useState(initial);
  const [count, dispatch] = useReducer((previous, amount) => previous + amount, initial * 2);
  const snapshot = useSyncExternalStore(source.subscribe, source.snapshot, source.serverSnapshot);
  const [gate, setGate] = useState(initialGate);
  const lifetime = useMemo(() => tasks.owner(name), [tasks, name]);
  const [ready, setReady] = useState(false);
  useEffect(() => { lifetime.activate(); setReady(true); return () => lifetime.dispose(); }, [lifetime]);
  const selected = useMemo(() => Object.freeze({gate, policy, value, count, snapshot}), [gate, policy, value, count, snapshot]);
  const deferred = useDeferredValue(selected);
  const committed = useRef(null);
  useDebugValue(committed, current => {
    log('deferred format ' + name);
    return 'deferred/' + name + '=' + (current.current === null ? 'uncommitted'
      : current.current.current + ' => ' + current.current.preview);
  });
  if (deferred.gate.operation !== null) {
    const outcome = use(deferred.gate.operation.consumer.promise);
    if (outcome.request !== deferred.gate.request) throw new Error('Mismatched deferred result');
  }
  const id = useId();
  const [geometry, setGeometry] = useState('unmeasured');
  const action = useCallback(() => log('deferred action ' + name + ' ' + selectionText(deferred)), [name, deferred]);
  const receive = useEffectEvent(message =>
    log('deferred notify ' + name + ' ' + selectionText(selected) + ' => ' + selectionText(deferred) + '|' + message));
  useEffect(() => source.observe(receive), [lifetime, source]);
  useEffect(() => {
    if (deferred.gate.operation !== null) lifetime.finish(deferred.gate.operation);
    log('deferred commit ' + name + ' ' + selectionText(deferred));
    return () => log('deferred uncommit ' + name + ' ' + selectionText(deferred));
  }, [lifetime, deferred]);
  useInsertionEffect(() => {
    const width = selectionWidth(deferred);
    const sheet = document.createElement('style');
    sheet.dataset.insertionOwner = 'deferred-' + name;
    sheet.textContent = `#${CSS.escape(id)}[data-width="${width}"]{box-sizing:content-box;width:${width}px;color:rgb(10, 20, 30);}`;
    document.head.appendChild(sheet); log('deferred insert ' + name + ' ' + selectionText(deferred));
    return () => { sheet.remove(); log('deferred remove ' + name + ' ' + selectionText(deferred)); };
  }, [id, name, deferred]);
  useLayoutEffect(() => {
    const css = getComputedStyle(document.getElementById(id));
    setGeometry(css.width + '|' + css.color);
    committed.current = Object.freeze({current: selectionText(selected), preview: selectionText(deferred)});
    log('deferred layout ' + name + ' ' + selectionText(selected) + ' => ' + selectionText(deferred));
    return () => log('deferred unlayout ' + name);
  }, [id, name, selected, deferred]);
  return {name, id, value, count, current: selectionText(selected), preview: selectionText(deferred),
    width: selectionWidth(deferred), geometry, stale: selected !== deferred, ready,
    edit: () => setValue(previous => previous + 1), reduce: () => dispatch(3), action,
    start(request) { const operation = lifetime.begin(request); setGate(Object.freeze({request, operation})); }};
}
const allowed = name => name === 'a-first' ? ['FIRST', 'UPDATED', 'FAILED', 'RECOVER', 'SUPERSEDED', 'REPLACEMENT']
  : name === 'a-second' ? ['SECOND', 'REMOVED', 'FRESH'] : name === 'b-second' ? ['PEER'] : [];
function Field({editor}) {
  return <section data-testid={'deferred-' + editor.name} aria-busy={editor.stale}>
    <p data-testid={'deferred-' + editor.name + '-value'}>{editor.value + ':' + editor.count}</p>
    <p data-testid={'deferred-' + editor.name + '-current'}>{editor.current}</p>
    <div id={editor.id} data-width={editor.width} data-preview={editor.preview}
      style={{opacity: editor.stale ? 0.5 : 1}} data-testid={'deferred-' + editor.name + '-preview'}>{editor.preview}</div>
    <p data-testid={'deferred-' + editor.name + '-geometry'}>{editor.geometry}</p>
    <button onClick={editor.edit}>Edit value</button><button onClick={editor.reduce}>Dispatch action</button>
    <button onClick={editor.action}>Preview action</button>
    {allowed(editor.name).map(request => <button key={request} disabled={!editor.ready}
      onClick={() => editor.start(request)}>Start {request}</button>)}
  </section>;
}
function Owner({name, tasks, source}) {
  const first = usePreview(name + '-first', 1, tasks, source);
  const second = usePreview(name + '-second', 10, tasks, source);
  return <article data-testid={'deferred-owner-' + name}><Field editor={first}/><Field editor={second}/></article>;
}
class Boundary extends Component {
  state = {error: null};
  static getDerivedStateFromError(error) { return {error}; }
  render() { return this.state.error ? <p role="alert">failed {this.props.name}: {this.state.error.message}</p> : this.props.children; }
}
export function CombinedDeferredHooks() {
  const resources = useMemo(() => ({tasks: makeTasks(), source: makeSource()}), []);
  const [policy, setPolicy] = useState(() => Object.freeze({name: 'alpha', delta: 2}));
  const beta = useMemo(() => Object.freeze({name: 'beta', delta: 5}), []);
  const [a, setA] = useState(true), [b, setB] = useState(true), [epoch, setEpoch] = useState(0);
  const [audit, setAudit] = useState('uninspected');
  return <main>
    <button onClick={() => setPolicy(Object.freeze({name: 'alpha', delta: 4}))}>Change alpha policy</button>
    <button onClick={() => resources.source.increment()}>Publish source</button>
    <button onClick={() => setAudit(resources.tasks.audit() + '; ' + resources.source.audit())}>Audit tasks</button>
    <button onClick={() => resources.source.notify('probe')}>Notify previews</button>
    <button onClick={() => setA(false)}>Remove alpha</button><button onClick={() => setA(true)}>Restore alpha</button>
    <button onClick={() => { setEpoch(previous => previous + 1); setA(true); }}>Reset alpha</button>
    <button onClick={() => { setA(false); setB(false); }}>Close all</button>
    <p data-testid="deferred-audit">{audit}</p>
    <section aria-label="Deferred transport controls">{requests.map(request => <div key={request}>
      <button onClick={() => resources.tasks.settle(request, false)}>Resolve {request}</button>
      <button onClick={() => resources.tasks.settle(request, true)}>Reject {request}</button>
    </div>)}</section>
    {a && <PolicyContext value={policy}><section key={epoch}><Boundary name="alpha">
      <Suspense fallback={<p data-testid="deferred-fallback-a">Waiting alpha</p>}>
        <Owner name="a" tasks={resources.tasks} source={resources.source}/>
      </Suspense></Boundary></section></PolicyContext>}
    {b && <PolicyContext value={beta}><section><Boundary name="beta">
      <Suspense fallback={<p data-testid="deferred-fallback-b">Waiting beta</p>}>
        <Owner name="b" tasks={resources.tasks} source={resources.source}/>
      </Suspense></Boundary></section></PolicyContext>}
  </main>;
}
