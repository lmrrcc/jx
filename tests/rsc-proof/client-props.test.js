// Framework protocol checks in a normal React process. The real compiled Java
// module supplies the codec/component; Flight runs separately with react-server.
import {test} from 'node:test';
import assert from 'node:assert/strict';
import {createElement} from 'react';
import {renderToStaticMarkup} from 'react-dom/server';
import {readFile, writeFile, mkdtemp, rm, copyFile} from 'node:fs/promises';
import {tmpdir} from 'node:os';
import {join} from 'node:path';
import {pathToFileURL, fileURLToPath} from 'node:url';
import {createRequire} from 'node:module';
import {createHash} from 'node:crypto';
import {Counter} from './client/target/jx/references/ssr/counter-client.mjs';
import {clientReferences, nullableClientModule, nullableClientElement, originalClientPropsFailure} from './client/target/browser/application.js';

const require = createRequire(import.meta.url);
const hash = bytes => createHash('sha256').update(bytes).digest('hex');
const generated = new URL('./client/target/jx/references/', import.meta.url);
const envelope = (props = '5\nalpha') => ({__jxClient: 'counter.client.v1', __jxSchema: 'counter-props-v1', __jxProps: props});
const render = props => renderToStaticMarkup(createElement(Counter, props));

test('generated normal-React bootstrap uses the real Java shared codec and stable native export', () => {
  const module = clientReferences();
  assert.equal(clientReferences(), module);
  assert.deepEqual(Object.keys(module.byId), ['counter.client.v1', 'notes.native-client.v1', 'promise.client.v1', 'file.client.v1', 'date.client.v1', 'dates.client.v1','bigint.client.v1','binary.client.v1','binary-kinds.client.v1']);
  assert.equal(module.byId['counter.client.v1'], Counter);
  assert.equal(Object.getPrototypeOf(module.byId), null);
  assert.ok(Object.isFrozen(module) && Object.isFrozen(module.byId));
  assert.deepEqual(module.describe(Counter), {id: 'counter.client.v1', schema: 'counter-props-v1'});
  assert.equal(module.describe(() => {}), null, 'foreign functions receive no module attestation');
  assert.equal(render(envelope()), renderToStaticMarkup(createElement('button', null, 'alpha: 5')));
  assert.equal(render(envelope('7\nbravo')), renderToStaticMarkup(createElement('button', null, 'bravo: 7')));
});

test('ID/schema and encoded bounds reject before the Java decoder and leave later renders usable', () => {
  for (const props of [
    {...envelope('not a valid counter'), __jxClient: 'wrong.id'},
    {...envelope('not a valid counter'), __jxSchema: 'wrong-version'},
    {...envelope(), __jxSchema: 'x'.repeat(129)}
  ]) assert.throws(() => render(props), /Client props contract differs/);
  assert.throws(() => render(envelope('x'.repeat(65537))), /Client props payload exceeds limit/);
  for (const payload of [null, 7, {}, ['5', 'alpha']])
    assert.throws(() => render(envelope(payload)), /Invalid client props field/);
  assert.throws(() => render({...envelope(), unexpected: 'not part of this schema'}), /Unexpected client props field/);
  // These enter the actual Java codec; no JavaScript duplicate parser validates them.
  for (const payload of ['', '101\nalpha', '5\n../private', '05\nalpha']) assert.throws(() => render(envelope(payload)));
  assert.equal(render(envelope()), '<button>alpha: 5</button>');
});

test('native adapter rejects accessor fields without evaluating their getters', () => {
  // Deliberately invalid props fail in the adapter before reaching any hook. This
  // checks the adapter boundary only; all successful rendering above uses React.
  let reads = 0;
  const props = envelope();
  Object.defineProperty(props, '__jxProps', {get() { reads++; return '5\nalpha'; }});
  assert.throws(() => Counter(props), /Invalid client props field/);
  assert.equal(reads, 0);
});

test('a codec-defined null crosses the native binding and decoder failures preserve their Java identity', () => {
  const component = nullableClientModule().byId['probe.nullable'];
  // Actual React invokes both Java binding and decoder. Null is an application
  // codec value, not a missing envelope or an invented default object.
  assert.equal(renderToStaticMarkup(nullableClientElement(component)), 'none');
  assert.equal(renderToStaticMarkup(createElement(component,
    {__jxClient: 'probe.nullable', __jxSchema: 'nullable-v1', __jxProps: 'Shello'})), 'hello');
  let failure;
  try { renderToStaticMarkup(createElement(component,
    {__jxClient: 'probe.nullable', __jxSchema: 'nullable-v1', __jxProps: 'throw'})); }
  catch (error) { failure = error; }
  assert.ok(failure, 'the required decoding operation must fail');
  assert.equal(originalClientPropsFailure(failure), true, 'React receives the exact Java Throwable thrown by the codec');
  assert.equal(renderToStaticMarkup(nullableClientElement(component)), 'none');
});

test('generated bootstrap rejects missing, extra and misattested runtime exports', async () => {
  const source = await readFile(new URL('ssr/counter-client.mjs', generated), 'utf8');
  const importLine = /^import \{clientReferences as __jxBootstrap\} from [^\n]+;$/m;
  assert.ok(importLine.test(source));
  const folder = await mkdtemp(join(tmpdir(), 'jx-client-bootstrap-'));
  try {
    const declared = '{' + Object.keys(clientReferences().byId).map(id => JSON.stringify(id) + ': () => {}').join(',') + '}';
    const variants = [
      ["({byId: {}, describe: () => null})", /differs from manifest/],
      ["({byId: {'counter.client.v1': () => {}, extra: () => {}}, describe: () => null})", /differs from manifest/],
      ["({byId: " + declared + ", describe: () => null})", /Runtime client contract differs/],
      ["({byId: " + declared + ", describe: () => ({id: 'wrong', schema: 'counter-props-v1'})})", /Runtime client contract differs/],
      ["({byId: " + declared + ", describe: () => ({id: 'counter.client.v1', schema: 'wrong'})})", /Runtime client contract differs/]
    ];
    for (let index = 0; index < variants.length; index++) {
      const [module, expected] = variants[index];
      const file = join(folder, 'invalid-' + index + '.mjs');
      await writeFile(file, source.replace(importLine, 'const __jxBootstrap = () => ' + module + ';'));
      await assert.rejects(import(pathToFileURL(file).href), expected);
    }
  } finally { await rm(folder, {recursive: true, force: true}); }
});

test('late registry provenance rejects modified entry bytes without rewriting shared artifacts', async () => {
  const config = require(fileURLToPath(new URL('config.cjs', generated)));
  config.verify();
  const entry = new URL('./client/target/browser/application.js', import.meta.url);
  const original = await readFile(entry);
  const folder = await mkdtemp(join(tmpdir(), 'jx-client-entry-'));
  try {
    const originalLedger = await readFile(new URL('inputs.json', generated));
    const inputs = JSON.parse(originalLedger);
    const input = inputs.files.find(value => value.path === fileURLToPath(entry));
    assert.ok(input, 'the generated ledger must bind the real compiled client entry');
    // Other test files import the shared entry concurrently. Only this private
    // copy may be changed by fault injection; the remaining inputs stay read-only.
    input.path = join(folder, 'application.js');
    await copyFile(entry, input.path);
    const ledger = Buffer.from(JSON.stringify(inputs) + '\n');
    const source = await readFile(new URL('config.cjs', generated), 'utf8');
    await copyFile(new URL('manifest.json', generated), join(folder, 'manifest.json'));
    await writeFile(join(folder, 'inputs.json'), ledger);
    await writeFile(join(folder, 'config.cjs'), source.replace(hash(originalLedger), hash(ledger)));
    const isolated = require(join(folder, 'config.cjs'));
    assert.equal(isolated.verify().build, config.manifest.build);
    const altered = Buffer.from(original);
    altered[0] ^= 1; // Same length: rejection must inspect the bytes, not only file size.
    await writeFile(input.path, altered);
    assert.throws(() => isolated.verify(), /Stale reference input/);
    assert.equal(hash(await readFile(entry)), hash(original), 'fault injection must leave the shared compiled module unchanged');
    config.verify();
    await writeFile(input.path, original);
    assert.equal(isolated.verify().build, config.manifest.build);
  } finally { await rm(folder, {recursive: true, force: true}); }
  config.verify();
});
