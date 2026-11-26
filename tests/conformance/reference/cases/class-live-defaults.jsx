import {Component,PureComponent,createElement,cloneElement,useMemo,useState} from 'react';
import {log} from '../bench.js';

const label = props => !Object.hasOwn(props,'label') ? 'absent' : String(props.label);
function renderPeer(peer) {
  log('live-default-render:'+peer.props.id);
  return <section data-testid={peer.props.id}>
    <output>{label(peer.props)+'|'+peer.state.count+'|'+peer.state.derived+'|'+peer.constructed}</output>
    <button onClick={() => peer.setState(s => ({count:s.count+1}))}>{'Increment '+peer.props.id}</button>
    <button onClick={() => peer.forceUpdate()}>{'Force '+peer.props.id}</button>
  </section>;
}
class NormalLiveDefaults extends Component {
  static defaultProps={label:'first'};
  constructor(props) { super(props); this.state={count:0,derived:'initial'}; this.constructed=label(props); }
  static getDerivedStateFromProps(props) { return {derived:label(props)}; }
  render() { return renderPeer(this); }
}
class PureLiveDefaults extends PureComponent {
  static defaultProps={label:'first'};
  constructor(props) { super(props); this.state={count:0,derived:'initial'}; this.constructed=label(props); }
  static getDerivedStateFromProps(props) { return {derived:label(props)}; }
  render() { return renderPeer(this); }
}
function fresh(Type,id,explicitNull=false) { return cloneElement(createElement(Type,{id}),{label:explicitNull ? null : undefined}); }
function RetainedElement({element}) { return element; }
function replace(value) {
  NormalLiveDefaults.defaultProps=value===null ? null : {label:value};
  PureLiveDefaults.defaultProps=value===null ? null : {label:value};
}
function rejectLockedAssignment() {
  Object.defineProperty(NormalLiveDefaults,'defaultProps',{writable:false});
  let error='assignment incorrectly succeeded';
  try { NormalLiveDefaults.defaultProps={label:'blocked'}; }
  catch { error='rejected'; }
  finally { Object.defineProperty(NormalLiveDefaults,'defaultProps',{writable:true}); }
  return error+':'+NormalLiveDefaults.defaultProps.label+':'+NormalLiveDefaults.defaultProps.label;
}
export function ClassLiveDefaults() {
  const [pulse,setPulse]=useState(0),[explicitNull,setNull]=useState(false),[failure,setFailure]=useState('uninspected');
  const normalRaw=useMemo(() => fresh(NormalLiveDefaults,'normal-raw'),[]);
  const normalResolved=useMemo(() => createElement(NormalLiveDefaults,{id:'normal-resolved'}),[]);
  const pureRaw=useMemo(() => fresh(PureLiveDefaults,'pure-raw'),[]);
  const pureResolved=useMemo(() => createElement(PureLiveDefaults,{id:'pure-resolved'}),[]);
  return <main>
    <button onClick={() => replace('second')}>Replace live defaults</button>
    <button onClick={() => replace(null)}>Remove live defaults</button>
    <button onClick={() => replace('third')}>Restore live defaults</button>
    <button onClick={() => setPulse(value => value+1)}>Pulse live parent</button>
    <button onClick={() => setNull(true)}>Use explicit null live props</button>
    <button onClick={() => setFailure(rejectLockedAssignment())}>Try locked default assignment</button>
    <output data-testid="live-pulse">{pulse}</output><output data-testid="live-failure">{failure}</output>
    {fresh(NormalLiveDefaults,'normal-fresh',explicitNull)}
    <RetainedElement element={normalRaw}/><RetainedElement element={normalResolved}/>
    {fresh(PureLiveDefaults,'pure-fresh',explicitNull)}
    <RetainedElement element={pureRaw}/><RetainedElement element={pureResolved}/>
  </main>;
}
