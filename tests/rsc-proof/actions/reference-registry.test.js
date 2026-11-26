import test from 'node:test';
import assert from 'node:assert/strict';
import {createHash} from 'node:crypto';
import {mkdtemp, readFile, writeFile, rm, copyFile, mkdir, readdir} from 'node:fs/promises';
import {tmpdir} from 'node:os';
import {resolve, join} from 'node:path';
import {pathToFileURL} from 'node:url';
import {createRequire} from 'node:module';
import {runtime, describe} from './jx-actions.js';
import {runRequest} from './context.js';
import {PassThrough} from 'node:stream';
import {registerClientReference, renderToPipeableStream} from 'react-server-dom-webpack/server.node';

const directory = resolve('tests/rsc-proof/client/target/jx/references');
const require = createRequire(import.meta.url);
const generated = require(join(directory, 'config.cjs'));
const hash = bytes => createHash('sha256').update(bytes).digest('hex');

test('native Java slots retain real Flight references and Flight rejects an ordinary function without a fallback serializer', async () => {
  const client = registerClientReference(() => { throw new Error('Client invoked on server'); }, 'slot-client', 'NativeNotes');
  const counter = registerClientReference(() => { throw new Error('Counter invoked on server'); }, 'slot-client', 'Counter');
  const manifest = {'slot-client': {id:'slot-client', chunks:[], name:'*'}};
  async function render(preview) {
    const errors = [], chunks = [], output = new PassThrough(); let bytes = 0;
    output.on('data', part => { bytes += part.length; assert.ok(bytes <= 1048576); chunks.push(part); });
    const finished = new Promise((resolve, reject) => { output.once('end', resolve); output.once('error', reject); });
    const stream = renderToPipeableStream(runtime.renderNative(client,counter,preview,runtime.save,'alice-note'), manifest,
      {onError(error) { errors.push(error); return 'NATIVE_SLOT_REJECTED'; }});
    try { stream.pipe(output); await finished; return {wire:Buffer.concat(chunks).toString('utf8'), errors}; }
    finally { stream.abort(); output.destroy(); }
  }
  const valid = await render(runtime.preview);
  assert.deepEqual(valid.errors,[]);
  assert.match(valid.wire,/notes\.preview\.v1/); assert.match(valid.wire,/notes\.save\.v1/);
  assert.match(valid.wire,/Server-composed native children/);
  const invalid = await render(function unrelatedLocalFunction() { throw new Error('Must not invoke'); });
  assert.equal(invalid.errors.length,1);
  assert.match(invalid.errors[0].message,/Functions cannot be passed directly to Client Components/);
  assert.match(invalid.wire,/NATIVE_SLOT_REJECTED/);
  assert.equal(runtime.writes(),0);
});

test('generated JAR contracts identify actual TeaVM native exports before invocation', async () => {
  const manifest = generated.verify();
  const server = manifest.entries.filter(entry => entry.kind === 'FUNCTION' || entry.kind === 'FORM');
  assert.equal(server.length, 2);
  const exports = await import(pathToFileURL(join(directory, 'server/notes-server.mjs')));
  for (const entry of server) {
    assert.equal(exports[entry.exportName], runtime[entry.exportName]);
    assert.deepEqual(describe(exports[entry.exportName]),
      {kind: entry.kind, id: entry.id, input: entry.input, output: entry.output});
  }
  assert.throws(() => describe(() => {}));
  assert.throws(() => describe(exports.save.bind(null, '0\nREADY\nFirst note')),
    'A copied/bound reference does not inherit the original generation-owned export attestation');
  const result = await runRequest({subject: 'alice', tenant: 'alpha', action: 'notes.preview.v1', operation: 'registry-probe', ready: Promise.resolve()},
    () => exports.preview(' registry '));
  assert.equal(typeof result, 'string');
  assert.equal(result, 'REGISTRY');
  assert.equal(runtime.writes(), 0);
});

test('annotation/runtime ID and codec disagreements reject module startup before a handler call', async () => {
  const temporary = await mkdtemp(join(tmpdir(), 'jx-reference-export-'));
  try {
    const original = await readFile(join(directory, 'server/notes-server.mjs'), 'utf8');
    const source = original.replace(/from "[^"]+";/,
      'from ' + JSON.stringify(pathToFileURL(resolve('tests/rsc-proof/actions/jx-actions.js')).href) + ';');
    assert.notEqual(source, original);
    for (const [before, after] of [['notes.preview.v1', 'notes.preview.wrong'],
      ['note-preview-input.v1', 'wrong-input'], ['note-preview-output.v1', 'wrong-output'], ['FUNCTION', 'FORM']]) {
      const altered = source.replace(JSON.stringify(before), JSON.stringify(after));
      assert.notEqual(altered, source);
      const file = join(temporary, after + '.mjs');
      await writeFile(file, altered);
      await assert.rejects(import(pathToFileURL(file)), /Runtime server contract differs from generated registry/);
    }
    assert.equal(runtime.writes(), 0);
  } finally { await rm(temporary, {recursive: true, force: true}); }
});

test('declared handler names do not collide with module bindings or the metadata helper', async () => {
  const temporary = await mkdtemp(join(tmpdir(), 'jx-reference-names-'));
  try {
    const aliases = ['runtime', 'checked', 'describe', 'eval', 'arguments', '__jxRef0'];
    const source = await readFile(join(directory, 'server/notes-server.mjs'), 'utf8');
    const bootstrap = pathToFileURL(resolve('tests/rsc-proof/actions/jx-actions.js')).href;
    await writeFile(join(temporary, 'bridge.mjs'),
      'import {runtime as actual, describe} from ' + JSON.stringify(bootstrap) + ';\n' +
      'export {describe};\nexport const runtime = Object.freeze({...actual, ' +
      aliases.map(name => JSON.stringify(name) + ':actual.preview').join(',') + '});\n');
    for (const name of aliases) {
      const code = source.replace(/from "[^"]+";/, 'from "./bridge.mjs";')
        .replace('checked("preview",', 'checked(' + JSON.stringify(name) + ',')
        .replace(' as preview}', ' as ' + name + '}');
      assert.notEqual(code, source);
      const file = join(temporary, name + '.mjs'); await writeFile(file, code);
      const exports = await import(pathToFileURL(file));
      assert.equal(exports[name], runtime.preview);
      assert.equal(describe(exports[name]).id, 'notes.preview.v1');
    }
  } finally { await rm(temporary, {recursive: true, force: true}); }
});

test('build validation rejects stale producer bytes and removed input-ledger entries', async () => {
  generated.verify();
  const temporary = await mkdtemp(join(tmpdir(), 'jx-reference-inputs-'));
  try {
    const original = await readFile(join(directory, 'inputs.json'));
    const inputs = JSON.parse(original);
    assert.ok(inputs.files.length > 2);
    const producerIndex = inputs.files.findIndex(input => /rsc-proof-contract-[^/]+\.jar$/.test(input.path));
    assert.ok(producerIndex >= 0, 'The real consumer imports the packaged producer JAR, not only exploded classes');
    // Exercise the emitted validator against private copies. No shared producer,
    // generated artifact or cache is changed by this fault-injection test.
    const copied = [];
    for (const [index, input] of inputs.files.entries()) {
      const path = join(temporary, 'input-' + index);
      await copyFile(input.path, path);
      copied.push({...input, path});
    }
    const copiedDirectories = [];
    async function copyClasses(source, target) {
      await mkdir(target, {recursive: true});
      for (const entry of await readdir(source, {withFileTypes: true})) {
        if (entry.isDirectory()) await copyClasses(join(source, entry.name), join(target, entry.name));
        else if (entry.isFile() && entry.name.endsWith('.class')) await copyFile(join(source, entry.name), join(target, entry.name));
      }
    }
    for (const [index, input] of inputs.directories.entries()) {
      const path = join(temporary, 'classes-' + index);
      await copyClasses(input.path, path); copiedDirectories.push({...input, path});
    }
    const ledger = Buffer.from(JSON.stringify({files: copied, directories: copiedDirectories}) + '\n');
    const config = (await readFile(join(directory, 'config.cjs'), 'utf8')).replace(hash(original), hash(ledger));
    await copyFile(join(directory, 'manifest.json'), join(temporary, 'manifest.json'));
    await writeFile(join(temporary, 'inputs.json'), ledger);
    await writeFile(join(temporary, 'config.cjs'), config);
    const isolated = require(join(temporary, 'config.cjs'));
    assert.equal(isolated.verify().build, generated.manifest.build);
    const content = await readFile(copied[producerIndex].path);
    const changed = Buffer.from(content); changed[0] ^= 1;
    await writeFile(copied[producerIndex].path, changed);
    assert.throws(() => isolated.verify(), /Stale reference input; rebuild/);
    await writeFile(copied[producerIndex].path, content);
    assert.equal(isolated.verify().build, generated.manifest.build);
    assert.ok(copiedDirectories.length > 0);
    const added = join(copiedDirectories[0].path, 'NewUnindexed.class');
    await writeFile(added, Buffer.from([0xca, 0xfe, 0xba, 0xbe]));
    assert.throws(() => isolated.verify(), /Stale reference class directory/);
    await rm(added);
    assert.equal(isolated.verify().build, generated.manifest.build);
    await writeFile(join(temporary, 'inputs.json'), '[]\n');
    assert.throws(() => isolated.verify(), /Stale reference input ledger/);
  } finally { await rm(temporary, {recursive: true, force: true}); }
});

test('manifest tampering is rejected and public metadata has no host imports or private paths', async () => {
  const temporary = await mkdtemp(join(tmpdir(), 'jx-reference-manifest-'));
  try {
    const envelope = JSON.parse(await readFile(join(directory, 'manifest.json'), 'utf8'));
    envelope.payload.entries[0].id = 'forged.reference';
    await writeFile(join(temporary, 'manifest.json'), JSON.stringify(envelope));
    await copyFile(join(directory, 'config.cjs'), join(temporary, 'config.cjs'));
    assert.throws(() => require(join(temporary, 'config.cjs')).verify(), /Stale reference manifest/);
    const publicModule = await readFile(join(directory, 'public.mjs'), 'utf8');
    assert.equal(publicModule.includes('import '), false);
    assert.equal(publicModule.includes('require('), false);
    assert.equal(publicModule.includes(process.cwd()), false);
    assert.equal(publicModule.includes('verifiedContext'), false);
    assert.ok(generated.manifest.provenance.some(value => value.artifact.includes('rsc-proof-contract')));
  } finally { await rm(temporary, {recursive: true, force: true}); }
});
