import {test} from 'node:test';
import assert from 'node:assert/strict';
import {createElement as h} from 'react';
import {renderToStaticMarkup} from 'react-dom/server';
import {DateViewer as JavaDate} from './client/target/jx/references/ssr/counter-client.mjs';
import {DateViewer as ReferenceDate} from './reference-client.js';
import {datePropsElement} from './client/target/browser/application.js';

const envelope = value => ({__jxClient:'date.client.v1',__jxSchema:'date-props.v1',
  __jxDataSchema:'date-label.v1',__jxProps:'alpha',__jxSlots:[
    {name:'date',kind:'DATE',id:'',input:'',output:'instant-ms.v1',value}
  ]});
const render = props => renderToStaticMarkup(h(JavaDate,props));
const reference = value => renderToStaticMarkup(h(ReferenceDate,{label:'alpha',value}));

test('native Date and typed Instant render identical exact epoch milliseconds at both range boundaries', () => {
  for (const [mode,millis] of [['epoch',0],['before',-1],['max',8640000000000000],['min',-8640000000000000]]) {
    const value = new Date(millis);
    assert.equal(render(envelope(value)),reference(value));
    assert.equal(renderToStaticMarkup(datePropsElement(JavaDate,mode)),reference(value));
  }
  let reads = 0;
  const value = new Date(-1);
  Object.defineProperty(value,'getTime',{get() { reads++; throw new Error('Own getter must not run'); }});
  assert.equal(render(envelope(value)),reference(new Date(-1)));
  assert.equal(reads,0,'native Date brand/value uses the intrinsic method');
});

test('Date layout, intrinsic brand and validity reject before data decoding without invoking accessors', () => {
  let reads = 0;
  for (const change of [
    props => props.__jxSlots[0].kind = 'FILE',
    props => props.__jxSlots[0].id = 'unexpected',
    props => props.__jxSlots[0].input = 'unexpected',
    props => props.__jxSlots[0].output = 'other-instant.v1',
    props => props.__jxSlots[0].value = new Date(NaN),
    props => props.__jxSlots[0].value = new Date(8640000000000001),
    props => props.__jxSlots[0].value = null,
    props => props.__jxSlots[0].value = Object.create(Date.prototype),
    props => props.__jxSlots[0].value = {getTime() { reads++; return 0; }},
    props => props.__jxSlots[0].value = new Proxy(new Date(0),{get() { reads++; throw new Error('Proxy getter must not run'); }}),
    props => Object.defineProperty(props.__jxSlots[0],'value',{get() { reads++; return new Date(0); }})
  ]) {
    const props = envelope(new Date(0));
    props.__jxProps = 'invalid label!';
    change(props);
    assert.throws(() => render(props), /Native props contract differs|Native Date slot requires a Date|Invalid native Date instant|native props accessors/i);
  }
  assert.equal(reads,0);
  assert.throws(() => render({...envelope(new Date(0)),__jxProps:'invalid label!'}), /Invalid date label/,
    'a valid native slot reaches the real Java label decoder');
});

test('a mutated adapted Date rejects while fresh payloads work and sender precision or range never truncate', () => {
  const value = new Date(0);
  assert.equal(render(envelope(value)),reference(value));
  value.setTime(1);
  assert.throws(() => render(envelope(value)), /Native Date changed after adaptation/);
  assert.equal(render(envelope(new Date(1))),reference(new Date(1)));
  assert.throws(() => renderToStaticMarkup(datePropsElement(JavaDate,'sub-millisecond')), /exact millisecond precision/);
  for (const mode of ['above-range','overflow'])
    assert.throws(() => renderToStaticMarkup(datePropsElement(JavaDate,mode)), /native Date range/);
  assert.throws(() => renderToStaticMarkup(datePropsElement(JavaDate,'null')));
});
