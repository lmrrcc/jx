import {captureOwnerStack, cloneElement, createContext, createElement, Component, useContext, useLayoutEffect, useMemo, useState, version} from 'react';
import {log} from '../bench.js';
import {unstable_batchedUpdates, version as domVersion} from 'react-dom';
import {version as clientVersion} from 'react-dom/client';

function DiagnosticOwner({id}) {
  const [captured, setCaptured] = useState('pending');
  useLayoutEffect(() => {
    setCaptured(typeof captureOwnerStack === 'function' ? captureOwnerStack() : null);
  }, []);
  return <output data-testid={id} title={captured === 'pending' || captured === null ? '' : captured}>
    {captured === 'pending' ? 'pending' : captured === null ? 'absent' : 'present'}
  </output>;
}

function NativeOwner() { return <DiagnosticOwner id="interop-owner-stack" />; }

function OwnerForwarder({box}) { return box.packet.content; }
const outsideOwnerView = createElement(DiagnosticOwner, {id: 'outside-owner-stack'});
const RetainedTheme = createContext('outside');
function RetainedViewChild() {
  const theme = useContext(RetainedTheme);
  const [count, setCount] = useState(0);
  const snapshot = theme + ':' + count;
  log('retained-render:' + snapshot);
  useLayoutEffect(() => {
    log('retained-layout:' + snapshot);
    return () => log('retained-cleanup:' + snapshot);
  });
  return <button data-testid="retained-view-child" onClick={() => setCount(value => value + 1)}>{snapshot}</button>;
}
function RetainedViewOwner() {
  const [pulse, setPulse] = useState(0);
  const [theme, setTheme] = useState('light');
  const retained = useMemo(() => <section><RetainedViewChild /></section>, []);
  return <RetainedTheme.Provider value={theme}><aside>
    <button onClick={() => setPulse(value => value + 1)}>Pulse retained view</button>
    <button onClick={() => setTheme('dark')}>Change retained view context</button>
    <output data-testid="retained-view-pulse">{pulse}</output>
    {retained}{retained}
  </aside></RetainedTheme.Provider>;
}
function ForwardedDiagnosticOwner() {
  const content = useMemo(() => createElement(DiagnosticOwner, {id: 'forwarded-owner-stack'}), []);
  return <OwnerForwarder box={{packet: {content}}} />;
}
function KeyedOwnerCloner({original}) {
  return cloneElement(original, {'data-testid': 'keyed-clone'});
}
function KeyedCloneOwner() {
  const [stack, setStack] = useState('pending');
  const original = useMemo(() => createElement('button', {
    key: 'retained-dom-key', onClick: () => setStack(typeof captureOwnerStack === 'function' ? captureOwnerStack() : null)
  }, 'Capture keyed clone owner'), []);
  return <aside><KeyedOwnerCloner original={original} />
    <output data-testid="keyed-clone-owner" title={stack === null ? '' : stack}>
      {stack === null ? 'absent' : stack === 'pending' ? 'pending' : 'present'}
    </output>
  </aside>;
}
class ClassOwnerForwarder extends Component {
  state = {unused: 0};
  render() { return this.props.box.packet.content; }
}
class ClassForwardedDiagnosticOwner extends Component {
  state = {unused: 0};
  render() {
    const content = <DiagnosticOwner id={this.props.id} />;
    return <ClassOwnerForwarder box={{packet: {content}}} />;
  }
}

function DeepDiagnosticOwner() {
  let nested = <DiagnosticOwner id="deep-owner-stack" />;
  for (let index = 0; index < 48; index++) nested = createElement('div', null, nested);
  return nested;
}

class ClassDiagnosticOwner extends Component {
  state = {unused: 0};
  render() {
    let nested = <DiagnosticOwner id={this.props.id} />;
    for (let index = 0; index < 48; index++) nested = createElement('div', null, nested);
    return nested;
  }
}

export function RuntimeUtilities() {
  const [count, setCount] = useState(0);
  const [result, setResult] = useState('ready');
  return <main>
    <output data-testid="react-version">{version}</output>
    <output data-testid="dom-version">{domVersion}</output>
    <output data-testid="client-version">{clientVersion}</output>
    <DiagnosticOwner id="owner-stack" />
    <DeepDiagnosticOwner />
    <ClassDiagnosticOwner id="class-owner-stack" />
    <ForwardedDiagnosticOwner />
    <ClassForwardedDiagnosticOwner id="class-forwarded-owner-stack" />
    <OwnerForwarder box={{packet: {content: outsideOwnerView}}} />
    <RetainedViewOwner />
    <KeyedCloneOwner />
    <NativeOwner />
    <p role="status" data-testid="batch-result">{count + ':' + result}</p>
    <button onClick={() => {
      const token = {};
      const returned = unstable_batchedUpdates(() => {
        setCount(value => value + 1);
        setCount(value => value + 1);
        return token;
      });
      const empty = unstable_batchedUpdates(() => null);
      setResult(returned === token && empty === null ? 'same' : 'wrong');
    }}>Batch</button>
    <button onClick={() => {
      try {
        unstable_batchedUpdates(() => { throw new Error('batch failed'); });
        setResult('failure swallowed');
      } catch (error) { setResult(error.message); }
    }}>Fail batch</button>
  </main>;
}
