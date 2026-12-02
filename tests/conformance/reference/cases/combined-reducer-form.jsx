import {createContext, useContext, useEffect, useId, useMemo, useReducer, useRef, useState} from 'react';
import {log} from '../bench.js';

const Rules = createContext({name: 'outside', minimum: 1});
const initial = () => ({name: 'Ada', alerts: false, size: 'small', color: 'red', notes: 'initial', submissions: 0, receipt: 'none'});
const quoteOf = draft => [draft.name, draft.alerts ? 'yes' : 'no', draft.size, draft.color].join('|');
function reduce(state, action) {
  switch (action.type) {
    case 'name': return {...state, name: action.value};
    case 'alerts': return {...state, alerts: action.value};
    case 'size': return {...state, size: action.value};
    case 'color': return {...state, color: action.value};
    case 'notes': return {...state, notes: action.value};
    case 'reset': return {...initial(), submissions: state.submissions, receipt: state.receipt};
    case 'submit': return {...state, submissions: state.submissions + 1, receipt: action.policy + '|' + quoteOf(state) + '|' + state.notes};
    default: throw new Error('Unknown form action');
  }
}
function Form() {
  const rules = useContext(Rules);
  const [draft, dispatch] = useReducer(reduce, initial());
  const name = useRef(null);
  const id = useId();
  const valid = draft.name.length >= rules.minimum;
  const quote = useMemo(() => ({text: quoteOf(draft)}), [draft.name, draft.alerts, draft.size, draft.color]);
  useEffect(() => {
    log('quote setup ' + quote.text);
    return () => log('quote cleanup ' + quote.text);
  }, [quote]);
  return <form aria-label="Reducer order" onSubmit={event => {
    event.preventDefault();
    if (valid) dispatch({type: 'submit', policy: rules.name});
    else name.current.focus();
  }}>
    <label htmlFor={id}>Customer</label>
    <input id={id} ref={name} value={draft.name} onChange={event => dispatch({type: 'name', value: event.target.value})} />
    <label><input type="checkbox" checked={draft.alerts} onChange={event => dispatch({type: 'alerts', value: event.target.checked})} />Alerts</label>
    <label><input type="radio" name="size" value="small" checked={draft.size === 'small'} onChange={event => dispatch({type: 'size', value: event.target.value})} />Small</label>
    <label><input type="radio" name="size" value="large" checked={draft.size === 'large'} onChange={event => dispatch({type: 'size', value: event.target.value})} />Large</label>
    <select aria-label="Color" value={draft.color} onChange={event => dispatch({type: 'color', value: event.target.value})}>
      <option value="red">Red</option><option value="blue">Blue</option>
    </select>
    <textarea aria-label="Notes" value={draft.notes} onChange={event => dispatch({type: 'notes', value: event.target.value})} />
    <p data-testid="form-quote">{quote.text}</p>
    <p data-testid="form-policy">{rules.name}</p>
    <p data-testid="form-valid">{valid ? 'ready' : 'name too short'}</p>
    <p data-testid="form-submissions">{draft.submissions}</p>
    <p data-testid="form-receipt">{draft.receipt}</p>
    <button type="submit">Place order</button>
    <button type="button" onClick={() => dispatch({type: 'reset'})}>Reset fields</button>
  </form>;
}
export function CombinedReducerForm() {
  const [strict, setStrict] = useState(false);
  const [visible, setVisible] = useState(true);
  const rules = strict ? {name: 'strict', minimum: 5} : {name: 'normal', minimum: 2};
  return <main>
    <button onClick={() => setStrict(value => !value)}>Change policy</button>
    <button onClick={() => setVisible(value => !value)}>Toggle form</button>
    <Rules value={rules}>{visible ? <Form /> : null}</Rules>
  </main>;
}
