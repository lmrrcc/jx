import {test} from 'node:test';
import assert from 'node:assert/strict';
import {createElement as h} from 'react';
import {renderToStaticMarkup} from 'react-dom/server';
import {DateHandles as JavaDates} from './client/target/jx/references/ssr/counter-client.mjs';
import {DateHandles as ReferenceDates} from './reference-client.js';
import {dateHandlesElement, sameNativeDate, mutateNativeDate} from './client/target/browser/application.js';

const envelope = (first,second) => ({__jxClient:'dates.client.v1',__jxSchema:'dates-props.v1',
  __jxDataSchema:'dates-label.v1',__jxProps:'alpha',__jxSlots:[
    {name:'first',kind:'DATE_HANDLE',id:'',input:'',output:'native-date.v1',value:first},
    {name:'second',kind:'DATE_HANDLE',id:'',input:'',output:'native-date.v1',value:second}
  ]});
const render = (first,second) => renderToStaticMarkup(h(JavaDates,envelope(first,second)));
const reference = (first,second) => renderToStaticMarkup(h(ReferenceDates,{label:'alpha',first,second}));

test('Date handles preserve distinct equal values and local native aliases including Invalid Date', () => {
  for (const first of [new Date(0),new Date(NaN)]) {
    const a = {date:first}, b = {date:new Date(0)};
    assert.equal(render(a,b),reference(a,b));
    assert.match(render(a,b),/data-testid="dates-distinct">distinct</);
    assert.equal(render(a,a),reference(a,a));
    assert.match(render(a,a),/data-testid="dates-distinct">same</);
    assert.equal(sameNativeDate(first),true);
    first.setTime(7);
    assert.equal(render(a,b),reference(a,b),'native mutation is visible through the existing handle');
    assert.match(render(a,b),/data-testid="dates-first">7</);
  }
  const invalid = {date:null}, second = {date:new Date(0)};
  assert.equal(render(invalid,second),reference(invalid,second),'explicit envelope recovers invalid lost by native Flight');
  for (const mode of ['epoch','invalid']) assert.equal(renderToStaticMarkup(dateHandlesElement(JavaDates,mode)),
    reference({date:new Date(mode === 'invalid' ? NaN : 0)},{date:new Date(0)}));
});

test('Java mutations update the original native Date and reject invalid setters before mutation', () => {
  const value = new Date(3);
  for (const mode of ['sub','large','null']) {
    assert.throws(() => mutateNativeDate(value,mode));
    assert.equal(value.getTime(),3);
  }
  mutateNativeDate(value,'max'); assert.equal(value.getTime(),8640000000000000);
  mutateNativeDate(value,'invalid'); assert.ok(Number.isNaN(value.getTime()));
  mutateNativeDate(value,'min'); assert.equal(value.getTime(),-8640000000000000);
  assert.equal(sameNativeDate(value),true);
  assert.throws(() => renderToStaticMarkup(dateHandlesElement(JavaDates,'foreign')),/framework native Date handle/);
});

test('Date handle layout rejects missing fields, getters and envelope replacement before fabricating identities', () => {
  let reads = 0;
  for (const first of [null,{}, {date:undefined}, {date:{getTime(){reads++;return 0;}}}, {date:new Date(0),extra:true},
    Object.defineProperty({},'date',{get(){reads++;return new Date(0);}})]) {
    const props = envelope(first,{date:new Date(0)}); props.__jxProps='invalid label!';
    assert.throws(() => renderToStaticMarkup(h(JavaDates,props)), /native props|native Date handle/i);
  }
  assert.equal(reads,0);
  assert.throws(() => renderToStaticMarkup(h(JavaDates,{...envelope({date:new Date(0)},{date:new Date(0)}),__jxProps:'invalid label!'})),/Invalid dates label/);
  const first = {date:new Date(0)}, second={date:new Date(0)};
  render(first,second); first.date=new Date(0);
  assert.throws(() => render(first,second),/envelope changed after adaptation/);
  for (const native of [null,{},new Proxy(new Date(0),{get(){reads++;throw new Error('getter');}})])
    assert.throws(() => sameNativeDate(native));
  assert.equal(reads,0);
});
