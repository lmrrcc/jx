import {createContext, startTransition, useCallback, useContext, useDebugValue, useEffect,
  useId, useInsertionEffect, useLayoutEffect, useMemo, useReducer, useRef, useState,
  useSyncExternalStore, useTransition} from 'react';
import {log} from '../bench.js';
import {makeTasks, makeSource, RequestFailure, requests} from '../controlled-snapshot-resources.js';

const PolicyContext = createContext(Object.freeze({name: 'default', delta: 1}));
const SceneContext = createContext(Object.freeze({request: 'default', policy: Object.freeze({name: 'default', delta: 1})}));
const sceneText = scene => scene.request + '/' + scene.policy.name + ':' + scene.policy.delta;

function useSelected(name, initial, tasks, source) {
  const policy = useContext(PolicyContext);
  const [value, setValue] = useState(initial);
  const [count, dispatch] = useReducer((old, amount) => old + amount, initial * 2);
  const [scene, setScene] = useState(() => Object.freeze({request: 'initial', policy}));
  const snapshot = useSyncExternalStore(source.subscribe, source.snapshot, source.serverSnapshot);
  const quote = useMemo(() => {
    const text = `${sceneText(scene)}|${value}:${count}|${snapshot.value}@${snapshot.revision}`;
    log('transition derive ' + name + ' ' + text);
    return Object.freeze({text, width: 20 + value + count + snapshot.value + scene.policy.delta});
  }, [scene, value, count, snapshot]);
  const lifetime = useMemo(() => tasks.owner(name), [tasks, name]);
  const [ready, setReady] = useState(false), [failure, setFailure] = useState('none');
  const [geometry, setGeometry] = useState('unmeasured');
  const [pending, startTransitionAction] = useTransition();
  const committed = useRef(null);
  const id = useId();

  useEffect(() => {
    lifetime.activate(); setReady(true);
    return () => lifetime.dispose();
  }, [lifetime]);
  useEffect(() => {
    const status = `${name}|${pending}|${sceneText(scene)}`;
    log('transition observe ' + status);
    const stop = source.observe(message => log('transition observed ' + status + '|' + message));
    return () => { stop(); log('transition unobserve ' + status); };
  }, [lifetime, source, pending, scene]);
  const start = useCallback(request => {
    const attempt = lifetime.begin(request);
    const selected = Object.freeze({request, policy});
    startTransitionAction(async () => {
      try {
        const outcome = await attempt.consumer.promise;
        if (outcome.request !== request) throw new Error('Mismatched transition result');
        if (!outcome.cancelled && lifetime.owns(attempt)) {
          startTransition(() => { setScene(selected); setFailure('none'); });
          log('transition selected ' + name + ' ' + sceneText(selected));
          lifetime.finish(attempt);
        } else log('transition cancelled ' + name + ' ' + request);
      } catch (error) {
        if (!(error instanceof RequestFailure)) throw error;
        if (lifetime.owns(attempt)) {
          startTransition(() => setFailure('failed ' + error.message));
          log('transition failure ' + name + ' ' + request);
          lifetime.finish(attempt);
        }
      }
    });
  }, [policy, lifetime, startTransitionAction]);
  useInsertionEffect(() => {
    const sheet = document.createElement('style');
    sheet.dataset.insertionOwner = 'transition-' + name;
    sheet.textContent = `#${CSS.escape(id)}[data-width="${quote.width}"]{box-sizing:content-box;width:${quote.width}px;color:rgb(10, 20, 30);}`;
    document.head.appendChild(sheet); log('transition insert ' + name + ' ' + quote.text);
    return () => { sheet.remove(); log('transition remove ' + name + ' ' + quote.text); };
  }, [id, name, quote]);
  useLayoutEffect(() => {
    const observed = getComputedStyle(document.getElementById(id)).width + '|' + pending;
    setGeometry(observed);
    committed.current = Object.freeze({pending, scene: sceneText(scene), quote: quote.text});
    log('transition layout ' + name + ' ' + observed);
    return () => log('transition unlayout ' + name + ' ' + observed);
  }, [id, name, quote, pending]);
  useDebugValue(committed, ref => {
    log('transition format ' + name);
    return 'transition/' + name + '=' + (ref.current === null ? 'uncommitted'
      : `${ref.current.pending}|${ref.current.scene}|${ref.current.quote}`);
  });
  return {name, id, value, count, policy: policy.name + ':' + policy.delta,
    snapshot: snapshot.value + '@' + snapshot.revision, scene, quote, geometry, pending,
    failure, ready, edit: () => setValue(previous => previous + 1), reduce: () => dispatch(3), start};
}

const allowed = name => name === 'a-first' ? ['FIRST', 'UPDATED', 'FAILED', 'RECOVER', 'SUPERSEDED', 'REPLACEMENT']
  : name === 'a-second' ? ['SECOND', 'REMOVED', 'FRESH'] : name === 'b-second' ? ['PEER'] : [];
function Field({editor}) {
  const scene = useContext(SceneContext);
  return <section data-testid={'transition-' + editor.name} aria-busy={editor.pending}>
    <div id={editor.id} data-width={editor.quote.width} style={{marginLeft: scene.policy.delta}}
      data-testid={'transition-' + editor.name + '-geometry'}>{editor.geometry}</div>
    <p data-testid={'transition-' + editor.name + '-value'}>{editor.value + ':' + editor.count}</p>
    <p data-testid={'transition-' + editor.name + '-scene'}>{sceneText(scene)}</p>
    <p data-testid={'transition-' + editor.name + '-quote'}>{editor.quote.text}</p>
    <p data-testid={'transition-' + editor.name + '-policy'}>{editor.policy}</p>
    <p data-testid={'transition-' + editor.name + '-store'}>{editor.snapshot}</p>
    <p data-testid={'transition-' + editor.name + '-pending'}>{editor.pending ? 'pending' : 'idle'}</p>
    <p data-testid={'transition-' + editor.name + '-failure'}>{editor.failure}</p>
    <button onClick={editor.edit}>Edit value</button><button onClick={editor.reduce}>Dispatch action</button>
    <button disabled={editor.pending} onClick={() => log('transition export ' + editor.name + ' ' + sceneText(scene))}>Export scene</button>
    {allowed(editor.name).map(request => <button key={request} disabled={!editor.ready}
      onClick={() => editor.start(request)}>Start {request}</button>)}
  </section>;
}
function Owner({name, tasks, source}) {
  const first = useSelected(name + '-first', 1, tasks, source);
  const second = useSelected(name + '-second', 10, tasks, source);
  return <article data-testid={'transition-owner-' + name}>
    <SceneContext value={first.scene}><Field editor={first}/></SceneContext>
    <SceneContext value={second.scene}><Field editor={second}/></SceneContext>
  </article>;
}
export function CombinedTransitionHooks() {
  const resources = useMemo(() => ({tasks: makeTasks(), source: makeSource()}), []);
  const [policy, setPolicy] = useState(() => Object.freeze({name: 'alpha', delta: 2}));
  const beta = useMemo(() => Object.freeze({name: 'beta', delta: 5}), []);
  const [a, setA] = useState(true), [b, setB] = useState(true), [audit, setAudit] = useState('uninspected');
  return <main>
    <button onClick={() => setPolicy(Object.freeze({name: 'alpha', delta: 4}))}>Change alpha policy</button>
    <button onClick={() => resources.source.increment()}>Publish source</button>
    <button onClick={() => setAudit(resources.tasks.audit() + '; ' + resources.source.audit())}>Audit tasks</button>
    <button onClick={() => resources.source.notify('probe')}>Notify status</button>
    <button onClick={() => setA(false)}>Remove alpha</button><button onClick={() => setA(true)}>Restore alpha</button>
    <button onClick={() => { setA(false); setB(false); }}>Close all</button>
    <p data-testid="transition-audit">{audit}</p>
    <section aria-label="Transition transport controls">{requests.map(request => <div key={request}>
      <button onClick={() => resources.tasks.settle(request, false)}>Resolve {request}</button>
      <button onClick={() => resources.tasks.settle(request, true)}>Reject {request}</button>
    </div>)}</section>
    {a && <PolicyContext value={policy}><Owner name="a" tasks={resources.tasks} source={resources.source}/></PolicyContext>}
    {b && <PolicyContext value={beta}><Owner name="b" tasks={resources.tasks} source={resources.source}/></PolicyContext>}
  </main>;
}
