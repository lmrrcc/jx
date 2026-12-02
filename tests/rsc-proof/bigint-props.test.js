import {test} from 'node:test';
import assert from 'node:assert/strict';
import {createElement as h} from 'react';
import {renderToStaticMarkup} from 'react-dom/server';
import {BigIntegerViewer as JavaInteger} from './client/target/jx/references/ssr/counter-client.mjs';
import {BigIntegerViewer as ReferenceInteger} from './reference-client.js';
import {bigIntegerPropsElement} from './client/target/browser/application.js';

const values={zero:0n,above53:9007199254740993n,longmin:-9223372036854775808n,
  longmax:9223372036854775807n,max:(1n<<4096n)-1n,min:-(1n<<4096n)+1n};
const envelope=value=>({__jxClient:'bigint.client.v1',__jxSchema:'bigint-props.v1',__jxDataSchema:'bigint-label.v1',
  __jxProps:'alpha',__jxSlots:[{name:'integer',kind:'BIG_INTEGER',id:'',input:'4096',output:'bigint.v1',value}]});
const render=value=>renderToStaticMarkup(h(JavaInteger,envelope(value)));
const reference=value=>renderToStaticMarkup(h(ReferenceInteger,{label:'alpha',value}));

test('native BigInt and Java BigInteger retain exact values and arithmetic at both declared bounds',()=>{
  for(const [mode,value] of Object.entries(values)){
    assert.equal(render(value),reference(value));
    assert.equal(renderToStaticMarkup(bigIntegerPropsElement(JavaInteger,mode)),reference(value));
    assert.match(render(value),new RegExp('data-testid="bigint-next">'+(value+1n).toString()+'<'));
  }
  assert.throws(()=>renderToStaticMarkup(bigIntegerPropsElement(JavaInteger,'overflow')),/magnitude bit limit/);
  assert.throws(()=>bigIntegerPropsElement(JavaInteger,'null'));
});

test('BigInt brand, bounds and slot metadata reject before the shared data codec without coercion',()=>{
  let coerced=0;
  const lookalike={[Symbol.toPrimitive](){coerced++;return 1n;},toString(){coerced++;return '1';}};
  for(const value of [null,undefined,0,Number.NaN,'1',Object(1n),lookalike,1n<<4096n,-(1n<<4096n)]){
    const props=envelope(value);props.__jxProps='invalid label!';
    assert.throws(()=>renderToStaticMarkup(h(JavaInteger,props)),/[Nn]ative BigInt/);
  }
  assert.equal(coerced,0);
  for(const metadata of [{kind:'FILE'},{input:'4095'},{output:'other.v1'},{id:'authority'}]){
    const props=envelope(0n);Object.assign(props.__jxSlots[0],metadata);props.__jxProps='invalid label!';
    assert.throws(()=>renderToStaticMarkup(h(JavaInteger,props)),/contract differs/);
  }
  const getter=envelope(0n);getter.__jxProps='invalid label!';
  Object.defineProperty(getter.__jxSlots[0],'value',{get(){coerced++;return 1n;},enumerable:true});
  assert.throws(()=>renderToStaticMarkup(h(JavaInteger,getter)),/accessors/);
  assert.equal(coerced,0);
  const valid=envelope(0n);valid.__jxProps='invalid label!';
  assert.throws(()=>renderToStaticMarkup(h(JavaInteger,valid)),/Invalid BigInt label/);
  assert.equal(render(1n),reference(1n));
});
