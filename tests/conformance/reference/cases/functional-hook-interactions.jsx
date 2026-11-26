import {createContext, memo, useCallback, useContext, useEffect, useMemo, useReducer, useRef, useState} from 'react';
import {log} from '../bench.js';

const Step = createContext(1);
const Action = memo(function Action({increment}) {
  log('action render');
  return <button onClick={() => increment()}>Increment through memo</button>;
});

function Worker({noise}) {
  const step = useContext(Step);
  const [count, dispatch] = useReducer((value, action) => value + action, 0);
  const increment = useCallback(() => dispatch(step), [step]);
  const derived = useMemo(() => ({count, scaled: count * 10}), [count]);
  const committed = useRef(null);
  useEffect(() => {
    committed.current = increment;
    log('subscription setup ' + step);
    return () => {
      committed.current = null;
      log('subscription cleanup ' + step);
    };
  }, [increment]);
  useEffect(() => {
    log('derived setup ' + derived.count);
    return () => log('derived cleanup ' + derived.count);
  }, [derived]);
  return (
    <section aria-label="Functional worker">
      <p data-testid="hook-count">{count}</p>
      <p data-testid="hook-derived">{derived.scaled}</p>
      <p data-testid="hook-step">{step}</p>
      <p data-testid="hook-noise">{noise}</p>
      <Action increment={increment} />
      <button onClick={() => { increment(); increment(); }}>Queue twice</button>
      <button onClick={() => committed.current()}>Invoke committed callback</button>
    </section>
  );
}

export function FunctionalHookInteractions() {
  const [step, setStep] = useState(1);
  const [noise, setNoise] = useState(0);
  const [visible, setVisible] = useState(true);
  return (
    <main>
      <button onClick={() => setNoise(value => value + 1)}>Unrelated update</button>
      <button onClick={() => setStep(value => value + 1)}>Change step</button>
      <button onClick={() => setVisible(value => !value)}>Toggle worker</button>
      <Step value={step}>{visible ? <Worker noise={noise} /> : null}</Step>
    </main>
  );
}
