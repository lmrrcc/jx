import {createContext, use, useContext, useReducer, useState} from 'react';

// Equal defaults deliberately do not imply equal descriptor identity.
const Primary = createContext('same'), Independent = createContext('same');
const show = value => value === null ? '<null>' : value;
function Reader({name, enabled}) {
  const stable = useContext(Primary);
  const selected = enabled ? use(Primary) : '<skipped>';
  const separate = enabled ? use(Independent) : '<skipped>';
  // These ordinary hooks must keep their positions when conditional use changes.
  const [count, setCount] = useState(0);
  const [total, add] = useReducer((previous, amount) => previous + amount, 0);
  return <section data-testid={'conditional-' + name}>
    <p data-testid={name + '-reads'}>{show(stable) + '|' + show(selected) + '|' + show(separate)}</p>
    <p data-testid={name + '-state'}>{count + '|' + total}</p>
    <button onClick={() => { setCount(previous => previous + 1); add(3); }}>Increment {name}</button>
  </section>;
}
export function UseContextSelection() {
  const [policy, setPolicy] = useState('alpha'), [other, setOther] = useState('same');
  const [a, setA] = useState(true), [b, setB] = useState(true);
  return <main>
    <button onClick={() => setA(previous => !previous)}>Toggle a</button>
    <button onClick={() => setB(previous => !previous)}>Toggle b</button>
    <button onClick={() => setPolicy(null)}>Explicit null</button>
    <button onClick={() => setPolicy('same')}>Match defaults</button>
    <button onClick={() => setPolicy('alpha-new')}>Replace alpha</button>
    <button onClick={() => setOther('other')}>Replace independent</button>
    <Independent value={other}><Primary value="outer">
      <Primary value={policy}><Reader name="a" enabled={a}/></Primary>
      <Primary value="beta"><Reader name="b" enabled={b}/></Primary>
    </Primary></Independent>
  </main>;
}
