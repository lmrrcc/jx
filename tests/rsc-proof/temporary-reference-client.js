// Independent native React control. Java owns its own registry/bridge implementation.
import {createElement as h,useEffect,useRef,useState} from 'react';
import {createTemporaryReferenceSet,encodeReply,createFromReadableStream} from 'react-server-dom-webpack/client.browser';

function open(timeout) {
  const identity={},id=crypto.randomUUID(),schema='callback.v1',controller=new AbortController();
  let references=createTemporaryReferenceSet(),closed=false,used=false,reader=null;
  const timer=setTimeout(()=>close(new Error('deadline')),timeout);
  function close(reason=new Error('disposed')) {
    if(closed)return;closed=true;clearTimeout(timer);references=null;controller.abort(reason);
    const ownedReader=reader;reader=null;
    if(ownedReader){try{ownedReader.cancel(reason).catch(()=>{});}finally{ownedReader.releaseLock();}}
  }
  function retain(value){if(closed)throw new Error('closed');return{owner:identity,value};}
  async function encode(values) {
    if(closed||used)throw new Error('closed or used');
    if(values.length<1||values.length>2)throw new Error('too many references');
    if(values.some(value=>value.owner!==identity))throw new Error('foreign reference');
    used=true;
    return encodeReply({owner:id,schema,values:values.map(value=>value.value)},
      {temporaryReferences:references,signal:controller.signal});
  }
  async function exchange(values,mode,decoded) {
    try {
      const body=await encode(values);
      const response=await fetch('/temporary?mode='+mode,{method:'POST',credentials:'omit',redirect:'error',
        headers:{'Content-Type':'text/plain;charset=UTF-8','X-JX-Temporary-Owner':id,'X-JX-Temporary-Schema':schema},
        body,signal:controller.signal});
      if(response.status!==200||response.headers.get('X-JX-Temporary-Owner')!==id||response.headers.get('X-JX-Temporary-Schema')!==schema||
          response.headers.get('Content-Type')!=='text/x-component')throw new Error('wrong response owner');
      let resolveEnd,rejectEnd,bytes=0;
      const eof=new Promise((resolve,reject)=>{resolveEnd=resolve;rejectEnd=reject;});eof.catch(()=>{});
      const abort=()=>rejectEnd(controller.signal.reason);
      controller.signal.addEventListener('abort',abort,{once:true});
      reader=response.body.getReader();
      const input=new ReadableStream({async pull(target){
        try {
          if(closed)throw new Error('closed');
          const next=await reader.read();if(closed)throw new Error('closed');
          if(next.done){target.close();resolveEnd();return;}
          bytes+=next.value.byteLength;if(bytes>65536)throw new Error('too many bytes');
          target.enqueue(next.value);
        }catch(error){target.error(error);rejectEnd(error);}
      }});
      const root=createFromReadableStream(input,{temporaryReferences:references});
      const checked=Promise.resolve(root).then(value=>{
        if(closed||value.owner!==id||value.schema!==schema||!Array.isArray(value.values))throw new Error('wrong root');
        decoded();return value;
      });
      const result=(await Promise.all([checked,eof]))[0];
      controller.signal.removeEventListener('abort',abort);
      if(closed||result.owner!==id||result.schema!==schema||!Array.isArray(result.values)||result.values.length!==values.length||
        result.values.some((value,index)=>value!==values[index].value))throw new Error('wrong temporary identity');
      close();return result.values;
    }catch(error){close(error);throw error;}
  }
  return {id,retain,encode,exchange,close,get closed(){return closed;}};
}

function Panel({label}) {
  const current=useRef(null);
  const [status,setStatus]=useState('idle'),[owner,setOwner]=useState('none'),[calls,setCalls]=useState(0);
  const [decoded,setDecoded]=useState(0);
  useEffect(()=>()=>{current.current?.owner.close();current.current=null;},[]);
  function start(mode,timeout=10000){
    current.current?.owner.close();
    const call={owner:open(timeout),invoked:0,observerFailure:new Error('temporary observer failed')};current.current=call;
    call.first=()=>{call.invoked++;return label;};
    call.second=()=>{call.invoked++;return label+'-second';};
    setOwner(call.owner.id);setCalls(0);setDecoded(0);setStatus('pending');
    const failObserver=mode==='observer-failure';
    call.owner.exchange([call.owner.retain(call.first),call.owner.retain(call.second)],failObserver?'hold':mode,()=>{
      if(current.current===call)setDecoded(1);
      if(failObserver)throw call.observerFailure;
    }).then(values=>{
      if(current.current!==call)return;
      const same=values[0]===call.first&&values[1]===call.second;
      const result=same?values[0]()+','+values[1]():'wrong identity';
      setCalls(call.invoked);setStatus((same?'same:':'different:')+result+';closed='+call.owner.closed);
    },failure=>{if(current.current===call){setCalls(call.invoked);
      setStatus((failObserver?'observer-same='+(failure===call.observerFailure):'rejected')+';closed='+call.owner.closed);}});
  }
  async function foreign(){
    const first=open(1000),second=open(1000);
    try {await second.encode([first.retain(()=> 'not invoked')]);setStatus('foreign accepted');}
    catch {setStatus('foreign rejected');}finally{first.close();second.close();}
  }
  async function bounds(){
    const owner=open(1000);
    try {await owner.encode(new Proxy(new Array(3),{get(array,key){if(key==='length')return 3;throw new Error('must not read values');}}));setStatus('bounds accepted');}
    catch(error){if(error.message!=='too many references')throw error;setStatus('bounds rejected');}finally{owner.close();}
  }
  return h('section',{'aria-label':'Temporary '+label},h('h2',null,label),
    h('output',{'data-testid':'temporary-status-'+label},status),
    h('output',{'data-testid':'temporary-owner-'+label},owner),
    h('output',{'data-testid':'temporary-calls-'+label},calls),
    h('output',{'data-testid':'temporary-decoded-'+label},decoded),
    h('button',{onClick:()=>start('hold')},'Start '+label),
    h('button',{onClick:()=>start('observer-failure')},'Fail observer '+label),
    h('button',{onClick:()=>start('wrong-owner')},'Wrong response '+label),
    h('button',{onClick:()=>start('unknown')},'Unknown result '+label),
    h('button',{onClick:()=>start('large')},'Oversized result '+label),
    h('button',{onClick:()=>start('hold',150)},'Expire '+label),
    h('button',{onClick:()=>current.current?.owner.close()},'Cancel '+label),
    h('button',{onClick:foreign},'Reject foreign reference '+label),
    h('button',{onClick:bounds},'Reject oversized registration '+label));
}
export function TemporaryApp(){
  const [first,setFirst]=useState(true);
  return h('main',null,h('h1',null,'Owned temporary references'),
    h('button',{onClick:()=>setFirst(value=>!value)},'Toggle temporary A'),
    first?h(Panel,{key:'a',label:'A'}):null,h(Panel,{key:'b',label:'B'}));
}
