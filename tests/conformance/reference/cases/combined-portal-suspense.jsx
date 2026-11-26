import {Suspense, use, useEffect, useLayoutEffect, useRef, useState, useTransition} from 'react';
import {createPortal} from 'react-dom';

const log = value => (globalThis.__benchLog ||= []).push(value);

function SuspendedPortalPanel({gate, input}) {
  const [count, setCount] = useState(0);
  const data = gate === null ? 'initial' : use(gate.value);
  useLayoutEffect(() => {
    if (input.current === null) throw new Error('Missing committed portal input');
    log('suspended-portal-layout:' + data);
    return () => log('suspended-portal-cleanup:' + data);
  }, [data, input]);
  return <section data-testid="suspended-portal-panel">
    <p data-testid="suspended-portal-data">{data}</p>
    <button data-testid="suspended-portal-count" onClick={() => setCount(value => value + 1)}>{count}</button>
    <label htmlFor="suspended-portal-draft">Suspended portal draft</label>
    <input id="suspended-portal-draft" ref={input} defaultValue="initial draft" />
  </section>;
}

export function CombinedPortalSuspense() {
  const [opened, setOpened] = useState(false);
  const [gate, setGate] = useState(null);
  const current = useRef(null);
  const input = useRef(null);
  const [reference, setReference] = useState('uninspected');
  const [pending, startTransition] = useTransition();
  useEffect(() => () => current.current?.finish(), [current]);
  function next(label) {
    current.current?.finish();
    let finish;
    const value = new Promise(resolve => { finish = () => resolve(label); });
    return current.current = {value, finish};
  }
  return <main>
    <button onClick={() => setOpened(true)}>Open suspended portal</button>
    <button onClick={() => { setOpened(false); setGate(null); }}>Close suspended portal</button>
    <button onClick={() => setGate(next('urgent'))}>Load urgent portal data</button>
    <button onClick={() => {
      const value = next('transition');
      startTransition(() => setGate(value));
    }}>Load transition portal data</button>
    <button onClick={() => current.current?.finish()}>Resolve portal data</button>
    <button onClick={() => setReference(input.current === null ? 'cleared' : 'attached')}>Inspect suspended portal ref</button>
    <p data-testid="suspended-portal-ref">{reference}</p>
    <p data-testid="suspended-portal-pending">{pending ? 'pending' : 'idle'}</p>
    {opened ? <Suspense fallback={<p data-testid="suspended-portal-fallback">Loading portal data</p>}>
      {createPortal(<SuspendedPortalPanel gate={gate} input={input} />, document.body)}
    </Suspense> : null}
  </main>;
}
