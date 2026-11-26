import * as React from 'react';
import {createRoot} from 'react-dom/client';

const h = React.createElement;
const event = value => (globalThis.hotRetainedEvents ||= []).push(value);
const output = (id,value) => h('output',{'data-testid':id},value);
const button = (label,onClick) => h('button',{onClick},label);
let release;
const gate = new Promise(resolve => { release = resolve; });
function LifecycleChild({version}) {
  const [count,setCount] = React.useState(0), value = version + ':' + count;
  event('child:render:' + value);
  React.useLayoutEffect(() => {
    event('child:layout:' + value);
    return () => event('child:cleanup:' + value);
  },[]);
  return h('button',{'data-testid':'lifecycle-child',onClick:()=>setCount(n=>n+1)},value);
}
function HiddenRetainedOwner({version,pulse}) {
  const retained = React.useMemo(()=>h(LifecycleChild,{version}),[version]);
  event('owner:render:' + version + ':' + pulse);
  return h('section',null,output('hidden-owner-value',version+':'+pulse),retained);
}
function HiddenRetainedApplication() {
  const [visible,setVisible] = React.useState(true), [version,setVersion] = React.useState(0), [pulse,setPulse] = React.useState(0);
  return h('main',null,
    button('Hide retained activity',()=>setVisible(false)),button('Show retained activity',()=>setVisible(true)),
    button('Replace hidden memo',()=>setVersion(n=>n+1)),button('Pulse hidden owner',()=>setPulse(n=>n+1)),
    output('activity-visible',String(visible)),h(React.Activity,{mode:visible?'visible':'hidden'},h(HiddenRetainedOwner,{version,pulse})));
}
function RetainedGate() { event('gate:render'); React.use(gate); return output('released-gate','released'); }
function AbortedRetainedApplication() {
  const [show,setShow] = React.useState(false), [pulse,setPulse] = React.useState(0);
  const retained = React.useMemo(()=>h(LifecycleChild,{version:7}),[]);
  const body = show ? h('section',null,retained,h(RetainedGate)) : output('aborted-idle','idle');
  return h('main',null,
    button('Start retained transition',()=>React.startTransition(()=>setShow(true))),button('Cancel retained transition',()=>setShow(false)),
    button('Release retained gate',()=>release(true)),button('Mount retained value',()=>setShow(true)),
    button('Pulse retained owner',()=>setPulse(n=>n+1)),output('retained-pulse',pulse),
    h(React.Suspense,{fallback:output('retained-pending','pending')},body));
}
export function mountNativeRetainedLifecycleFixture() {
  const scenario = new URLSearchParams(location.search).get('scenario') || 'hidden';
  createRoot(document.getElementById('root')).render(h(React.StrictMode,null,
    h(scenario==='hidden'?HiddenRetainedApplication:AbortedRetainedApplication)));
}
// Shared native test boundary: dispatch real control clicks and drain hidden work
// without sleeps or private scheduler access. The reference and JX use this equally.
globalThis.hotRetainedClick = async label => {
  const previous = globalThis.IS_REACT_ACT_ENVIRONMENT;
  globalThis.IS_REACT_ACT_ENVIRONMENT = true;
  try {
    await React.act(async () => {
      const control = [...document.querySelectorAll('button')].find(node=>node.textContent===label);
      if (!control) throw new Error('Missing retained lifecycle control: '+label);
      control.click();
    });
  } finally { globalThis.IS_REACT_ACT_ENVIRONMENT = previous; }
};
