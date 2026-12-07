import {Component, Suspense, createContext, use, useCallback, useContext, useDebugValue,
  useEffect, useId, useInsertionEffect, useLayoutEffect, useMemo, useReducer,
  useRef, useState, useSyncExternalStore, useTransition} from 'react';
import {log} from '../bench.js';
import {makeSource, makeTasks} from '../controlled-snapshot-resources.js';

// Native reference: stable parent task ownership and child resources committed by React.
const requests = ['FIRST', 'PEER', 'SUPERSEDED', 'REPLACEMENT', 'UPDATED', 'REMOVED', 'FRESH', 'FAILED', 'RECOVER'];
const Policy = createContext(Object.freeze({name: 'default', delta: 1}));
function useCommitted(name, selection, source) {
  const policy = useContext(Policy), [count, increment] = useReducer((previous, amount) => previous + amount, 0);
  const snapshot = useSyncExternalStore(source.subscribe, source.snapshot, source.serverSnapshot);
  const quote = useMemo(() => Object.freeze({text: `${selection.request}/${policy.name}:${policy.delta}|${selection.amount}|${count}|${snapshot.value}@${snapshot.revision}`,
    width: 20 + policy.delta + Number(selection.amount) + count + snapshot.value}), [selection, policy, count, snapshot]);
  const callback = useCallback(message => log('suspended notify ' + name + ' ' + quote.text + '|' + message), [name, quote]);
  useEffect(() => {
    log('suspended observe ' + name + ' ' + quote.text);
    const close = source.observe(callback);
    return () => { close(); log('suspended unobserve ' + name + ' ' + quote.text); };
  }, [name, source, quote, callback]);
  const id = useId(), [geometry, setGeometry] = useState('unmeasured'), committed = useRef(null);
  useInsertionEffect(() => {
    const sheet = document.createElement('style'); sheet.dataset.insertionOwner = 'suspended-' + name;
    sheet.textContent = `#${CSS.escape(id)}[data-width="${quote.width}"]{box-sizing:content-box;width:${quote.width}px;color:rgb(10,20,30)}`;
    document.head.appendChild(sheet); log('suspended insert ' + name + ' ' + quote.text);
    return () => { sheet.remove(); log('suspended remove ' + name + ' ' + quote.text); };
  }, [id, name, quote]);
  useLayoutEffect(() => {
    const css = getComputedStyle(document.getElementById(id));
    setGeometry(css.width + '|' + css.color); committed.current = quote.text;
    log('suspended layout ' + name + ' ' + quote.text);
    return () => log('suspended unlayout ' + name + ' ' + quote.text);
  }, [id, name, quote]);
  useDebugValue(committed, value => 'suspended/' + name + '=' + value.current);
  return {name, id, quote, geometry, increment: () => increment(1)};
}
function Panel({editor}) {
  return <div id={editor.id} data-testid={editor.name} data-width={editor.quote.width}>
    <p data-testid={editor.name + '-quote'}>{editor.quote.text}</p>
    <p data-testid={editor.name + '-geometry'}>{editor.geometry}</p>
    <button onClick={editor.increment}>Increment {editor.name}</button>
  </div>;
}
function Scene({name, selection, source, display, owner}) {
  const first = useCommitted(name + '-first', selection, source), second = useCommitted(name + '-second', selection, source);
  const outcome = use(selection.operation.consumer.promise);
  if (outcome.request !== selection.request) throw new Error('Mismatched suspended result');
  useEffect(() => { owner.finish(selection.operation); }, [owner, selection]);
  return <section data-testid={'suspended-' + name} style={{display, minWidth: 280}} aria-description={'Selected ' + selection.request}>
    <Panel editor={first}/><Panel editor={second}/>
  </section>;
}
class Boundary extends Component {
  state = {failure: null};
  static getDerivedStateFromError(failure) { return {failure}; }
  render() { return this.state.failure ? <p role="alert">{this.state.failure.message}</p> : this.props.children; }
}
function Scope({name, resources}) {
  const owner = useMemo(() => resources.tasks.owner(name), [resources, name]);
  const [ready, setReady] = useState(false);
  useEffect(() => { owner.activate(); setReady(true); return () => owner.dispose(); }, [owner]);
  const [selection, select] = useReducer((previous, next) => next, null);
  const [draft, setDraft] = useState(name === 'a' ? '1' : '10'), [display, setDisplay] = useState('inline-block');
  const [epoch, setEpoch] = useState(0);
  const [pending, start] = useTransition();
  const next = (request, delta, transition) => {
    if (!/^[0-9]{1,2}$/.test(draft) || Number(draft) > 20) throw new Error('Invalid suspended amount');
    const selected = Object.freeze({request, policy: Object.freeze({name: name === 'a' ? 'alpha' : 'beta', delta}),
      amount: draft, operation: owner.begin(request)});
    log('suspended command ' + request + '|' + selected.policy.name + ':' + delta + '|' + draft);
    if (transition) start(() => select(selected)); else select(selected);
  };
  return <article data-testid={'suspended-scope-' + name} aria-busy={pending}>
    <input aria-label={name + ' request amount'} value={draft} maxLength={2} onChange={event => setDraft(event.target.value)}/>
    <button disabled={!ready} onClick={() => next(name === 'a' ? 'FIRST' : 'PEER', name === 'a' ? 2 : 5, false)}>Mount {name}</button>
    {name === 'a' && <>
      <button onClick={() => next('SUPERSEDED', 4, true)}>Transition old</button>
      <form onSubmit={event => { event.preventDefault(); next('REPLACEMENT', 6, true); }}>
        <button type="submit">Select request</button>
      </form>
      <button onClick={() => next('UPDATED', 7, false)}>Hide urgently</button>
      <button onClick={() => setDisplay('grid')}>Change display</button>
      <button onClick={() => next('REMOVED', 8, true)}>Select removal</button>
      <button onClick={() => next('FRESH', 4, false)}>Mount fresh</button>
      <button onClick={() => next('FAILED', 8, false)}>Select failure</button>
      <button onClick={() => { next('RECOVER', 9, false); setEpoch(previous => previous + 1); }}>Reset alpha</button>
    </>}
    <p data-testid={'suspended-pending-' + name}>{String(pending)}</p>
    {selection && <Policy value={selection.policy}><section key={epoch}><Boundary>
      <Suspense fallback={<p role="status" aria-label={'Loading ' + name} data-testid={'fallback-' + name}>Loading {name}</p>}>
        <Scene name={name} selection={selection} source={resources.source} display={display} owner={owner}/>
      </Suspense>
    </Boundary></section></Policy>}
  </article>;
}
export function CombinedSuspenseHooks() {
  const resources = useMemo(() => ({tasks: makeTasks(), source: makeSource()}), []);
  const [a, setA] = useState(true), [b, setB] = useState(true), [audit, setAudit] = useState('uninspected');
  return <main>
    <button onClick={resources.source.increment}>Publish source</button>
    <button onClick={() => resources.source.notify('probe')}>Notify</button>
    <button onClick={() => setAudit(resources.tasks.audit() + '; ' + resources.source.audit())}>Audit</button>
    <button onClick={() => setA(false)}>Remove alpha</button>
    <button onClick={() => setA(true)}>Restore alpha</button>
    <button onClick={() => { setA(false); setB(false); }}>Close all</button>
    <p data-testid="suspended-audit">{audit}</p>
    {requests.map(request => <span key={request}><button onClick={() => resources.tasks.settle(request)}>Resolve {request}</button>
      <button onClick={() => resources.tasks.settle(request, true)}>Reject {request}</button></span>)}
    {a && <Scope name="a" resources={resources}/>}{b && <Scope name="b" resources={resources}/>}
  </main>;
}
