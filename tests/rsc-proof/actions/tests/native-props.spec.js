import {test, expect} from '@playwright/test';
const origin = 'http://127.0.0.1:' + (process.env.ACTIONS_PORT || '59185');
const key = 'jx-server-functions-local-proof-key-2026';
async function admin(context, path, value = {}) {
  const response = await context.request.post(origin + '/__test/' + path, {headers: {'X-Fixture-Key': key}, data:value});
  expect(response.status()).toBe(200); return response.json();
}
test.beforeEach(async ({context}) => {
  await admin(context, 'session', {subject:'alice'}); await admin(context, 'reset');
});
test('StrictMode deferred native child suspends inside the authored boundary with a committed sibling', async ({page}, info) => {
  const errors = []; page.on('pageerror', error => errors.push(error.message));
  await page.goto('/?side=' + info.project.name + '&nativeProbe=1');
  const sibling = page.getByTestId('outside-child');
  await expect(sibling).toHaveText('Outside remains committed');
  await expect(page.locator('#app')).toContainText('Local child pending');
  const before = await sibling.elementHandle();
  await page.evaluate(() => globalThis.__releaseNativeChild());
  await expect(page.locator('output')).toHaveText('Resolved child');
  await expect(page.locator('#app')).not.toContainText('Local child pending');
  expect(await before.evaluate(node => node === document.querySelector('[data-testid="outside-child"]'))).toBe(true);
  expect(await page.evaluate(() => globalThis.__nativeChildErrors)).toEqual([]);
  expect(errors).toEqual([]);
});
for (const mode of ['pipe', 'web']) {
  test('shared native props preserve nested Flight children and action references through StrictMode SSR/hydration ' + mode, async ({page, context}, info) => {
    const errors = []; page.on('pageerror', error => errors.push(error.message));
    let release; const gate = new Promise(resolve => { release = resolve; });
    await page.route('**/assets/application.js', async route => { await gate; await route.continue(); });
    try {
      await page.goto('/native-props?side=' + info.project.name + '&renderer=' + mode + '&strict=1', {waitUntil:'commit'});
      const child = page.getByTestId('nested-server-child');
      await expect(child.getByRole('heading')).toHaveText('Server-composed native children');
      await expect(page.getByTestId('native-owner')).toHaveText('alice-note');
      await expect(child.getByRole('button')).toHaveText('nested: 5');
      const childNode = await child.elementHandle();
      const buttonNode = await child.getByRole('button').elementHandle();
      const inputNode = await page.getByLabel('Title', {exact:true}).elementHandle();
      expect((await admin(context, 'status')).writes[info.project.name]).toBe(0);
      release();
      await expect.poll(async () => ({
        hydrated: await page.locator('html').getAttribute('data-hydrated'),
        errors, reported: await page.evaluate(() => globalThis.__postbackErrors || [])
      })).toEqual({hydrated:'true', errors:[], reported:[]});
      await expect.poll(() => page.evaluate(() => globalThis.__postbackHydrationEffects))
        .toEqual(process.env.ACTIONS_MODE === 'development' ? ['setup','cleanup','setup'] : ['setup']);
      expect(await childNode.evaluate(node => node === document.querySelector('[data-testid="nested-server-child"]'))).toBe(true);
      expect(await buttonNode.evaluate(node => node === document.querySelector('[data-testid="nested-server-child"] button'))).toBe(true);
      expect(await inputNode.evaluate(node => node === document.querySelector('input[name="title"]'))).toBe(true);
      expect((await admin(context, 'status')).writes[info.project.name]).toBe(0);
      await child.getByRole('button').click();
      await expect(child.getByRole('button')).toHaveText('nested: 6');
      await page.getByLabel('Title', {exact:true}).fill(' native slots ');
      await page.getByRole('button', {name:'Preview on server', exact:true}).click();
      await expect(page.getByTestId('preview')).toHaveText('NATIVE SLOTS');
      await page.getByRole('button', {name:'Save note', exact:true}).click();
      await expect(page.getByTestId('saved')).toHaveText('native slots:1:SAVED');
      expect((await admin(context, 'status')).writes[info.project.name]).toBe(1);
      await expect(child.getByRole('button')).toHaveText('nested: 6');
      expect(await buttonNode.evaluate(node => node === document.querySelector('[data-testid="nested-server-child"] button'))).toBe(true);
      expect(await page.evaluate(() => globalThis.__postbackErrors)).toEqual([]);
      expect(errors).toEqual([]);
    } finally { release(); }
  });
}
test('native shared props never borrow another authenticated request context', async ({browser}, info) => {
  const a = await browser.newContext({baseURL:origin}), b = await browser.newContext({baseURL:origin});
  try {
    await admin(a, 'session', {subject:'alice'}); await admin(b, 'session', {subject:'bob'});
    const alice = await a.newPage(), bob = await b.newPage();
    await Promise.all([alice.goto('/native-props?side=' + info.project.name), bob.goto('/native-props?side=' + info.project.name)]);
    await expect(alice.locator('html')).toHaveAttribute('data-hydrated','true');
    await expect(bob.locator('html')).toHaveAttribute('data-hydrated','true');
    await expect(alice.getByTestId('native-owner')).toHaveText('alice-note');
    await expect(bob.getByTestId('native-owner')).toHaveText('bob-note');
    await alice.getByLabel('Title', {exact:true}).fill('Alice native');
    await bob.getByLabel('Title', {exact:true}).fill('Bob native');
    await Promise.all([alice.getByRole('button',{name:'Save note',exact:true}).click(), bob.getByRole('button',{name:'Save note',exact:true}).click()]);
    await expect(alice.getByTestId('saved')).toHaveText('Alice native:1:SAVED');
    await expect(bob.getByTestId('saved')).toHaveText('Bob native:1:SAVED');
    expect((await admin(a,'status')).writes[info.project.name]).toBe(2);
  } finally { await a.close(); await b.close(); }
});
