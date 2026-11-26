import {createContext, useContext, useLayoutEffect, useMemo, useState} from 'react';
import {createPortal} from 'react-dom';
import {log} from '../bench.js';

const Theme = createContext('outside');

function probeConstructionRetry() {
  let retained;
  let failure = '';
  try { retained = createPortal('probe', {}); }
  catch (error) { failure = error.message; }
  if (failure !== 'Target container is not a DOM element.' || retained !== undefined)
    throw new Error('The failed native portal construction published a value or reported the wrong error');
  retained = createPortal('probe', document.body);
  if (retained == null) throw new Error('The successful retry did not create a native portal');
  return 'failed once;empty=true;retry=retained';
}

function MemoizedPortalChild() {
  const theme = useContext(Theme);
  const [count, setCount] = useState(0);
  const snapshot = theme + ':' + count;
  log('portal-render:' + snapshot);
  useLayoutEffect(() => {
    log('portal-layout:' + snapshot);
    return () => log('portal-cleanup:' + snapshot);
  });
  return <button data-testid="memoized-portal-child"
    onClick={() => setCount(value => value + 1)}>{snapshot}</button>;
}

export function MemoizedPortal() {
  const [opened, setOpened] = useState(false);
  const [duplicate, setDuplicate] = useState(false);
  const [pulse, setPulse] = useState(0);
  const [theme, setTheme] = useState('light');
  const [retry, setRetry] = useState('uninspected');
  const portal = useMemo(() => opened
    ? createPortal(<MemoizedPortalChild />, document.body) : null, [opened]);
  return <main>
    <button onClick={() => setOpened(true)}>Open memoized portal</button>
    <button onClick={() => setOpened(false)}>Close memoized portal</button>
    <button onClick={() => setPulse(value => value + 1)}>Pulse portal parent</button>
    <button onClick={() => setTheme('dark')}>Change memoized portal context</button>
    <button onClick={() => setDuplicate(value => !value)}>Toggle duplicate portal</button>
    <button onClick={() => setRetry(probeConstructionRetry())}>Probe portal construction retry</button>
    <output data-testid="portal-parent-pulse">{pulse}</output>
    <output data-testid="portal-copies">{duplicate ? 'two' : 'one'}</output>
    <output data-testid="portal-retry">{retry}</output>
    <Theme.Provider value={theme}>{portal}{duplicate ? portal : null}</Theme.Provider>
  </main>;
}
