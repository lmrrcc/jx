import { test, expect } from '@playwright/test';
import { readFile, writeFile } from 'node:fs/promises';
import path from 'node:path';

const project = process.env.JX_SPRING_DEV_PROJECT;
const pkg = 'consumer/proof/app';
const file = relative => path.join(project, relative);
const read = relative => readFile(file(relative), 'utf8');
async function edit(relative, from, to) {
  const source = await read(relative);
  expect(source).toContain(from);
  await writeFile(file(relative), source.replace(from, to));
}

test('one Spring origin owns fast frontend updates, isolated backend restarts and coordinated contracts', async ({ page, request }) => {
  await page.addInitScript(() => {
    globalThis.springHotVersion = 0;
    window.addEventListener('jx:hot-update', event => { globalThis.springHotVersion = event.detail.version; });
  });
  const browserCommitted = async () => {
    const published = await (await request.get('/__jx_dev/version')).json();
    await expect.poll(() => page.evaluate(() => globalThis.springHotVersion)).toBe(published.version);
  };
  const errors = [];
  page.on('pageerror', error => errors.push(error.message));
  const pid = async () => (await (await request.get('/__jx_dev/backend')).json()).pid;
  const developmentLog = () => readFile(process.env.JX_SPRING_DEV_LOG, 'utf8');
  // A changed pid is not a restart: restoring the previous JAR after a failed startup
  // changes it too. Wait for the coordinator's own verdict on the edits made since
  // `offset`, and stop at once when it reports that the update was rolled back.
  const restarted = async offset => {
    let restartedPid = 0;
    await expect.poll(async () => {
      const verdict = (await developmentLog()).slice(offset);
      const rolledBack = verdict.match(/Development update failed[^\n]*/);
      if (rolledBack) throw new Error('Expected a backend restart, but the coordinator reported: ' + rolledBack[0]);
      const committed = verdict.match(/JX backend restarted backendPid=(\d+)/);
      restartedPid = committed ? Number(committed[1]) : 0;
      return restartedPid > 0;
    }).toBe(true);
    expect(await pid()).toBe(restartedPid);
    return restartedPid;
  };
  const firstPid = await pid();
  const backend = 'server/src/main/java/' + pkg + '/server/Greetings.java';
  const backendTest = 'server/src/test/java/' + pkg + '/server/GreetingHttpTest.java';
  const app = 'web/src/main/jx/' + pkg + '/web/App.jx';
  await page.goto('/');
  await page.getByRole('button', { name: 'count is 0', exact: true }).click();
  await page.getByRole('button', { name: 'count is 1', exact: true }).click();
  await edit(app, 'Vite + React</h1>', 'Vite + Spring</h1>');
  await expect(page.getByRole('heading', { name: 'Vite + Spring' })).toBeVisible();
  await expect(page.getByRole('button', { name: 'count is 2', exact: true })).toBeVisible();
  await edit('web/src/main/web/App.css', '#root {', '#root { outline: 3px solid rgb(19, 23, 29);');
  await expect(page.locator('#root')).toHaveCSS('outline-color', 'rgb(19, 23, 29)');
  await edit(app, '"count is "', '"clicks "');
  await expect(page.getByRole('button', { name: 'clicks 2', exact: true })).toBeVisible();
  expect(await pid()).toBe(firstPid);
  // Spring keeps API routing and unknown paths; a foreign Origin cannot read development assets.
  expect((await request.get('/api/missing')).status()).toBe(404);
  expect((await request.get('/missing-route')).status()).toBe(404);
  expect((await request.get('/application.js', { headers: { Origin: 'https://unrelated.example' } })).status()).toBe(403);
  await page.goto('/api-demo');
  await page.getByLabel('Name', { exact: true }).fill('Ada');
  await page.getByRole('button', { name: 'Send greeting', exact: true }).click();
  await expect(page.getByRole('status')).toHaveText('Hello, Ada!');
  const frontendBefore = await (await request.get('/__jx_dev/version')).json();
  const firstRestart = (await developmentLog()).length;
  await edit(backendTest, '"Hello, Ada!"', '"Welcome, Ada!"');
  await edit(backend, '"Hello, "', '"Welcome, "');
  const secondPid = await restarted(firstRestart);
  expect(secondPid).not.toBe(firstPid);
  expect(await (await request.get('/__jx_dev/version')).json()).toEqual(frontendBefore);
  await expect(page.getByLabel('Name', { exact: true })).toHaveValue('Ada');
  await page.getByRole('button', { name: 'Send greeting', exact: true }).click();
  await expect(page.getByRole('status')).toHaveText('Welcome, Ada!');
  // A broken backend leaves the current server and browser usable.
  const validBackend = await read(backend);
  const logBefore = (await readFile(process.env.JX_SPRING_DEV_LOG, 'utf8')).length;
  await writeFile(file(backend), validBackend + '\ninvalid Java source\n');
  await expect.poll(async () => (await readFile(process.env.JX_SPRING_DEV_LOG, 'utf8')).slice(logBefore)).toContain('Development build failed; previous browser and backend remain available');
  expect(await pid()).toBe(secondPid);
  await page.getByRole('button', { name: 'Send greeting', exact: true }).click();
  await expect(page.getByRole('status')).toHaveText('Welcome, Ada!');
  const repair = (await developmentLog()).length;
  await writeFile(file(backend), validBackend + '\n// repaired backend\n');
  expect(await restarted(repair)).not.toBe(secondPid);
  // Tests can pass while executable startup fails. Roll back to the stable JAR.
  const application = 'server/src/main/java/' + pkg + '/server/Application.java';
  const validApplication = await read(application);
  const rollbackOffset = (await readFile(process.env.JX_SPRING_DEV_LOG, 'utf8')).length;
  await edit(application, 'SpringApplication.run(Application.class, arguments);',
    'if (arguments.length > 0) throw new IllegalStateException("startup proof failure"); SpringApplication.run(Application.class, arguments);');
  await expect.poll(async () => (await readFile(process.env.JX_SPRING_DEV_LOG, 'utf8')).slice(rollbackOffset)).toContain('Restored previous Spring JAR');
  await page.getByRole('button', { name: 'Send greeting', exact: true }).click();
  await expect(page.getByRole('status')).toHaveText('Welcome, Ada!');
  // The rollback ends with its own failure verdict; the next restart is judged after it.
  await expect.poll(async () => (await developmentLog()).slice(rollbackOffset)).toContain('Development update failed; previous generation retained');
  const rollbackPid = await pid();
  const restoredStartup = (await developmentLog()).length;
  await writeFile(file(application), validApplication + '\n// restored startup\n');
  const beforeContract = await restarted(restoredStartup);
  expect(beforeContract).not.toBe(rollbackPid);
  // Changing an endpoint changes the contract fingerprint and both generated halves.
  const oldSchema = (await read('web/target/generated-sources/jx-http/' + pkg + '/contract/GreetingApiClient.java'))
    .match(/SCHEMA = "([a-f0-9]{64})"/)[1];
  await page.getByLabel('Name', { exact: true }).fill('Draft preserved');
  const apiDemo = 'web/src/main/jx/' + pkg + '/web/ApiDemo.jx';
  const validApiDemo = await read(apiDemo);
  const contractOffset = (await readFile(process.env.JX_SPRING_DEV_LOG, 'utf8')).length;
  await writeFile(file(apiDemo), validApiDemo + '\ninvalid Java source\n');
  await edit(backendTest, 'origin + "/api/greeting"', 'origin + "/api/greeting-v2"');
  await edit('contract/src/main/java/' + pkg + '/contract/GreetingApi.java', '"/api/greeting"', '"/api/greeting-v2"');
  await expect.poll(async () => (await readFile(process.env.JX_SPRING_DEV_LOG, 'utf8')).slice(contractOffset)).toContain('Development build failed; previous browser and backend remain available');
  expect(await pid()).toBe(beforeContract);
  await page.getByRole('button', { name: 'Send greeting', exact: true }).click();
  await expect(page.getByRole('status')).toHaveText('Welcome, Draft preserved!');
  await writeFile(file(apiDemo), validApiDemo);
  await expect.poll(async () => (await readFile(process.env.JX_SPRING_DEV_LOG, 'utf8'))).toContain('contract generation committed');
  expect(await pid()).not.toBe(beforeContract);
  await browserCommitted();
  await expect(page.getByLabel('Name', { exact: true })).toHaveValue('Draft preserved');
  const stale = await request.post('/api/greeting-v2', { headers: { 'X-JX-Schema': oldSchema }, data: { name: 'Stale' } });
  expect(stale.status()).toBe(409);
  await page.getByRole('button', { name: 'Send greeting', exact: true }).click();
  await expect(page.getByRole('status')).toHaveText('Welcome, Draft preserved!');
  // Maven sees valid saved sources, but PREPARE must compile the editor snapshot.
  // Repairing only that buffer must retry the coordinated contract transaction.
  const descriptor = JSON.parse(await read('web/target/jx/editor-session.json'));
  let owner = '', revision = 0;
  const preview = async (action, buffers = []) => {
    const response = await fetch(descriptor.endpoint, { method: 'POST',
      headers: { Authorization: 'Bearer ' + descriptor.token, 'Content-Type': 'application/json' },
      body: JSON.stringify({ protocol: 1, action, owner, revision, buffers }) });
    expect(response.status).toBe(200);
    return response.json();
  };
  owner = (await preview('CLAIM')).owner;
  let renewalFailure;
  const renewal = setInterval(() => preview('STATUS').catch(error => { renewalFailure = error; }), 5000);
  try {
    revision++;
    await preview('REPLACE', [{ path: apiDemo.substring(4), version: 1, text: validApiDemo + '\ninvalid Java source\n' }]);
    const editorPid = await pid();
    const editorOffset = (await readFile(process.env.JX_SPRING_DEV_LOG, 'utf8')).length;
    await edit(backendTest, 'origin + "/api/greeting-v2"', 'origin + "/api/greeting-v3"');
    await edit('contract/src/main/java/' + pkg + '/contract/GreetingApi.java', '"/api/greeting-v2"', '"/api/greeting-v3"');
    await expect.poll(async () => (await readFile(process.env.JX_SPRING_DEV_LOG, 'utf8')).slice(editorOffset)).toContain('Development update failed; previous generation retained');
    expect(await pid()).toBe(editorPid);
    expect(await read(apiDemo)).toBe(validApiDemo);
    await page.getByRole('button', { name: 'Send greeting', exact: true }).click();
    await expect(page.getByRole('status')).toHaveText('Welcome, Draft preserved!');
    revision++;
    await preview('REPLACE', [{ path: apiDemo.substring(4), version: 2, text: validApiDemo + '\n// unsaved repair\n' }]);
    await expect.poll(async () => (await readFile(process.env.JX_SPRING_DEV_LOG, 'utf8')).slice(editorOffset)).toContain('contract generation committed');
    expect(await pid()).not.toBe(editorPid);
    await browserCommitted();
    await expect(page.getByLabel('Name', { exact: true })).toHaveValue('Draft preserved');
    const greeting = page.waitForResponse(response => response.url().endsWith('/api/greeting-v3') && response.status() === 200);
    await page.getByRole('button', { name: 'Send greeting', exact: true }).click();
    await greeting;
    await expect(page.getByRole('status')).toHaveText('Welcome, Draft preserved!');
    expect(await read(apiDemo)).toBe(validApiDemo);
    expect(renewalFailure).toBeUndefined();
  } finally { clearInterval(renewal); await preview('RELEASE'); }
  expect(errors).toEqual([]);
});
