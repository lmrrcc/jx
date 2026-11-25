import {Component, cloneElement, createRef, useMemo, useRef, useState} from 'react';

function ClonedFunction({label, children, ref}) {
  const [count, setCount] = useState(0);
  return <section data-testid="cloned-function" ref={ref}>
    <output>{label + ':' + count}</output>{children}
    <button onClick={() => setCount(value => value + 1)}>Increment functional clone</button>
  </section>;
}

class ClonedClass extends Component {
  state = {count: 0};
  render() {
    return <section data-testid="cloned-class">
      <output>{this.props.label + ':' + this.state.count}</output>{this.props.children}
      <button onClick={() => this.setState(pending => ({count: pending.count + 1}))}>Increment class clone</button>
    </section>;
  }
}

export function ComponentClones() {
  const [label, setLabel] = useState('before'), [changedChildren, setChildren] = useState(false);
  const [reset, setReset] = useState(false), [refMode, setRefMode] = useState(0), [inspection, inspect] = useState('none');
  const primaryDom = useRef(null), alternateDom = useRef(null);
  const primaryClass = useMemo(() => createRef(), []), alternateClass = useMemo(() => createRef(), []);
  const remembered = useRef(null);
  const originalChildren = <span data-testid="clone-children">base children</span>;
  const nextChildren = changedChildren ? <strong data-testid="clone-children">replacement children</strong> : originalChildren;
  const activeDom = refMode === 0 ? primaryDom : refMode === 1 ? alternateDom : null;
  const activeClass = refMode === 0 ? primaryClass : refMode === 1 ? alternateClass : null;
  const originalFunction = <ClonedFunction key="functional-stable" label="before" ref={primaryDom}>{originalChildren}</ClonedFunction>;
  const functionCopy = cloneElement(originalFunction, {label, ref: activeDom, ...(reset ? {key: 'functional-reset'} : {})}, nextChildren);
  const originalClass = <ClonedClass key="class-stable" label="before" ref={primaryClass}>{originalChildren}</ClonedClass>;
  const classCopy = cloneElement(originalClass, {label, ...(reset || refMode !== 0 ? {ref: activeClass} : {}),
    ...(reset ? {key: 'class-reset'} : {})}, nextChildren);
  return <main>
    <p data-testid="clone-original">{originalFunction.props.label + ':' + originalFunction.key + ';' + originalClass.props.label + ':' + originalClass.key}</p>
    <p data-testid="clone-inspection">{inspection}</p>
    <p data-testid="clone-keys">{functionCopy.key + ';' + classCopy.key}</p>
    <button onClick={() => { remembered.current = primaryClass.current; inspect('remembered'); }}>Remember cloned class</button>
    <button onClick={() => setLabel('after')}>Change clone props</button>
    <button onClick={() => setChildren(true)}>Replace clone children</button>
    <button onClick={() => setRefMode(1)}>Switch cloned refs</button>
    <button onClick={() => setRefMode(2)}>Remove cloned refs</button>
    <button onClick={() => setRefMode(0)}>Restore cloned refs</button>
    <button onClick={() => setReset(true)}>Reset cloned keys</button>
    <button onClick={() => inspect((primaryDom.current !== null) + ',' + (alternateDom.current !== null)
      + ',' + (primaryClass.current !== null) + ',' + (alternateClass.current !== null)
      + ',' + (remembered.current === (activeClass === null ? null : activeClass.current)))}>Inspect clone refs</button>
    {functionCopy}{classCopy}
  </main>;
}
