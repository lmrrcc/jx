// Normal React SSR invokes the generated Java export. These are native protocol
// checks; actual Flight transport and browser identity have separate witnesses.
import {test} from 'node:test';
import assert from 'node:assert/strict';
import {createElement as h} from 'react';
import {renderToReadableStream} from 'react-dom/server';
import {DeferredMessage as JavaMessage} from './client/target/jx/references/ssr/counter-client.mjs';
import {DeferredMessage as ReferenceMessage} from './reference-client.js';

const envelope = value => ({
  __jxClient: 'promise.client.v1', __jxSchema: 'promise-props.v1',
  __jxDataSchema: 'request-label.v1', __jxProps: 'alpha',
  __jxSlots: [{name: 'message', kind: 'PROMISE', id: '', input: '', output: 'nullable-message.v1', value}]
});

function deferred() {
  let resolve, reject;
  const promise = new Promise((yes, no) => { resolve = yes; reject = no; });
  return {promise, resolve, reject};
}

async function suspended(tree, settle) {
  const errors = [], controller = new AbortController();
  const timeout = setTimeout(() => controller.abort(new Error('Promise SSR did not complete')), 5000);
  let reader;
  try {
    const stream = await renderToReadableStream(tree, {
      signal: controller.signal,
      onError(error) { errors.push(error); return 'promise-props-test-error'; }
    });
    reader = stream.getReader();
    const first = await reader.read();
    assert.equal(first.done, false, 'React must release the shell before settlement');
    const decoder = new TextDecoder();
    const shell = decoder.decode(first.value, {stream: true});
    assert.match(shell, /<h1>Typed Flight promise<\/h1>/);
    assert.match(shell, /<p data-testid="promise-request">alpha<\/p>/);
    assert.match(shell, /<output data-testid="promise-pulse">0<\/output>/);
    assert.match(shell, /<output data-testid="promise-identity">same<\/output>/);
    assert.match(shell, /<p data-testid="promise-pending">Message pending<\/p>/);
    assert.doesNotMatch(shell, /data-testid="promise-result"/);
    assert.deepEqual(errors, [], 'pending values must not be decoded or reported as failures');
    settle();
    let tail = '';
    while (true) {
      const chunk = await reader.read();
      if (chunk.done) break;
      tail += decoder.decode(chunk.value, {stream: true});
    }
    tail += decoder.decode();
    await stream.allReady;
    return {shell, tail, errors};
  } finally {
    clearTimeout(timeout);
    if (reader) { await reader.cancel(); reader.releaseLock(); }
    controller.abort();
  }
}

test('native and generated Java Promise props suspend until success, null or rejection settles', {timeout: 15000}, async () => {
  for (const outcome of ['success', 'null', 'reject']) {
    const results = [];
    for (const java of [false, true]) {
      const pending = deferred();
      const tree = java ? h(JavaMessage, envelope(pending.promise))
        : h(ReferenceMessage, {request: 'alpha', message: pending.promise});
      try {
        const result = await suspended(tree, () => {
          if (outcome === 'reject') pending.reject(new Error('Promise refused after shell'));
          else pending.resolve(java ? (outcome === 'null' ? 'N' : 'Shello<&') : (outcome === 'null' ? null : 'hello<&'));
        });
        if (outcome === 'reject') {
          assert.equal(result.errors.length, 1, 'one settlement failure must reach React SSR onError');
          assert.match(String(result.errors[0]), /Promise refused after shell/);
          assert.doesNotMatch(result.tail, /data-testid="promise-result"/);
        } else {
          assert.deepEqual(result.errors, []);
          assert.match(result.tail, outcome === 'null'
            ? /<output data-testid="promise-result">&lt;null&gt;<\/output>/
            : /<output data-testid="promise-result">hello&lt;&amp;<\/output>/);
        }
        results.push(result);
      } finally { pending.resolve(java ? 'N' : null); }
    }
    assert.equal(results[1].shell, results[0].shell, 'the same pending shell is rendered by actual React and Java');
  }
});

test('Promise metadata is checked without getters and invalid settled payloads reach SSR onError', {timeout: 15000}, async () => {
  let reads = 0;
  const pending = deferred();
  try {
    for (const change of [
      value => value.__jxSlots[0].kind = 'CHILD',
      value => value.__jxSlots[0].output = 'other-message.v1',
      value => value.__jxSlots[0].id = 'invented',
      value => value.__jxSlots[0].input = 'invented',
      value => value.__jxSlots[0].value = {},
      value => value.__jxSlots[0].value = null,
      value => value.__jxSlots[0].value = 3,
      value => Object.defineProperty(value.__jxSlots[0], 'value', {get() { reads++; return pending.promise; }}),
      value => value.__jxSlots[0].value = Object.create(null, {then: {get() { reads++; return () => {}; }}})
    ]) {
      const props = envelope(pending.promise);
      props.__jxProps = 'invalid request label!';
      change(props);
      // Invalid envelopes fail in the native decoder before any component hook.
      // Every successful invocation above and below is owned by actual React.
      assert.throws(() => JavaMessage(props), /Native props contract differs|Invalid native promise slot|Native props accessors/);
    }
    assert.equal(reads, 0);
  } finally { pending.resolve('N'); }

  for (const [wire, message] of [
    [42, /bounded string/],
    ['S' + 'x'.repeat(65536), /bounded string/],
    ['malformed', /Malformed message payload/]
  ]) {
    const pending = deferred();
    try {
      const result = await suspended(h(JavaMessage, envelope(pending.promise)), () => pending.resolve(wire));
      assert.equal(result.errors.length, 1, 'invalid resolved data is reported once, not rendered as a successful result');
      assert.match(String(result.errors[0]), message);
      assert.doesNotMatch(result.tail, /data-testid="promise-result"/);
    } finally { pending.resolve('N'); }
  }
});
