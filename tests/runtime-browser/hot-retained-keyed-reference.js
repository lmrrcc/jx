import * as React from 'react';
import {createRoot} from 'react-dom/client';

const h = React.createElement;
const event = value => (globalThis.hotKeyedEvents ||= []).push(value);

function RetainedKeyedChild({id}) {
  const [count,setCount] = React.useState(0);
  event('render:'+id+':'+count);
  React.useLayoutEffect(() => {
    event('layout:'+id);
    return () => event('cleanup:'+id);
  },[]);
  return h('button',{'data-testid':'keyed-child-'+id,onClick:()=>setCount(value=>value+1)},id+':'+count);
}

function RetainedKeyedApplication() {
  const [pulse,setPulse] = React.useState(0), [reverse,setReverse] = React.useState(false);
  const retained = React.useMemo(() => [h(RetainedKeyedChild,{id:'a',key:'a'}),h(RetainedKeyedChild,{id:'b',key:'b'})],[]);
  return h('main',null,
    h('button',{onClick:()=>setPulse(value=>value+1)},'Pulse keyed owner'),
    h('button',{onClick:()=>setReverse(value=>!value)},'Reverse keyed siblings'),
    h('output',{'data-testid':'keyed-owner-pulse'},pulse),
    reverse ? [retained[1],retained[0]] : retained);
}

export function mountNativeRetainedKeyedFixture() {
  createRoot(document.getElementById('root')).render(h(React.StrictMode,null,h(RetainedKeyedApplication)));
}
