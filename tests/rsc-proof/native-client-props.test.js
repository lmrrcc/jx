import {test} from 'node:test';
import assert from 'node:assert/strict';
import {createElement as h} from 'react';
import {renderToStaticMarkup, renderToReadableStream} from 'react-dom/server';
import {createServerReference} from 'react-server-dom-webpack/client.node';
import {NativeNotes} from './client/target/jx/references/ssr/counter-client.mjs';
import {nativePropsProbeModule, nativePropsDecoded, originalNativePropsFailure, nativePropsElement} from './client/target/browser/application.js';

const preview = createServerReference('notes.preview.v1'), save = createServerReference('notes.save.v1');
const slot = (name, kind, id, input, output, value) => ({name,kind,id,input,output,value});
const envelope = (children = h('b', null, 'native child')) => ({
  __jxClient:'notes.native-client.v1', __jxSchema:'native-notes.v1', __jxDataSchema:'native-note-id.v1', __jxProps:'alice-note',
  __jxSlots:[slot('children','CHILD','','','',children),
    slot('preview','FUNCTION','notes.preview.v1','note-preview-input.v1','note-preview-output.v1',preview),
    slot('save','FORM','notes.save.v1','note-state.v1','note-state.v1',save)]
});
const probe = nativePropsProbeModule().byId['probe.native'];
const probeProps = children => ({__jxClient:'probe.native', __jxSchema:'native-probe.v1',
  __jxDataSchema:'native-probe-data.v1', __jxProps:'data:', __jxSlots:[slot('children','CHILD','','','',children)]});
const html = async tree => new Response(await renderToReadableStream(tree)).text();

test('shared generated native contract carries nested collections and real server references through normal React SSR', async () => {
  const rendered = await html(nativePropsElement(NativeNotes, preview, save, 'valid'));
  assert.match(rendered, /<aside data-testid="server-children"><i>first<\/i>tail<\/aside>/);
  assert.match(rendered, /First note:0:READY/);
  assert.match(rendered, /\$ACTION_/);
  const empty = await html(nativePropsElement(NativeNotes, preview, save, 'null-child'));
  assert.match(empty, /<aside data-testid="server-children"><\/aside>/);
});

test('sender rejects unbound Java handles and equal-looking foreign contracts instead of fabricating native functions', () => {
  for (const [mode, message] of [
    ['unbound-function', /Server function is not bound to this React runtime/],
    ['unbound-form', /Server form action is not bound to this React runtime/],
    ['foreign-contract', /Server function slot belongs to another contract/]
  ]) assert.throws(() => renderToStaticMarkup(nativePropsElement(NativeNotes, preview, save, mode)), message);
});

test('every native slot and its metadata are checked before the data codec can run', () => {
  for (const change of [
    value => value.__jxSchema = 'wrong', value => value.__jxDataSchema = 'wrong',
    value => value.__jxSlots.pop(), value => value.__jxSlots.push(value.__jxSlots[0]),
    value => value.__jxSlots[1].id = 'wrong.action', value => value.__jxSlots[1].input = 'wrong-schema',
    value => value.__jxSlots[1].value = {}, value => value.__jxSlots[2].kind = 'FUNCTION',
    value => value.__jxSlots[0].unexpected = true
  ]) {
    const value = envelope(); value.__jxProps = 'would fail the Java note decoder'; change(value);
    assert.throws(() => NativeNotes(value), /Native props contract differs|Native props slot layout differs|Invalid native server reference|Unexpected native props field/);
  }
  assert.throws(() => NativeNotes({...envelope(), __jxProps:'x'.repeat(65537)}), /Native props data exceeds limit/);
});

test('accessors and malformed child collections fail without invoking getters or decoding data', () => {
  let reads = 0;
  const accessor = probeProps(null);
  Object.defineProperty(accessor.__jxSlots[0], 'value', {get() { reads++; return null; }});
  const before = nativePropsDecoded();
  assert.throws(() => probe(accessor), /Native props accessors/);
  const list = [null]; Object.defineProperty(list, '0', {get() { reads++; return null; }});
  assert.throws(() => probe(probeProps(list)), /Invalid native child entry/);
  assert.equal(reads,0); assert.equal(nativePropsDecoded(),before);
  let enumerated = false;
  const oversized = new Proxy(new Array(4097).fill(null), {ownKeys() { enumerated = true; throw new Error('Must not enumerate'); }});
  assert.throws(() => probe(probeProps(oversized)), /Native child collection exceeds limit/);
  assert.equal(enumerated,false, 'collection length rejects before enumerating any child keys');
  for (const child of [() => {}, new Array(1), new Array(4097).fill(null), 'x'.repeat(1048577)])
    assert.throws(() => probe(probeProps(child)), /Invalid native child|Native child .* exceeds limit/);
  let deep = null; for (let i = 0; i < 65; i++) deep = [deep];
  assert.throws(() => probe(probeProps(deep)), /Native child collection exceeds limit/);
  assert.equal(nativePropsDecoded(),before);
  assert.equal(renderToStaticMarkup(h(probe,probeProps([h('b',{key:'one'},'one'),null,['two']]))), '<output>data:<b>one</b>two</output>');
  assert.equal(nativePropsDecoded(),before+1);
});

test('opaque native nodes resolve at the authored Suspense boundary and invalid objects fail through React', async () => {
  const before = nativePropsDecoded();
  assert.throws(() => renderToStaticMarkup(h(probe,probeProps({unexpected:'object'}))), /Objects are not valid as a React child/);
  assert.equal(nativePropsDecoded(),before+1, 'native render validates the child after decoding props');
  let release;
  const pending = new Promise(resolve => { release = resolve; });
  const stream = await renderToReadableStream(h(probe,{...probeProps(pending),__jxProps:'deferred:'}));
  const reader = stream.getReader();
  try {
    const shell = new TextDecoder().decode((await reader.read()).value);
    assert.match(shell, /Outside remains committed/);
    assert.match(shell, /Local child pending/);
    assert.doesNotMatch(shell, /Resolved child/);
    release(h('b',null,'Resolved child'));
    let rest = '';
    while (true) { const chunk = await reader.read(); if (chunk.done) break; rest += new TextDecoder().decode(chunk.value); }
    assert.match(rest, /<b>Resolved child<\/b>/);
  } finally { release(null); await reader.cancel(); }
});

test('React receives the original Java decoder failure and later native props remain usable', () => {
  let failure;
  try { renderToStaticMarkup(h(probe,{...probeProps(null),__jxProps:'throw'})); }
  catch (error) { failure = error; }
  assert.ok(failure); assert.equal(originalNativePropsFailure(failure),true);
  assert.equal(renderToStaticMarkup(h(probe,probeProps(null))), '<output>data:</output>');
});
