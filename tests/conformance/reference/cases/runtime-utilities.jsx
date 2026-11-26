import {captureOwnerStack, createElement, Component, useLayoutEffect, useMemo, useState, version} from 'react';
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
function ForwardedDiagnosticOwner() {
  const content = useMemo(() => createElement(DiagnosticOwner, {id: 'forwarded-owner-stack'}), []);
  return <OwnerForwarder box={{packet: {content}}} />;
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
