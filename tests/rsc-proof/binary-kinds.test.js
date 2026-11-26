import {test} from 'node:test';
import assert from 'node:assert/strict';
import {createElement as h} from 'react';
import {renderToStaticMarkup} from 'react-dom/server';
import {BinaryKindsViewer as JavaKinds} from './client/target/jx/references/ssr/counter-client.mjs';
import {BinaryKindsViewer as ReferenceKinds} from './reference-client.js';
import {binaryKindsElement,binaryKindFactory,lengthNativeBinary,binaryIdentity,readNativeBinary,writeNativeBinary} from './client/target/browser/application.js';

const kinds=[['INT8_ARRAY',Int8Array],['UINT8_CLAMPED_ARRAY',Uint8ClampedArray],['INT16_ARRAY',Int16Array],
  ['UINT16_ARRAY',Uint16Array],['INT32_ARRAY',Int32Array],['UINT32_ARRAY',Uint32Array],['FLOAT32_ARRAY',Float32Array],
  ['FLOAT64_ARRAY',Float64Array],['BIGINT64_ARRAY',BigInt64Array],['BIGUINT64_ARRAY',BigUint64Array],['DATA_VIEW',DataView]];
function values(empty=false){
  return kinds.map(([,construct])=>{
    const length=empty?0:construct===DataView?5:construct.BYTES_PER_ELEMENT*2;
    const storage=new Uint8Array(length+16);storage.fill(99);
    storage.set(Uint8Array.from({length},(_,index)=>(index*37+128)&255),8);
    return construct===DataView?new DataView(storage.buffer,8,length):new construct(storage.buffer,8,length/construct.BYTES_PER_ELEMENT);
  });
}
function envelope(values,label='alpha'){
  const slots=[];
  for(const prefix of ['value','alias'])for(let index=0;index<kinds.length;index++)slots.push({
    name:prefix+index,kind:'BINARY',id:'',input:'64',output:kinds[index][1].name.toLowerCase()+'.v1',value:values[index]});
  return {__jxClient:'binary-kinds.client.v1',__jxSchema:'binary-kinds-props.v1',__jxDataSchema:'binary-kinds-label.v1',__jxProps:label,__jxSlots:slots};
}
const render=values=>renderToStaticMarkup(h(JavaKinds,envelope(values)));
const reference=values=>renderToStaticMarkup(h(ReferenceKinds,{label:'alpha',values,aliases:values}));

test('Java factories and native binary-kind receiving preserve empty spans, offsets and exact float/integer bits',()=>{
  assert.equal(render(values()),reference(values()));
  assert.equal(renderToStaticMarkup(binaryKindsElement(JavaKinds)),reference(values()));
  assert.equal(render(values(true)),reference(values(true)));
  const special=values();
  special[6]=new Float32Array([-0,NaN,Infinity,-Infinity,Math.fround(1/3)]);
  special[7]=new Float64Array([-0,NaN,Infinity,-Infinity,1/3]);
  special[8]=new BigInt64Array([-(1n<<63n),0n,(1n<<63n)-1n]);
  special[9]=new BigUint64Array([0n,1n<<63n,(1n<<64n)-1n]);
  assert.equal(render(special),reference(special));
  for(let index=0;index<kinds.length;index++){
    const [name,construct]=kinds[index],value=values()[index];
    const identity=binaryIdentity(value);
    assert.equal(identity(value),true,name);
    assert.equal(identity(values()[index]),false,name);
    assert.equal(readNativeBinary(value,0),128,name);
    writeNativeBinary(value,0,42);
    const storage=new Uint8Array(value.buffer);
    assert.equal(storage[7],99,name+' prefix unchanged');
    assert.equal(storage[8],42,name+' span byte changed');
    assert.equal(storage[8+value.byteLength],99,name+' suffix unchanged');
    assert.equal(binaryKindFactory(name,0),0,name);
    const alignment=construct.BYTES_PER_ELEMENT||1;
    assert.equal(binaryKindFactory(name,alignment*2),alignment*2,name);
    if(alignment>1)assert.throws(()=>binaryKindFactory(name,alignment+1),/align/,name);
  }
});

test('binary-kind identity and bounds are checked before shared decode, including DataView detach and resize',()=>{
  let getters=0;
  for(let index=0;index<kinds.length;index++){
    for(const invalid of [new Uint8Array(1),null,new Proxy(values()[index],{})]){
      const props=envelope(values(),'invalid label!');props.__jxSlots[index].value=invalid;
      assert.throws(()=>renderToStaticMarkup(h(JavaKinds,props)),error=>!String(error.message).includes('Invalid binary kinds label'));
    }
    const [name,construct]=kinds[index];
    const backing=new ArrayBuffer(72),value=construct===DataView?new DataView(backing):new construct(backing);
    Object.defineProperty(value,'byteLength',{get(){getters++;return 1;}});
    const props=envelope(values(),'invalid label!');props.__jxSlots[index].value=value;
    assert.throws(()=>renderToStaticMarkup(h(JavaKinds,props)),/byte limit/,name);
  }
  assert.equal(getters,0);
  const props=envelope(values(),'invalid label!');
  assert.throws(()=>renderToStaticMarkup(h(JavaKinds,props)),/Invalid binary kinds label/);
  props.__jxSlots[0].output='uint8array.v1';
  assert.throws(()=>renderToStaticMarkup(h(JavaKinds,props)),/contract differs/);
  const buffer=new ArrayBuffer(8,{maxByteLength:16}),view=new DataView(buffer,2,4),retained=binaryIdentity(view);
  assert.equal(lengthNativeBinary(view),4);
  buffer.resize(1);
  assert.throws(()=>lengthNativeBinary(view));
  buffer.resize(8);
  assert.equal(retained(view),true);
  assert.equal(lengthNativeBinary(view),4);
  structuredClone(buffer,{transfer:[buffer]});
  assert.throws(()=>lengthNativeBinary(view));
  assert.equal(render(values()),reference(values()));
});
