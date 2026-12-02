import {test, expect} from '@playwright/test';
import {Readable} from 'node:stream';
import {readFile, readdir} from 'node:fs/promises';
import {encodeReply, createFromNodeStream, createServerReference} from 'react-server-dom-webpack/client.node';
const origin = 'http://127.0.0.1:' + (process.env.ACTIONS_PORT || '59185');
const key = 'jx-server-functions-local-proof-key-2026';
const marker = 'JX_NOTE_SERVER_SECRET_DO_NOT_SERIALIZE';
const schema = id => id === 'notes.save.v1' ? 'note-state.v1' : 'note-preview-input.v1/note-preview-output.v1';
async function admin(context, path, value = {}) {
  const result = await context.request.post(origin + '/__test/' + path, {headers: {'X-Fixture-Key': key}, data: value});
  expect(result.status()).toBe(200);
  return result.json();
}
async function login(context, subject = 'alice') { return (await admin(context, 'session', {subject})).csrf; }
async function wire(args) {
  const data = await encodeReply(args);
  const request = new Request(origin, {method: 'POST', body: data});
  return {data: Buffer.from(await request.arrayBuffer()), type: request.headers.get('content-type')};
}
async function post(context, side, csrf, id, args, extra = {}) {
  const encoded = await wire(args);
  return context.request.post(origin + '/action?side=' + side, {headers: {Origin: origin, 'X-JX-CSRF': csrf,
    'X-JX-Action': id, 'X-JX-Build': 'notes-proof-v1', 'X-JX-Schema': schema(id),
    'X-JX-Operation': crypto.randomUUID(), 'Content-Type': encoded.type, ...extra}, data: encoded.data});
}
function fields(note, title) { const data = new FormData(); data.set('note', note); data.set('title', title); return data; }
async function decoded(response) {
  expect(response.status()).toBe(200);
  const text = await response.body();
  expect(text.toString()).not.toContain(marker);
  return createFromNodeStream(Readable.from([text]), {moduleMap: {}, serverModuleMap: {}, moduleLoading: null});
}
test.beforeEach(async ({context}) => { await login(context); await admin(context, 'reset'); });

test('Java records cross real Flight; native action queue supplies previous state and pending form status', async ({page, context}, info) => {
  const errors = []; page.on('pageerror', error => errors.push(error.message));
  await page.goto('/?side=' + info.project.name);
  await expect(page.getByTestId('saved')).toHaveText('First note:0:READY');
  await page.getByLabel('Title', {exact: true}).fill('local preview');
  await expect(page.getByTestId('state-identity')).toHaveText('same');
  const previewGate = await admin(context, 'gate', {side: info.project.name});
  await page.getByRole('button', {name: 'Preview on server', exact: true}).click();
  await expect(page.getByTestId('preview-pending')).toHaveText('true');
  await expect(page.getByTestId('preview')).toHaveText('not requested');
  await admin(context, 'release', previewGate);
  await expect(page.getByTestId('preview')).toHaveText('LOCAL PREVIEW');
  await expect(page.getByTestId('preview-pending')).toHaveText('false');

  const gate = await admin(context, 'gate', {side: info.project.name});
  await page.getByLabel('Title', {exact: true}).fill('First committed');
  await page.getByRole('button', {name: 'Save note', exact: true}).click();
  await expect(page.getByTestId('form-pending')).toHaveText('true');
  await expect(page.getByTestId('action-pending')).toHaveText('true');
  await page.getByLabel('Title', {exact: true}).fill('Second committed');
  await page.getByRole('button', {name: 'Save note', exact: true}).click();
  await expect.poll(async () => (await admin(context, 'status')).active).toBe(1);
  await admin(context, 'release', gate);
  await expect(page.getByTestId('saved')).toHaveText('Second committed:2:SAVED');
  await page.getByRole('button', {name: 'Rerender form', exact: true}).click();
  await expect(page.getByTestId('pulse')).toHaveText('1');
  await expect(page.getByTestId('state-identity')).toHaveText('same');
  await expect(page.getByTestId('form-pending')).toHaveText('false');
  await expect(page.getByTestId('action-pending')).toHaveText('false');
  expect((await admin(context, 'status')).writes[info.project.name]).toBe(2);
  await page.getByLabel('Title', {exact: true}).fill('   ');
  await page.getByRole('button', {name: 'Save note', exact: true}).click();
  await expect(page.getByTestId('saved')).toHaveText('Second committed:2:INVALID');
  expect((await admin(context, 'status')).writes[info.project.name]).toBe(2);
  const markup = '<img src=x onerror="window.injectionRan=true">';
  await page.getByLabel('Title', {exact: true}).fill(markup);
  await page.getByRole('button', {name: 'Save note', exact: true}).click();
  await expect(page.getByTestId('saved')).toHaveText(markup + ':3:SAVED');
  await expect(page.locator('img')).toHaveCount(0);
  expect(await page.evaluate(() => window.injectionRan)).toBeUndefined();
  expect(errors).toEqual([]);
});

test('separate verified users settle interleaved actions without sharing request identity or note state', async ({page, context, browser}, info) => {
  const bob = await browser.newContext({baseURL: origin});
  try {
    await login(bob, 'bob');
    const other = await bob.newPage();
    await Promise.all([page.goto('/?side=' + info.project.name), other.goto('/?side=' + info.project.name)]);
    const aliceGate = await admin(context, 'gate', {side: info.project.name});
    const bobGate = await admin(bob, 'gate', {side: info.project.name});
    await page.getByLabel('Title', {exact: true}).fill('Alice private');
    await other.getByLabel('Title', {exact: true}).fill('Bob private');
    await page.getByRole('button', {name: 'Save note', exact: true}).click();
    await other.getByRole('button', {name: 'Save note', exact: true}).click();
    await expect.poll(async () => (await admin(context, 'status')).active).toBe(2);
    await admin(bob, 'release', bobGate);
    await expect(other.getByTestId('saved')).toHaveText('Bob private:1:SAVED');
    await expect(page.getByTestId('saved')).toHaveText('First note:0:READY');
    await admin(context, 'release', aliceGate);
    await expect(page.getByTestId('saved')).toHaveText('Alice private:1:SAVED');
    await expect(other.getByTestId('saved')).toHaveText('Bob private:1:SAVED');
  } finally { await bob.close(); }
});

test('HTTP authority, codec schema, export allowlist and nested server-reference denial precede mutation', async ({context, playwright}, info) => {
  const csrf = await login(context), side = info.project.name;
  const args = ['0\nREADY\nForged browser title', fields('alice-note', 'Allowed')];
  for (const headers of [
    {'X-JX-CSRF': 'incorrect'}, {Origin: 'https://attacker.invalid'},
    {'X-JX-Build': 'stale'}, {'X-JX-Schema': 'wrong'}, {'X-JX-Action': 'notes.save.v1#preview'},
    {'X-JX-Action': '__proto__'}, {'X-JX-Action': 'counter.client.v1'}, {'X-JX-Action': 'notes.native-client.v1'}, {'X-JX-Operation': '../module'}
  ]) {
    const response = await post(context, side, csrf, 'notes.save.v1', args, headers);
    expect([400, 403]).toContain(response.status());
    expect(await response.json()).toEqual({error: 'REQUEST_REJECTED'});
  }
  const anonymous = await playwright.request.newContext();
  try { expect((await post({request: anonymous}, side, csrf, 'notes.save.v1', args)).status()).toBe(401); }
  finally { await anonymous.dispose(); }
  for (const payload of [[createServerReference('notes.save.v1#preview')], [new Array(257).fill('x')], ['x'.repeat(65537)]]) {
    expect((await post(context, side, csrf, 'notes.preview.v1', payload)).status()).toBe(400);
  }
  const files = fields('alice-note', 'File'); files.append('file', new Blob(['forbidden']), 'file.txt');
  expect((await post(context, side, csrf, 'notes.save.v1', ['0\nREADY\nFirst note', files])).status()).toBe(400);
  for (const invalid of ['01\nREADY\nFake', '0\nADMIN\nFake', '1000001\nREADY\nFake']) {
    await expect(decoded(await post(context, side, csrf, 'notes.save.v1', [invalid, fields('alice-note', 'Rejected')]))).rejects
      .toMatchObject({digest: expect.stringMatching(/^ACTION_FAILED_/)});
  }
  const crossTenant = await post(context, side, csrf, 'notes.save.v1', ['0\nREADY\nFake', fields('bob-note', 'Stolen')]);
  await expect(decoded(crossTenant)).rejects.toMatchObject({digest: expect.stringMatching(/^ACTION_FAILED_[a-f0-9]{48}$/)});
  expect((await admin(context, 'status')).writes[side]).toBe(0);
});

test('idempotent replay returns the original typed result; stale previous state cannot overwrite server-owned state', async ({context}, info) => {
  const csrf = await login(context), side = info.project.name;
  const args = ['0\nREADY\nForged title', fields('alice-note', 'Committed')];
  const operation = {'X-JX-Operation': 'same-request-id'};
  const first = await decoded(await post(context, side, csrf, 'notes.save.v1', args, operation));
  const second = await decoded(await post(context, side, csrf, 'notes.save.v1', args, operation));
  expect(typeof first).toBe('string'); expect(first).toBe('1\nSAVED\nCommitted'); expect(second).toBe(first);
  const stale = await decoded(await post(context, side, csrf, 'notes.save.v1', ['0\nSAVED\nMalicious', fields('alice-note', 'Stale overwrite')]));
  expect(stale).toBe('1\nCONFLICT\nCommitted');
  const changed = await post(context, side, csrf, 'notes.save.v1', ['0\nREADY\nFake', fields('alice-note', 'Different')], operation);
  await expect(decoded(changed)).rejects.toMatchObject({digest: expect.stringMatching(/^ACTION_FAILED_/)});
  expect((await admin(context, 'status')).writes[side]).toBe(1);
});

test('aborted gated request releases its owner and cannot mutate later; retry commits once', async ({context}, info) => {
  const csrf = await login(context), side = info.project.name;
  await admin(context, 'gate', {side});
  const controller = new AbortController();
  const encoded = await wire(['0\nREADY\nFirst note', fields('alice-note', 'Cancelled')]);
  const cookies = (await context.cookies()).map(value => value.name + '=' + value.value).join('; ');
  const running = fetch(origin + '/action?side=' + side, {method: 'POST', signal: controller.signal,
    headers: {Cookie: cookies, Origin: origin, 'X-JX-CSRF': csrf, 'X-JX-Action': 'notes.save.v1', 'X-JX-Build': 'notes-proof-v1',
      'X-JX-Schema': 'note-state.v1', 'X-JX-Operation': 'abort-retry', 'Content-Type': encoded.type}, body: encoded.data})
    .then(response => response.text()).then(() => 'completed', error => error.name);
  await expect.poll(async () => (await admin(context, 'status')).gates.some(gate => gate.active)).toBe(true);
  controller.abort(); expect(await running).toBe('AbortError');
  await expect.poll(async () => (await admin(context, 'status')).active).toBe(0);
  expect((await admin(context, 'status')).gates).toEqual([]);
  expect((await admin(context, 'status')).writes[side]).toBe(0);
  const result = await decoded(await post(context, side, csrf, 'notes.save.v1', ['0\nREADY\nFirst note', fields('alice-note', 'Retried')], {'X-JX-Operation': 'abort-retry'}));
  expect(result).toBe('1\nSAVED\nRetried');
  expect((await admin(context, 'status')).writes[side]).toBe(1);
});

test('actual production Flight redacts thrown server details and browser artifacts exclude server-only code', async ({context}, info) => {
  const csrf = await login(context);
  const response = await post(context, info.project.name, csrf, 'notes.preview.v1', ['fail-secret']);
  const raw = await response.text();
  expect(raw).not.toContain(marker); expect(raw).not.toContain('NoteActions'); expect(raw).not.toContain('IllegalStateException');
  await expect(decoded(response)).rejects.toMatchObject({digest: expect.stringMatching(/^ACTION_FAILED_[a-f0-9]{48}$/)});
  const server = await readFile('tests/rsc-proof/target/actions-server/server.cjs', 'utf8');
  expect(server).toContain(marker); // Positive control: the code really exists server-side.
  for (const name of await readdir('tests/rsc-proof/target/actions-site')) {
    if (!/\.(js|map|json)$/.test(name)) continue;
    const asset = await readFile('tests/rsc-proof/target/actions-site/' + name, 'utf8');
    expect(asset).not.toContain(marker); expect(asset).not.toContain('class NoteActions');
    expect(asset).not.toContain('NativeNotesServer');
  }
});
