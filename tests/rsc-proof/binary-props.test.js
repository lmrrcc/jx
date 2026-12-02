import {test} from 'node:test';
import assert from 'node:assert/strict';
import {createElement as h} from 'react';
import {renderToStaticMarkup} from 'react-dom/server';
import {BinaryViewer as JavaBinary} from './client/target/jx/references/ssr/counter-client.mjs';
import {BinaryViewer as ReferenceBinary} from './reference-client.js';
import {binaryPropsElement,sameNativeBinary,readNativeBinary,writeNativeBinary,copyNativeBinary,lengthNativeBinary,binaryFactory,binaryIdentity} from './client/target/browser/application.js';

function values(){const buffer=new Uint8Array([0,255,128,65,90,7]).buffer;
  const first=new Uint8Array(buffer,1,3);return {label:'alpha',first,alias:first,other:new Uint8Array(first),buffer};}
function envelope(input){return {__jxClient:'binary.client.v1',__jxSchema:'binary-props.v1',__jxDataSchema:'binary-label.v1',
  __jxProps:input.label,__jxSlots:['first','alias','other','buffer'].map(name=>({name,kind:'BINARY',id:'',input:'16',
    output:name==='buffer'?'arraybuffer.v1':'uint8array.v1',value:input[name]}))};}
const render=input=>renderToStaticMarkup(h(JavaBinary,envelope(input)));

test('typed binary sender and receiver preserve exact spans, native aliases and fresh copies',()=>{
  const input=values();
  assert.equal(render(input),renderToStaticMarkup(h(ReferenceBinary,input)));
  assert.equal(renderToStaticMarkup(binaryPropsElement(JavaBinary)),renderToStaticMarkup(h(ReferenceBinary,input)));
  assert.equal(sameNativeBinary(input.first,input.alias),true);
  assert.equal(sameNativeBinary(input.first,input.other),false);
  assert.equal(readNativeBinary(input.first,0),255);
  assert.equal(readNativeBinary(input.first,2),65);
  assert.equal(copyNativeBinary(input.first,3),3);
  writeNativeBinary(input.first,1,42);
  assert.deepEqual([...new Uint8Array(input.buffer)],[0,255,42,65,90,7]);
  assert.deepEqual([...input.other],[255,128,65]);
  for(const index of [-1,3]) {
    assert.throws(()=>readNativeBinary(input.first,index));
    assert.throws(()=>writeNativeBinary(input.first,index,99));
  }
  for(const value of [-1,256])assert.throws(()=>writeNativeBinary(input.first,1,value),/Unsigned byte/);
  for(const maximum of [-1,2,8388609])assert.throws(()=>copyNativeBinary(input.first,maximum));
  assert.deepEqual([...new Uint8Array(input.buffer)],[0,255,42,65,90,7]);
  const empty=values();empty.first=empty.alias=new Uint8Array(0);empty.other=new Uint8Array(0);empty.buffer=new ArrayBuffer(0);
  assert.equal(render(empty),renderToStaticMarkup(h(ReferenceBinary,empty)));
  assert.equal(copyNativeBinary(empty.first,0),0);
  assert.equal(binaryFactory('empty'),0);
  for(const mode of ['null-kind','null-bytes','oversize'])assert.throws(()=>binaryFactory(mode));
  assert.equal(lengthNativeBinary(new ArrayBuffer(8388608)),8388608);
  assert.throws(()=>lengthNativeBinary(new Uint8Array(8388609)),/byte limit/);
});

test('binary brands, detached backing, declared limits and layout fail before the data codec',()=>{
  let getters=0;
  const lookalike={get byteLength(){getters++;return 3;},get buffer(){getters++;return new ArrayBuffer(3);},
    get [Symbol.toStringTag](){getters++;return 'Uint8Array';}};
  const detached=new Uint8Array(3);structuredClone(detached.buffer,{transfer:[detached.buffer]});
  const invalid=[null,undefined,[],lookalike,new Proxy(new Uint8Array(3),{}),new DataView(new ArrayBuffer(3)),
    new Uint8ClampedArray(3),new Int8Array(3),new Uint8Array(17),detached,new Uint8Array(new SharedArrayBuffer(3))];
  for(const value of invalid){
    const input=values();input.label='invalid label!';input.first=value;
    assert.throws(()=>render(input),error=>!String(error.message).includes('Invalid binary label'));
  }
  assert.equal(getters,0);
  const detachedBuffer=new ArrayBuffer(1);structuredClone(detachedBuffer,{transfer:[detachedBuffer]});
  for(const buffer of [new Uint8Array(3),new SharedArrayBuffer(3),new ArrayBuffer(17),detachedBuffer]){
    const input=values();input.label='invalid label!';input.buffer=buffer;
    assert.throws(()=>render(input),error=>!String(error.message).includes('Invalid binary label'));
  }
  const input=values();input.label='invalid label!';
  assert.throws(()=>render(input),/Invalid binary label/);
  // Native own-property overrides cannot hide a larger span or execute getters.
  const oversized=new Uint8Array(17);
  Object.defineProperty(oversized,'byteLength',{get(){getters++;return 3;}});
  const tooLarge=values();tooLarge.first=oversized;tooLarge.label='invalid label!';
  assert.throws(()=>render(tooLarge),/byte limit/);
  const adapted=new Uint8Array(3);assert.equal(lengthNativeBinary(adapted),3);
  structuredClone(adapted.buffer,{transfer:[adapted.buffer]});
  assert.throws(()=>lengthNativeBinary(adapted),'cached handles still reject detached backing');
  for(const change of [{kind:'DATE'},{input:'15'},{output:'arraybuffer.v1'},{id:'authority'}]){
    const props=envelope(values());props.__jxProps='invalid label!';Object.assign(props.__jxSlots[0],change);
    assert.throws(()=>renderToStaticMarkup(h(JavaBinary,props)),/contract differs/);
  }
  const props=envelope(values());Object.defineProperty(props.__jxSlots[0],'value',{get(){getters++;return new Uint8Array(3);},enumerable:true});
  assert.throws(()=>renderToStaticMarkup(h(JavaBinary,props)),/accessors/);
  assert.equal(getters,0);
  assert.equal(render(values()),renderToStaticMarkup(h(ReferenceBinary,values())));
});

test('borrowed resizable spans reject out-of-bounds views and recover the same identity after restore',()=>{
  const buffer=new ArrayBuffer(6,{maxByteLength:32});
  new Uint8Array(buffer).set([0,255,128,65,90,7]);
  const fixed=new Uint8Array(buffer,1,3),tracking=new Uint8Array(buffer);
  const retained=binaryIdentity(fixed);
  assert.equal(lengthNativeBinary(fixed),3);
  assert.equal(readNativeBinary(fixed,0),255);
  buffer.resize(0);
  assert.equal(fixed.byteLength,0,'native getters alone do not prove a valid empty span');
  assert.throws(()=>Uint8Array.prototype.values.call(fixed),TypeError);
  assert.throws(()=>lengthNativeBinary(fixed));
  assert.throws(()=>copyNativeBinary(fixed,3));
  assert.throws(()=>writeNativeBinary(fixed,0,42));
  assert.equal(copyNativeBinary(tracking,0),0,'a valid length-tracking empty view remains readable');
  buffer.resize(6);
  assert.equal(retained(fixed),true,'restoration retains the exact Java handle captured before shrink');
  assert.equal(retained(new Uint8Array(buffer,1,3)),false);
  assert.equal(lengthNativeBinary(fixed),3);
  writeNativeBinary(fixed,0,42);
  assert.equal(new Uint8Array(buffer)[1],42);
  buffer.resize(17);
  assert.throws(()=>copyNativeBinary(tracking,16),/byte limit/);
});
