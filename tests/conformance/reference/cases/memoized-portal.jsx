import {createContext, useContext, useLayoutEffect, useMemo, useState} from 'react';
import {createPortal} from 'react-dom';
import {log} from '../bench.js';

const Theme = createContext('outside');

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
  const portal = useMemo(() => opened
    ? createPortal(<MemoizedPortalChild />, document.body) : null, [opened]);
  return <main>
    <button onClick={() => setOpened(true)}>Open memoized portal</button>
    <button onClick={() => setOpened(false)}>Close memoized portal</button>
    <button onClick={() => setPulse(value => value + 1)}>Pulse portal parent</button>
    <button onClick={() => setTheme('dark')}>Change memoized portal context</button>
    <button onClick={() => setDuplicate(value => !value)}>Toggle duplicate portal</button>
    <output data-testid="portal-parent-pulse">{pulse}</output>
    <output data-testid="portal-copies">{duplicate ? 'two' : 'one'}</output>
    <Theme.Provider value={theme}>{portal}{duplicate ? portal : null}</Theme.Provider>
  </main>;
}
