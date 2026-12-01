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
  const errors = [];
  page.on('pageerror', error => errors.push(error.message));
  const pid = async () => (await (await request.get('/__jx_dev/backend')).json()).pid;
  const restarted = previous => expect.poll(async () => {
    try { const current = await pid(); return current > 0 && current !== previous; }
    catch { return false; }
  }, { timeout: 60_000 }).toBe(true);
  const firstPid = await pid();
  const backend = 'server/src/main/java/' + pkg + '/server/Greetings.java';
  const backendTest = 'server/src/test/java/' + pkg + '/server/GreetingHttpTest.java';
  const app = 'web/src/main/jx/' + pkg + '/web/App.jx';
  await page.goto('/');
  await page.getByRole('button', { name: 'count is 0', exact: true }).click();
  await page.getByRole('button', { name: 'count is 1', exact: true }).click();
  await edit(app, 'Vite + React</h1>', 'Vite + Spring</h1>');
  await expect(page.getByRole('heading', { name: 'Vite + Spring' })).toBeVisible({ timeout: 10_000 });
  await expect(page.getByRole('button', { name: 'count is 2', exact: true })).toBeVisible();
  await edit('web/src/main/web/App.css', '#root {', '#root { outline: 3px solid rgb(19, 23, 29);');
  await expect(page.locator('#root')).toHaveCSS('outline-color', 'rgb(19, 23, 29)');
  await edit(app, '"count is "', '"clicks "');
  await expect(page.getByRole('button', { name: 'clicks 2', exact: true })).toBeVisible({ timeout: 15_000 });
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
  await edit(backendTest, '"Hello, Ada!"', '"Welcome, Ada!"');
  await edit(backend, '"Hello, "', '"Welcome, "');
  await restarted(firstPid);
  const secondPid = await pid();
  expect(await (await request.get('/__jx_dev/version')).json()).toEqual(frontendBefore);
  await expect(page.getByLabel('Name', { exact: true })).toHaveValue('Ada');
  await page.getByRole('button', { name: 'Send greeting', exact: true }).click();
  await expect(page.getByRole('status')).toHaveText('Welcome, Ada!');
  // A broken backend leaves the current server and browser usable.
  const validBackend = await read(backend);
  const logBefore = (await readFile(process.env.JX_SPRING_DEV_LOG, 'utf8')).length;
  await writeFile(file(backend), validBackend + '\ninvalid Java source\n');
  await expect.poll(async () => (await readFile(process.env.JX_SPRING_DEV_LOG, 'utf8')).slice(logBefore),
    { timeout: 60_000 }).toContain('Development build failed; previous browser and backend remain available');
  expect(await pid()).toBe(secondPid);
  await page.getByRole('button', { name: 'Send greeting', exact: true }).click();
  await expect(page.getByRole('status')).toHaveText('Welcome, Ada!');
  await writeFile(file(backend), validBackend + '\n// repaired backend\n');
  await restarted(secondPid);
  // Tests can pass while executable startup fails. Roll back to the stable JAR.
  const application = 'server/src/main/java/' + pkg + '/server/Application.java';
  const validApplication = await read(application);
  const rollbackOffset = (await readFile(process.env.JX_SPRING_DEV_LOG, 'utf8')).length;
  await edit(application, 'SpringApplication.run(Application.class, arguments);',
    'if (arguments.length > 0) throw new IllegalStateException("startup proof failure"); SpringApplication.run(Application.class, arguments);');
  await expect.poll(async () => (await readFile(process.env.JX_SPRING_DEV_LOG, 'utf8')).slice(rollbackOffset),
    { timeout: 60_000 }).toContain('Restored previous Spring JAR');
  await page.getByRole('button', { name: 'Send greeting', exact: true }).click();
  await expect(page.getByRole('status')).toHaveText('Welcome, Ada!');
  const rollbackPid = await pid();
  await writeFile(file(application), validApplication + '\n// restored startup\n');
  await restarted(rollbackPid);
  // Changing an endpoint changes the contract fingerprint and both generated halves.
  const oldSchema = (await read('web/target/generated-sources/jx-http/' + pkg + '/contract/GreetingApiClient.java'))
    .match(/SCHEMA = "([a-f0-9]{64})"/)[1];
  const beforeContract = await pid();
  await page.getByLabel('Name', { exact: true }).fill('Draft preserved');
  const apiDemo = 'web/src/main/jx/' + pkg + '/web/ApiDemo.jx';
  const validApiDemo = await read(apiDemo);
  const contractOffset = (await readFile(process.env.JX_SPRING_DEV_LOG, 'utf8')).length;
  await writeFile(file(apiDemo), validApiDemo + '\ninvalid Java source\n');
  await edit(backendTest, 'origin + "/api/greeting"', 'origin + "/api/greeting-v2"');
  await edit('contract/src/main/java/' + pkg + '/contract/GreetingApi.java', '"/api/greeting"', '"/api/greeting-v2"');
  await expect.poll(async () => (await readFile(process.env.JX_SPRING_DEV_LOG, 'utf8')).slice(contractOffset),
    { timeout: 60_000 }).toContain('Development build failed; previous browser and backend remain available');
  expect(await pid()).toBe(beforeContract);
  await page.getByRole('button', { name: 'Send greeting', exact: true }).click();
  await expect(page.getByRole('status')).toHaveText('Welcome, Draft preserved!');
  await writeFile(file(apiDemo), validApiDemo);
  await expect.poll(async () => (await readFile(process.env.JX_SPRING_DEV_LOG, 'utf8')),
    { timeout: 120_000 }).toContain('contract generation committed');
  expect(await pid()).not.toBe(beforeContract);
  await expect(page.getByLabel('Name', { exact: true })).toHaveValue('Draft preserved');
  const stale = await request.post('/api/greeting-v2', { headers: { 'X-JX-Schema': oldSchema }, data: { name: 'Stale' } });
  expect(stale.status()).toBe(409);
  await page.getByRole('button', { name: 'Send greeting', exact: true }).click();
  await expect(page.getByRole('status')).toHaveText('Welcome, Draft preserved!');
  expect(errors).toEqual([]);
});
