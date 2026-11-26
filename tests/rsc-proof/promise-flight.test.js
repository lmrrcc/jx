// Load actual production React before the independent compiled Java server. This
// file runs in its own Node test process, with the normal react-server condition.
import {test} from 'node:test';
import assert from 'node:assert/strict';
import {Writable} from 'node:stream';
import {finished} from 'node:stream/promises';
process.env.NODE_ENV = 'production';
const {createElement} = await import('react');
const {renderToPipeableStream, registerClientReference} = await import('react-server-dom-webpack/server.node');
const {server} = await import('./target/server.cjs');
const client = registerClientReference(() => { throw new Error('Client component invoked on server'); },
  'file:///promise-client.js', 'DeferredMessage');
const manifest = {'file:///promise-client.js': {id: 'promise-client', chunks: [], name: '*'}};

test('production Flight transports resolved Java promise results as native codec strings', async () => {
  for (const java of [false, true]) for (const value of ['transported', null]) {
    const errors = [], chunks = [];
    const pending = Promise.resolve(value);
    const tree = java ? server.promise('alpha', client, pending)
      : createElement(client, {request: 'alpha', message: pending});
    const output = new Writable({write(chunk, encoding, complete) { chunks.push(chunk); complete(); }});
    const stream = renderToPipeableStream(tree, manifest, {onError(error) {
      errors.push(error); return 'PROMISE_RESULT_FAILED';
    }});
    try {
      const done = finished(output, {cleanup: true});
      stream.pipe(output);
      await done;
      assert.deepEqual(errors, [], 'Flight must receive a native string, never a TeaVM Java String object');
      const payload = Buffer.concat(chunks).toString('utf8');
      assert.match(payload, java ? value === null ? /"N"/ : /"Stransported"/
        : value === null ? /:null/ : /"transported"/);
      assert.doesNotMatch(payload, /javaObject|PROMISE_RESULT_FAILED/);
    } finally { stream.abort(); output.destroy(); }
  }
});

test('production Flight redacts rejected promise results while the server observes the original failure', async () => {
  for (const java of [false, true]) {
    let reject, first;
    const pending = new Promise((resolve, fail) => { reject = fail; });
    const firstChunk = new Promise(resolve => { first = resolve; });
    const chunks = [], errors = [];
    let bytes = 0;
    const output = new Writable({write(chunk, encoding, complete) {
      bytes += chunk.length;
      if (bytes > 65536) { complete(new Error('Oversized Flight result')); return; }
      chunks.push(chunk); first(); complete();
    }});
    const tree = java ? server.promise('alpha', client, pending)
      : createElement(client, {request: 'alpha', message: pending});
    const stream = renderToPipeableStream(tree, manifest, {onError(error) {
      errors.push(error); return 'PROMISE_RESULT_FAILED';
    }});
    const done = finished(output, {cleanup: true});
    // Observe sink errors even when waiting for the first metadata chunk.
    done.catch(() => first());
    try {
      stream.pipe(output);
      await firstChunk;
      assert.equal(errors.length, 0);
      reject(new Error('SERVER_PROMISE_PRIVATE_RESULT_271'));
      await done;
      const payload = Buffer.concat(chunks).toString('utf8');
      assert.equal(errors.length, 1);
      assert.match(String(errors[0]), /SERVER_PROMISE_PRIVATE_RESULT_271/);
      assert.match(payload, /PROMISE_RESULT_FAILED/);
      assert.doesNotMatch(payload, /SERVER_PROMISE_PRIVATE_RESULT_271|\/private\/|\.java:/);
    } finally {
      stream.abort(); output.destroy(); reject(new Error('Disposed fixture'));
    }
  }
});
