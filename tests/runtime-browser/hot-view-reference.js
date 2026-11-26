import * as React from 'react';
import {createRoot} from 'react-dom/client';
import {createPortal} from 'react-dom';

const Theme = React.createContext('outside');
const event = value => (globalThis.hotBindingEvents ||= []).push(value);
function ViewChild() {
  const [count, setCount] = React.useState(0);
  const theme = React.useContext(Theme), snapshot = theme + ':' + count;
  event('render:' + snapshot);
  React.useLayoutEffect(() => {
    (globalThis.hotBindingOwners ||= []).push(React.captureOwnerStack());
    event('layout:' + snapshot);
    return () => event('cleanup:' + snapshot);
  }, []);
  return React.createElement('button', {'data-testid': 'bound-counter', onClick: () => setCount(n => n + 1)}, snapshot);
}
function ViewForwarder({view}) { return view; }
function ViewApplication() {
  const [pulse, setPulse] = React.useState(0);
  const [reverse, setReverse] = React.useState(false);
  const [theme, setTheme] = React.useState('light');
  const retained = React.useMemo(() => {
    const child = React.createElement('section', null, React.createElement(ViewChild));
    return globalThis.hotBindingPortal ? createPortal(child, document.body) : child;
  }, []);
  const first = React.createElement(ViewForwarder, {key: 'first', view: retained});
  const second = React.createElement(ViewForwarder, {key: 'second', view: retained});
  return React.createElement(Theme.Provider, {value: theme}, React.createElement('main', null,
    React.createElement('output', {'data-testid': 'bound-pulse'}, pulse),
    React.createElement('button', {onClick: () => setPulse(n => n + 1)}, 'Pulse binding owner'),
    React.createElement('button', {onClick: () => setReverse(value => !value)}, 'Reverse binding owners'),
    React.createElement('button', {onClick: () => setTheme('dark')}, 'Change binding context'),
    reverse ? [second, first] : [first, second]));
}
export function mountNativeViewFixture() {
  createRoot(document.getElementById('root')).render(React.createElement(React.StrictMode, null, React.createElement(ViewApplication)));
}
