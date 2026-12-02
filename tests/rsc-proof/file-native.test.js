import {test} from 'node:test';
import assert from 'node:assert/strict';
import {execFile} from 'node:child_process';
import {promisify} from 'node:util';
import {Readable} from 'node:stream';
import {fileURLToPath} from 'node:url';

if (process.argv.includes('--serialize')) {
  // A distinct process selects React's actual server condition, exactly as the
  // real Flight host does. No handwritten binary envelope replaces Flight.
  const {renderToPipeableStream} = await import('react-server-dom-webpack/server.node');
  const file = new File([new Uint8Array([0, 255, 128, 65])], 'sample.bin',
    {type: 'application/octet-stream', lastModified: 123});
  renderToPipeableStream({file, name: file.name, lastModified: file.lastModified}, {}, {
    onError(error) { process.stderr.write(String(error)); process.exitCode = 1; }
  }).pipe(process.stdout);
} else {
  test('pinned native Flight transports File bytes as Blob and requires explicit filename/timestamp data', async () => {
    const {stdout, stderr} = await promisify(execFile)(process.execPath,
      ['--conditions=react-server', fileURLToPath(import.meta.url), '--serialize'],
      {encoding: 'buffer', maxBuffer: 1024 * 1024, timeout: 5000});
    assert.equal(stderr.length, 0);
    const {createFromNodeStream} = await import('react-server-dom-webpack/client.node');
    const value = await createFromNodeStream(Readable.from([stdout]),
      {moduleMap: {}, serverModuleMap: {}, moduleLoading: null});
    assert.equal(value.file instanceof Blob, true);
    assert.equal(value.file instanceof File, false);
    assert.equal(value.file.name, undefined);
    assert.equal(value.file.lastModified, undefined);
    assert.equal(value.file.type, 'application/octet-stream');
    assert.deepEqual([...new Uint8Array(await value.file.arrayBuffer())], [0, 255, 128, 65]);
    assert.equal(value.name, 'sample.bin');
    assert.equal(value.lastModified, 123);
  });
}
