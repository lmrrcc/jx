import {PureComponent, useState, useCallback, cloneElement} from 'react';
import {log} from '../bench.js';

const summary = value => [value.tiny, value.small, value.letter.charCodeAt(0), value.boxedTiny ?? 'null',
  value.boxedSmall ?? 'null', value.boxedLetter === null ? 'null' : value.boxedLetter.charCodeAt(0)].join(':');

class SmallScalars extends PureComponent {
  constructor(props) {
    super(props);
    const {tiny, small, letter, boxedTiny, boxedSmall, boxedLetter} = props;
    this.state = {tiny, small, letter, boxedTiny, boxedSmall, boxedLetter};
  }
  operate(operation) {
    const done = () => log('callback:' + operation + ':' + summary(this.state));
    switch (operation) {
      case 'same': this.setState({...this.state}, done); break;
      case 'minimum': this.setState({tiny: -128, small: -32768, letter: '\0', boxedTiny: -128, boxedSmall: -32768, boxedLetter: '\0'}, done); break;
      case 'maximum': this.setState({tiny: 127, small: 32767, letter: '\uffff', boxedTiny: 127, boxedSmall: 32767, boxedLetter: '\uffff'}, done); break;
      case 'nulls': this.setState({boxedTiny: null, boxedSmall: null, boxedLetter: null}, done); break;
      case 'surrogate': this.setState({letter: '\ud800', boxedLetter: '\udfff'}, done); break;
      case 'queued':
        this.setState(pending => ({tiny: (pending.tiny + 129) % 256 - 128}));
        this.setState(pending => ({tiny: (pending.tiny + 129) % 256 - 128}), done);
        break;
      default: throw new Error('Unknown small scalar operation');
    }
  }
  componentDidUpdate() { log('commit'); }
  render() {
    log('render');
    return <section>
      <output data-testid="small-scalars">{summary(this.state)}</output>
      <button onClick={() => this.operate('same')}>same values</button>
      <button onClick={() => this.operate('minimum')}>minimum</button>
      <button onClick={() => this.operate('maximum')}>maximum</button>
      <button onClick={() => this.operate('nulls')}>nulls</button>
      <button onClick={() => this.operate('surrogate')}>surrogate</button>
      <button onClick={() => this.operate('queued')}>queued</button>
    </section>;
  }
}
function Observer({element}) {
  const ref = useCallback(instance => {
    const owners = globalThis.__nullableClassOwners || (globalThis.__nullableClassOwners = new Map());
    if (instance === null) owners.delete('small'); else owners.set('small', instance);
  }, []);
  return cloneElement(element, {ref});
}
export function ClassSmallScalars() {
  const [pulse, setPulse] = useState(0);
  return <main><button onClick={() => setPulse(value => value + 1)}>repeat props</button><span data-testid="pulse">{pulse}</span>
    <Observer element={<SmallScalars id="small" tiny={127} small={300} letter={'\u0100'} boxedTiny={127} boxedSmall={300} boxedLetter={'\u0100'} />} />
  </main>;
}
