import {createContext, memo, useCallback, useContext, useEffect, useId, useLayoutEffect, useMemo, useReducer, useRef, useState} from 'react';
import {log} from '../bench.js';

const Step = createContext(0);
const Action = memo(function Action({increment}) {
  log('action render');
  return <button onClick={() => increment()}>Increment through memo</button>;
});
function Row({id, label}) {
  const step = useContext(Step);
  const [state, dispatch] = useReducer((previous, change) => change.draft === null
    ? {count: previous.count + change.step, draft: previous.draft, calls: change.calls}
    : {count: previous.count, draft: change.draft, calls: previous.calls}, {count: 0, draft: '', calls: 0});
  const calls = useRef(0);
  const inputId = useId();
  const input = useRef(null);
  const increment = useCallback(() => {
    calls.current++;
    dispatch({step, draft: null, calls: calls.current});
  }, [step]);
  const derived = useMemo(() => ({scaled: state.count * step, draft: state.draft}), [state.count, state.draft, step]);
  useLayoutEffect(() => {
    log('layout ' + id + ' ' + derived.scaled + ' ' + input.current.value);
    return () => log('layout cleanup ' + id + ' ' + derived.scaled);
  }, [derived]);
  useEffect(() => {
    log('callback setup ' + id + ' ' + step);
    return () => log('callback cleanup ' + id + ' ' + step);
  }, [increment]);
  return <li data-testid={'identity-' + id}>
    <label htmlFor={inputId}>{label + ' ' + id}</label>
    <input id={inputId} ref={input} value={state.draft} onChange={event => dispatch({step: 0, draft: event.target.value, calls: 0})} />
    <p data-testid={'count-' + id}>{state.count}</p>
    <p data-testid={'calls-' + id}>{state.calls}</p>
    <p data-testid={'scaled-' + id}>{derived.scaled}</p>
    <Action increment={increment} />
    <button onClick={() => { increment(); increment(); }}>Queue twice</button>
  </li>;
}
export function CombinedReducerIdentity() {
  const [reversed, setReversed] = useState(false);
  const [showA, setShowA] = useState(true);
  const [epoch, setEpoch] = useState(0);
  const [step, setStep] = useState(1);
  const [label, setLabel] = useState('Row');
  const ids = reversed ? ['b', 'a'] : ['a', 'b'];
  return <main>
    <button onClick={() => setReversed(value => !value)}>Reverse rows</button>
    <button onClick={() => setShowA(value => !value)}>Toggle a</button>
    <button onClick={() => setEpoch(value => value + 1)}>Replace a key</button>
    <button onClick={() => setStep(5)}>Change step</button>
    <button onClick={() => setLabel('Renamed')}>Change labels</button>
    <Step value={step}><ul>{ids.filter(id => showA || id !== 'a').map(id =>
      <Row key={id === 'a' ? id + ':' + epoch : id} id={id} label={label} />)}</ul></Step>
  </main>;
}
