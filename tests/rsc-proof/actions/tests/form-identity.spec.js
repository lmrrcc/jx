import {test, expect} from '@playwright/test';
const origin = 'http://127.0.0.1:' + (process.env.ACTIONS_PORT || '59185');
const key = 'jx-server-functions-local-proof-key-2026';
async function admin(context, path) {
  const response = await context.request.post(origin + '/__test/' + path,
    {headers: {'X-Fixture-Key': key}, data: path === 'session' ? {subject: 'alice'} : {}});
  expect(response.status()).toBe(200); return response.json();
}
async function holdScripts(page) {
  let release; const held = new Promise(resolve => { release = resolve; });
  await page.route('**/assets/application.js', async route => {
    await held; await route.continue().catch(() => {}); // First navigation cancels its held script.
  });
  return release;
}
async function untouched(page) {
  for (const name of ['different-permalink', 'different-action', 'different-signature'])
    await expect(page.getByTestId(name + '-saved')).toHaveText('First note:0:READY');
}
test.beforeEach(async ({context}) => { await admin(context, 'session'); await admin(context, 'reset'); });

for (const renderer of ['pipe', 'web']) {
  test('automatic path supports a real no-JavaScript POST through ' + renderer, async ({browser}, info) => {
    const context = await browser.newContext({javaScriptEnabled: false, baseURL: origin});
    try {
      await admin(context, 'session'); const page = await context.newPage();
      await page.goto('/start?side=' + info.project.name + '&renderer=' + renderer + '&identity=path');
      const url = page.url(), form = page.getByTestId('primary');
      expect(await form.locator('form').evaluate(element => element.action)).toBe(url);
      await form.getByLabel('Title', {exact: true}).fill('Automatic native');
      await Promise.all([page.waitForNavigation(), form.getByRole('button', {name: 'Save note'}).click()]);
      expect(page.url()).toBe(url);
      await expect(page.getByTestId('primary-saved')).toHaveText('Automatic native:1:SAVED');
      await untouched(page);
      expect((await admin(context, 'status')).writes[info.project.name]).toBe(1);
    } finally { await context.close(); }
  });

  for (const profile of [
    {name: 'automatic path', automatic: true, strict: false},
    {name: 'StrictMode automatic path', automatic: true, strict: true},
    {name: 'StrictMode explicit permalink', automatic: false, strict: true}
  ]) {
    test(profile.name + ' hydrates the native result exactly once through ' + renderer, async ({page, context}, info) => {
      const release = await holdScripts(page), errors = [];
      page.on('pageerror', error => errors.push(error.message));
      try {
        await page.goto('/start?side=' + info.project.name + '&renderer=' + renderer +
          (profile.automatic ? '&identity=path' : '') + (profile.strict ? '&strict=1' : ''), {waitUntil: 'commit'});
        const primary = page.getByTestId('primary');
        await primary.getByLabel('Title', {exact: true}).fill('Before hydration');
        await Promise.all([page.waitForNavigation({waitUntil: 'commit'}), primary.getByRole('button', {name: 'Save note'}).click({noWaitAfter: true})]);
        expect(new URL(page.url()).pathname).toBe(profile.automatic ? '/start' : '/notes');
        await expect(page.getByTestId('primary-saved')).toHaveText('Before hydration:1:SAVED');
        await untouched(page);
        const nodes = await page.evaluateHandle(() => [document.querySelector('main'),
          document.querySelector('[data-testid="primary"] input[name="title"]'), document.querySelector('[data-testid="primary-saved"]')]);
        expect((await admin(context, 'status')).writes[info.project.name]).toBe(1);
        release(); await expect(page.locator('html')).toHaveAttribute('data-hydrated', 'true');
        expect(await nodes.evaluate(saved => saved[0] === document.querySelector('main') &&
          saved[1] === document.querySelector('[data-testid="primary"] input[name="title"]') &&
          saved[2] === document.querySelector('[data-testid="primary-saved"]'))).toBe(true);
        const effects = profile.strict && process.env.ACTIONS_MODE === 'development' ? ['setup', 'cleanup', 'setup'] : ['setup'];
        await expect.poll(() => page.evaluate(() => globalThis.__postbackHydrationEffects)).toEqual(effects);
        await expect(page.getByTestId('primary-saved')).toHaveText('Before hydration:1:SAVED');
        await untouched(page);
        expect((await admin(context, 'status')).writes[info.project.name]).toBe(1);
        let navigations = 0; page.on('framenavigated', frame => { if (frame === page.mainFrame()) navigations++; });
        await primary.getByLabel('Title', {exact: true}).fill('After hydration');
        await primary.getByRole('button', {name: 'Save note'}).click();
        await expect(page.getByTestId('primary-saved')).toHaveText('After hydration:2:SAVED');
        expect(navigations).toBe(0);
        expect((await admin(context, 'status')).writes[info.project.name]).toBe(2);
        expect(await page.evaluate(() => globalThis.__postbackErrors)).toEqual([]);
        expect(errors).toEqual([]);
      } finally { release(); }
    });
  }
}

test('changing the automatic component key does not adopt another form instance state', async ({page, context}, info) => {
  const release = await holdScripts(page);
  try {
    await page.goto('/start?side=' + info.project.name + '&identity=path&shift=1', {waitUntil: 'commit'});
    const primary = page.getByTestId('primary');
    await primary.getByLabel('Title', {exact: true}).fill('Committed before key change');
    await Promise.all([page.waitForNavigation({waitUntil: 'commit'}), primary.getByRole('button', {name: 'Save note'}).click({noWaitAfter: true})]);
    await expect(page.getByTestId('primary-saved')).toHaveText('First note:0:READY');
    await untouched(page);
    expect((await admin(context, 'status')).writes[info.project.name]).toBe(1);
    release(); await expect(page.locator('html')).toHaveAttribute('data-hydrated', 'true');
    await expect(page.getByTestId('primary-saved')).toHaveText('First note:0:READY');
    expect((await admin(context, 'status')).writes[info.project.name]).toBe(1);
    await primary.getByLabel('Title', {exact: true}).fill('Stale new instance');
    await primary.getByRole('button', {name: 'Save note'}).click();
    await expect(page.getByTestId('primary-saved')).toHaveText('Committed before key change:1:CONFLICT');
    expect((await admin(context, 'status')).writes[info.project.name]).toBe(1);
    expect(await page.evaluate(() => globalThis.__postbackErrors)).toEqual([]);
  } finally { release(); }
});
