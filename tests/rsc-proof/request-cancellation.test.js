import {test} from 'node:test';
import assert from 'node:assert/strict';
import {Writable} from 'node:stream';
import {finished} from 'node:stream/promises';
import {setImmediate} from 'node:timers/promises';
import {renderToPipeableStream, registerClientReference} from 'react-server-dom-webpack/server.node';
import {createRequest} from './request-reference.js';
import {server} from './target/server.cjs';

const client = registerClientReference(() => {}, 'file:///stream-client.js', 'DeferredMessage');
const manifest = {'file:///stream-client.js': {id: 'stream-client', chunks: [], name: '*'}};
function request(java) {
  let resolve, reject, releases = 0;
  const source = new Promise((yes, no) => { resolve = yes; reject = no; });
  const owner = java ? server.stream('same', client, source, () => releases++)
    : createRequest('same', source, () => releases++);
  if (!java) owner.element = owner.render(client);
  return {owner, resolve, reject, releases: () => releases};
}
function render(owned) {
  let ready, fail;
  const first = new Promise((yes, no) => { ready = yes; fail = no; });
  const chunks = [], errors = [];
  let bytes = 0;
  const output = new Writable({write(chunk, encoding, complete) {
    bytes += chunk.length;
    if (bytes > 65536) { complete(new Error('Oversized fixture Flight output')); return; }
    chunks.push(chunk); ready(); complete();
  }});
  const stream = renderToPipeableStream(owned.owner.element, manifest, {onError(error) {
    errors.push(error); return 'STREAM_CANCEL_PROOF';
  }});
  const done = finished(output, {cleanup: true});
  done.catch(fail);
  stream.pipe(output);
  return {first, done, errors, payload: () => Buffer.concat(chunks).toString('utf8'),
    abort: () => stream.abort(new Error('Transport aborted')),
    close() { stream.abort(); output.destroy(); owned.owner.close(); owned.resolve(null); }};
}

for (const java of [false, true]) {
  const side = java ? 'jx' : 'reference';
  test(side + ': native Flight abort cancels only its owned producer and late completion cannot append bytes', async () => {
    const a = request(java), b = request(java), first = render(a), second = render(b);
    try {
      await Promise.all([first.first, second.first]);
      assert.equal(a.owner.snapshot().attached, 1);
      assert.equal(b.owner.snapshot().attached, 1);
      first.abort(); // No host close: the public React cache signal must do this.
      await first.done;
      assert.deepEqual(a.owner.snapshot(), {active: false, completed: false, cancelled: true,
        ignored: 0, released: 1, attached: 1, detached: 1, signalAborts: 1});
      assert.equal(a.releases(), 1);
      assert.equal(b.owner.snapshot().active, true);
      const before = first.payload();
      a.resolve('late-secret');
      await setImmediate(); // Drain source reactions after the completed transport.
      assert.equal(a.owner.snapshot().ignored, 1);
      assert.equal(first.payload(), before);
      assert.doesNotMatch(before, /late-secret/);
      b.resolve('live-value');
      await second.done;
      assert.deepEqual(second.errors, []);
      assert.match(second.payload(), /live-value/);
      assert.equal(b.owner.snapshot().completed, true);
      assert.equal(b.owner.snapshot().cancelled, false);
      assert.equal(b.owner.snapshot().detached, 1);
      assert.equal(b.owner.snapshot().signalAborts, 0);
      assert.equal(b.releases(), 1);
    } finally { first.close(); second.close(); }
  });

  test(side + ': host pre-render disposal and producer failure release once without invented success', async () => {
    const early = request(java);
    early.owner.close(); early.owner.close();
    early.resolve('late');
    await setImmediate();
    assert.deepEqual(early.owner.snapshot(), {active: false, completed: false, cancelled: true,
      ignored: 1, released: 1, attached: 0, detached: 0, signalAborts: 0});
    assert.equal(early.releases(), 1);
    const failed = request(java), output = render(failed);
    try {
      await output.first;
      failed.reject(new Error('Producer failed before completion'));
      await output.done;
      assert.ok(output.errors.some(error => String(error).includes('Producer failed before completion')));
      assert.match(output.payload(), /STREAM_CANCEL_PROOF/);
      assert.equal(failed.owner.snapshot().completed, true);
      assert.equal(failed.owner.snapshot().cancelled, false);
      assert.equal(failed.owner.snapshot().detached, 1);
      assert.equal(failed.releases(), 1);
      failed.owner.close();
      assert.equal(failed.releases(), 1);
    } finally { output.close(); }
  });
}
