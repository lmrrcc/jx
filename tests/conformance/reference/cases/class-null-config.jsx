import {Component, PureComponent, cloneElement, createElement, useCallback, useState} from 'react';
import {log} from '../bench.js';

function summary(props) {
  if (props === null) return 'null';
  if (props === undefined) return 'undefined';
  return Object.hasOwn(props, 'label') || Object.hasOwn(props, 'note')
    ? 'object:' + props.label + '|' + props.note : 'object:empty';
}

function initialize(peer, props, kind) {
  peer.initialSummary = summary(props);
  peer.state = {count: 0, derived: ''};
  log(kind + ':constructor:' + peer.initialSummary);
}

function derive(props, kind) {
  const value = summary(props);
  log(kind + ':derive:' + value);
  return {derived: value};
}

function output(peer, kind) {
  log(kind + ':render');
  return <article>
    <output data-testid="input-props">{summary(peer.props)}</output>
    <output data-testid="input-constructor">{peer.initialSummary}</output>
    <output data-testid="input-derived">{peer.state.derived}</output>
    <button onClick={() => peer.setState(pending => ({count: pending.count + 1}))}>Increment</button>
    <output data-testid="input-count">{peer.state.count}</output>
  </article>;
}

class EmptyNormal extends Component {
  constructor(props) { super(props); initialize(this, props, 'empty-normal'); }
  static getDerivedStateFromProps(props) { return derive(props, 'empty-normal'); }
  render() { return output(this, 'empty-normal'); }
}
class EmptyPure extends PureComponent {
  constructor(props) { super(props); initialize(this, props, 'empty-pure'); }
  static getDerivedStateFromProps(props) { return derive(props, 'empty-pure'); }
  render() { return output(this, 'empty-pure'); }
}
class DefaultNormal extends Component {
  static defaultProps = {label: 'fallback', note: 'ready'};
  constructor(props) { super(props); initialize(this, props, 'default-normal'); }
  static getDerivedStateFromProps(props) { return derive(props, 'default-normal'); }
  render() { return output(this, 'default-normal'); }
}
class DefaultPure extends PureComponent {
  static defaultProps = {label: 'fallback', note: 'ready'};
  constructor(props) { super(props); initialize(this, props, 'default-pure'); }
  static getDerivedStateFromProps(props) { return derive(props, 'default-pure'); }
  render() { return output(this, 'default-pure'); }
}

function InputObserver({id, element}) {
  const ref = useCallback(instance => {
    const owners = globalThis.__classInputOwners || (globalThis.__classInputOwners = new Map());
    if (instance === null) owners.delete(id); else owners.set(id, instance);
  }, [id]);
  // The original element has already resolved null/undefined config and defaults.
  // Test identity is on the wrapper; it never becomes an authored class prop.
  return <section data-testid={'input-' + id}>{cloneElement(element, {ref})}</section>;
}

export function ClassNullConfig() {
  const [mode, setMode] = useState('null');
  const config = defaults => mode === 'null' ? null : mode === 'undefined' ? undefined
    : mode === 'null-field' && defaults ? {note: null} : {};
  return <main>
    <button onClick={() => setMode('null')}>Use null config</button>
    <button onClick={() => setMode('undefined')}>Use undefined config</button>
    <button onClick={() => setMode('empty')}>Use empty config</button>
    <button onClick={() => setMode('null-field')}>Use explicit null field</button>
    <output data-testid="config-mode">{mode}</output>
    <InputObserver id="empty-normal" element={createElement(EmptyNormal, config(false))} />
    <InputObserver id="empty-pure" element={createElement(EmptyPure, config(false))} />
    <InputObserver id="default-normal" element={createElement(DefaultNormal, config(true))} />
    <InputObserver id="default-pure" element={createElement(DefaultPure, config(true))} />
  </main>;
}
