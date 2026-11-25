import {test, expect} from '@playwright/test';
const origin = 'http://127.0.0.1:' + (process.env.ACTIONS_PORT || '59185');
const key = 'jx-server-functions-local-proof-key-2026';
async function admin(context, path, value = {}) {
  const response = await context.request.post(origin + '/__test/' + path, {headers: {'X-Fixture-Key': key}, data: value});
  expect(response.status()).toBe(200); return response.json();
}
async function login(context, subject = 'alice') { return admin(context, 'session', {subject}); }
async function untouched(page) {
  for (const name of ['different-permalink', 'different-action', 'different-signature'])
    await expect(page.getByTestId(name + '-saved')).toHaveText('First note:0:READY');
}
async function holdScripts(page) {
  let release; const gate = new Promise(resolve => { release = resolve; });
  await page.route('**/assets/application.js', async route => {
    await gate;
    // The first page's held script is cancelled by the native POST navigation.
    // A live postback page must still hydrate, so an actual load failure fails the test.
    await route.continue().catch(() => {});
  });
  return release;
}
test.beforeEach(async ({context}) => { await login(context); await admin(context, 'reset'); });
for (const mode of ['pipe', 'web']) {
  test('native no-JavaScript POST adopts only its matching form through ' + mode, async ({browser}, info) => {
    const context = await browser.newContext({baseURL: origin, javaScriptEnabled: false});
    try {
      await login(context); const page = await context.newPage();
      await page.goto('/start?side=' + info.project.name + '&renderer=' + mode);
      const primary = page.getByTestId('primary');
      await expect(primary.locator('form')).toHaveAttribute('action', '/notes?side=' + info.project.name + '&renderer=' + mode);
      await primary.getByLabel('Title', {exact: true}).fill('Native ' + mode);
      await Promise.all([page.waitForURL('**/notes?**'), primary.getByRole('button', {name: 'Save note'}).click()]);
      await expect(page.getByTestId('primary-saved')).toHaveText('Native ' + mode + ':1:SAVED');
      await untouched(page);
      expect((await admin(context, 'status')).writes[info.project.name]).toBe(1);
      await primary.getByLabel('Title', {exact: true}).fill('Second native');
      await Promise.all([page.waitForNavigation(), primary.getByRole('button', {name: 'Save note'}).click()]);
      await expect(page.getByTestId('primary-saved')).toHaveText('Second native:2:SAVED');
      await untouched(page);
      expect((await admin(context, 'status')).writes[info.project.name]).toBe(2);
    } finally { await context.close(); }
  });

  test('delayed hydration retains real DOM and submitted state without replay through ' + mode, async ({page, context}, info) => {
    const errors = []; page.on('pageerror', error => errors.push(error.message));
    const release = await holdScripts(page);
    try {
      await page.goto('/start?side=' + info.project.name + '&renderer=' + mode, {waitUntil: 'commit'});
      const primary = page.getByTestId('primary');
      await primary.getByLabel('Title', {exact: true}).fill('Before JavaScript');
      await Promise.all([page.waitForURL('**/notes?**', {waitUntil: 'commit'}), primary.getByRole('button', {name: 'Save note'}).click({noWaitAfter: true})]);
      await expect(page.getByTestId('primary-saved')).toHaveText('Before JavaScript:1:SAVED');
      await untouched(page);
      const input = await primary.getByLabel('Title', {exact: true}).elementHandle();
      const result = await page.getByTestId('primary-saved').elementHandle();
      const main = await page.locator('main').elementHandle();
      expect((await admin(context, 'status')).writes[info.project.name]).toBe(1);
      release();
      await expect(page.locator('html')).toHaveAttribute('data-hydrated', 'true');
      expect(await input.evaluate(node => node === document.querySelector('[data-testid="primary"] input[name="title"]'))).toBe(true);
      expect(await result.evaluate(node => node === document.querySelector('[data-testid="primary-saved"]'))).toBe(true);
      expect(await main.evaluate(node => node === document.querySelector('main'))).toBe(true);
      await expect(page.getByTestId('primary-saved')).toHaveText('Before JavaScript:1:SAVED');
      await untouched(page);
      expect((await admin(context, 'status')).writes[info.project.name]).toBe(1);
      const location = page.url(); let navigations = 0;
      page.on('framenavigated', frame => { if (frame === page.mainFrame()) navigations++; });
      await primary.getByLabel('Title', {exact: true}).fill('After hydration');
      await primary.getByRole('button', {name: 'Save note'}).click();
      await expect(page.getByTestId('primary-saved')).toHaveText('After hydration:2:SAVED');
      expect(page.url()).toBe(location); expect(navigations).toBe(0);
      expect((await admin(context, 'status')).writes[info.project.name]).toBe(2);
      const secondary = page.getByTestId('different-permalink');
      await secondary.getByLabel('Title', {exact: true}).fill('Stale secondary');
      await secondary.getByRole('button', {name: 'Save note'}).click();
      await expect(page.getByTestId('different-permalink-saved')).toHaveText('After hydration:2:CONFLICT');
      await expect(page.getByTestId('primary-saved')).toHaveText('After hydration:2:SAVED');
      expect((await admin(context, 'status')).writes[info.project.name]).toBe(2);
      expect(await page.evaluate(() => globalThis.__postbackErrors)).toEqual([]);
      expect(errors).toEqual([]);
    } finally { release(); }
  });
}

test('native postback rejects forged authority, incompatible metadata and export fallback without writes', async ({page, context, playwright}, info) => {
  const release = await holdScripts(page);
  try {
    await page.goto('/start?side=' + info.project.name, {waitUntil: 'commit'});
    const entries = await page.getByTestId('primary').locator('form').evaluate(form => [...new FormData(form)]);
    const send = async (change, extra = {}, client = context.request) => {
      const data = new FormData(); for (const [name, value] of entries) data.append(name, value);
      change(data);
      const request = new Request(origin, {method: 'POST', body: data});
      return client.post(origin + '/notes?side=' + info.project.name, {headers: {Origin: origin, 'Content-Type': request.headers.get('content-type'), ...extra}, data: Buffer.from(await request.arrayBuffer())});
    };
    for (const [field, value, status] of [['_csrf', 'wrong', 403], ['_build', 'stale', 400], ['_schema', 'wrong', 400], ['note', 'bob-note', 400]]) {
      const response = await send(data => data.set(field, value));
      expect(response.status()).toBe(status);
      expect(await response.json()).toEqual({error: 'REQUEST_REJECTED'});
    }
    expect((await send(() => {}, {Origin: 'https://attacker.invalid'})).status()).toBe(403);
    const anonymous = await playwright.request.newContext();
    try { expect((await send(() => {}, {}, anonymous)).status()).toBe(401); }
    finally { await anonymous.dispose(); }
    expect((await send(data => data.append('_operation', 'duplicate'))).status()).toBe(400);
    expect((await send(data => data.set('title', 'x'.repeat(65537)))).status()).toBe(400);
    expect((await send(data => data.set('title', 'x'.repeat(512 * 1024)))).status()).toBe(413);
    const previous = await send(data => {
      const encoded = [...data].filter(([name, value]) => name.startsWith('$ACTION_') && value.includes('READY'));
      expect(encoded).toHaveLength(1);
      data.set(encoded[0][0], encoded[0][1].replace('READY', 'ADMIN'));
    });
    expect(previous.status()).toBe(400);
    expect(await previous.json()).toEqual({error: 'REQUEST_REJECTED'});
    const fallback = await send(data => {
      const encoded = [...data].filter(([name, value]) => name.startsWith('$ACTION_') && value.includes('notes.save.v1'));
      expect(encoded).toHaveLength(1);
      data.set(encoded[0][0], encoded[0][1].replace('notes.save.v1', 'notes.save.v1#save'));
    });
    expect(fallback.status()).toBe(400);
    expect((await admin(context, 'status')).writes[info.project.name]).toBe(0);
  } finally { release(); }
});

test('concurrent native posts render only their authenticated request result', async ({browser}, info) => {
  const alice = await browser.newContext({baseURL: origin, javaScriptEnabled: false});
  const bob = await browser.newContext({baseURL: origin, javaScriptEnabled: false});
  try {
    await login(alice); await login(bob, 'bob');
    const a = await alice.newPage(), b = await bob.newPage();
    await Promise.all([a.goto('/start?side=' + info.project.name), b.goto('/start?side=' + info.project.name)]);
    await a.getByTestId('primary').getByLabel('Title', {exact: true}).fill('Alice result');
    await b.getByTestId('primary').getByLabel('Title', {exact: true}).fill('Bob result');
    await Promise.all([a.waitForURL('**/notes?**'), b.waitForURL('**/notes?**'),
      a.getByTestId('primary').getByRole('button', {name: 'Save note'}).click(), b.getByTestId('primary').getByRole('button', {name: 'Save note'}).click()]);
    await expect(a.getByTestId('primary-saved')).toHaveText('Alice result:1:SAVED');
    await expect(b.getByTestId('primary-saved')).toHaveText('Bob result:1:SAVED');
    await untouched(a); await untouched(b);
    expect((await admin(alice, 'status')).writes[info.project.name]).toBe(2);
  } finally { await alice.close(); await bob.close(); }
});
