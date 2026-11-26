// Framework-owned public React availability probe. No JX adapter or private React API.
import * as React from 'react';
import {version as domVersion} from 'react-dom';
import {createRoot, hydrateRoot} from 'root-client';
import {renderToString} from 'react-dom/server.browser';

let root;
let observation;
let originalInput;
const container = document.getElementById('app');

class Boundary extends React.Component {
  state = {failed: false};
  static getDerivedStateFromError() { return {failed: true}; }
  render() {
    return this.state.failed
      ? React.createElement('output', {'data-testid': 'caught'}, 'caught')
      : this.props.children;
  }
}

function Child({fail}) {
  if (fail) throw new Error('public root option control');
  return React.createElement('output', {'data-testid': 'child'}, 'ready');
}

function App() {
  const id = React.useId();
  const [count, setCount] = React.useState(0);
  const [failed, setFailed] = React.useState(false);
  React.useLayoutEffect(() => {
    observation.mounts++;
    return () => { observation.cleanups++; };
  }, []);
  return React.createElement('main', null,
    React.createElement('label', {htmlFor: id}, 'Known prefix'),
    React.createElement('input', {id, defaultValue: 'ready'}),
    React.createElement('button', {onClick: () => React.startTransition(() => setCount(value => value + 1))}, 'Transition update'),
    React.createElement('output', {'data-testid': 'count'}, count),
    React.createElement('button', {onClick: () => setFailed(true)}, 'Trigger caught error'),
    React.createElement(Boundary, null, React.createElement(Child, {fail: failed})));
}

function snapshot() {
  return {
    reactVersion: React.version,
    domVersion,
    rootEntry: __ROOT_CLIENT_ENTRY__,
    environment: process.env.NODE_ENV,
    mode: observation.mode,
    optionReads: [...observation.reads].sort(),
    readOperations: [...observation.readOperations].sort(),
    keyEnumerations: observation.keyEnumerations,
    suppliedOptions: observation.suppliedOptions,
    identifierPrefix: observation.prefix,
    renderedId: container.querySelector('input')?.id ?? null,
    hydratedOriginal: originalInput === null ? null : container.querySelector('input') === originalInput,
    mounts: observation.mounts,
    cleanups: observation.cleanups,
    caught: observation.caught,
    recoverable: observation.recoverable,
    uncaught: observation.uncaught,
    indicatorCalls: observation.indicatorCalls,
    indicatorCleanups: observation.indicatorCleanups,
    childCount: container.childNodes.length
  };
}

globalThis.__rootOptionProbe = {
  start(mode) {
    if (root) throw new Error('The previous root must be unmounted');
    if (mode !== 'createRoot' && mode !== 'hydrateRoot') throw new Error('Unknown root API');
    observation = {
      mode, prefix: 'probe-' + mode + '-', reads: new Set(), readOperations: new Set(), keyEnumerations: 0, suppliedOptions: [],
      mounts: 0, cleanups: 0, caught: [], recoverable: [], uncaught: [],
      indicatorCalls: 0, indicatorCleanups: 0
    };
    const values = {
      identifierPrefix: observation.prefix,
      onCaughtError: (error, info) => observation.caught.push({message: error.message, stack: Boolean(info.componentStack)}),
      onRecoverableError: error => observation.recoverable.push(error.message),
      onUncaughtError: error => observation.uncaught.push(error.message),
      onDefaultTransitionIndicator: () => {
        observation.indicatorCalls++;
        return () => { observation.indicatorCleanups++; };
      },
      // Read availability is observed only; no Server Functions protocol is claimed.
      formState: null
    };
    observation.suppliedOptions = Object.keys(values).sort();
    const read = (operation, property) => {
      if (typeof property === 'string') {
        observation.reads.add(property);
        observation.readOperations.add(operation + ':' + property);
      }
    };
    const options = new Proxy(values, {
      get(target, property, receiver) {
        read('get', property);
        return Reflect.get(target, property, receiver);
      },
      has(target, property) {
        read('has', property);
        return Reflect.has(target, property);
      },
      getOwnPropertyDescriptor(target, property) {
        read('descriptor', property);
        return Reflect.getOwnPropertyDescriptor(target, property);
      },
      ownKeys(target) {
        observation.keyEnumerations++;
        return Reflect.ownKeys(target);
      }
    });
    const app = React.createElement(App);
    if (mode === 'hydrateRoot') {
      container.innerHTML = renderToString(app, {identifierPrefix: observation.prefix});
      originalInput = container.querySelector('input');
      root = hydrateRoot(container, app, options);
    } else {
      originalInput = null;
      root = createRoot(container, options);
      root.render(app);
    }
  },
  snapshot,
  unmount() {
    if (root) { root.unmount(); root = null; }
    return snapshot();
  }
};
