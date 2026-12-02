import {expect, test} from '@playwright/test';
const origin = 'http://127.0.0.1:' + (process.env.ACTIONS_PORT || '59185');
const key = 'jx-server-functions-local-proof-key-2026';
async function admin(context, path) {
  const response = await context.request.post(origin + '/__test/' + path,
    {headers: {'X-Fixture-Key': key}, data: path === 'session' ? {subject: 'alice'} : {}});
  expect(response.status()).toBe(200);
  return response.json();
}
test.beforeEach(async ({context}) => { await admin(context, 'session'); await admin(context, 'reset'); });

for (const renderer of ['pipe', 'web']) {
  test('StrictMode suspended hydration replays captured form submissions once in order through ' + renderer,
    async ({page, context}, info) => {
      const errors = [], actions = [];
      page.on('pageerror', error => errors.push(error.message));
      page.on('console', message => { if (['error', 'warning'].includes(message.type())) errors.push(message.text()); });
      page.on('request', request => { if (new URL(request.url()).pathname === '/action') actions.push(request); });
      await page.goto('/start?side=' + info.project.name + '&renderer=' + renderer + '&strict=1&replay=1');
      await expect(page.locator('html')).toHaveAttribute('data-hydrated', 'true');
      await expect.poll(() => page.evaluate(() => globalThis.__postbackReplay?.attempts ?? 0)).toBeGreaterThan(0);
      const primary = page.getByTestId('primary');
      const input = await primary.getByLabel('Title', {exact: true}).elementHandle();
      const result = await page.getByTestId('primary-saved').elementHandle();
      const main = await page.locator('main').elementHandle();
      let navigations = 0;
      page.on('framenavigated', frame => { if (frame === page.mainFrame()) navigations++; });
      await primary.getByLabel('Title', {exact: true}).fill('Queued first');
      await primary.getByRole('button', {name: 'Save note'}).click();
      await primary.getByLabel('Title', {exact: true}).fill('Queued second');
      await primary.getByRole('button', {name: 'Save note'}).click();
      await primary.getByLabel('Title', {exact: true}).fill('Not submitted');
      expect((await admin(context, 'status')).writes[info.project.name]).toBe(0);
      expect(actions).toHaveLength(0);
      expect(navigations).toBe(0);
      await expect(page.getByTestId('primary-saved')).toHaveText('First note:0:READY');
      await page.evaluate(() => globalThis.__postbackReplay.release());
      await expect(page.getByTestId('primary-saved')).toHaveText('Queued second:2:SAVED');
      expect((await admin(context, 'status')).writes[info.project.name]).toBe(2);
      expect(actions).toHaveLength(2);
      expect(navigations).toBe(0);
      expect(await input.evaluate(node => node === document.querySelector('[data-testid="primary"] input[name="title"]'))).toBe(true);
      expect(await result.evaluate(node => node === document.querySelector('[data-testid="primary-saved"]'))).toBe(true);
      expect(await main.evaluate(node => node === document.querySelector('main'))).toBe(true);
      for (const name of ['different-permalink', 'different-action', 'different-signature'])
        await expect(page.getByTestId(name + '-saved')).toHaveText('First note:0:READY');
      await primary.getByLabel('Title', {exact: true}).fill('After replay');
      await primary.getByRole('button', {name: 'Save note'}).click();
      await expect(page.getByTestId('primary-saved')).toHaveText('After replay:3:SAVED');
      expect((await admin(context, 'status')).writes[info.project.name]).toBe(3);
      expect(actions).toHaveLength(3);
      expect(navigations).toBe(0);
      expect(await page.evaluate(() => globalThis.__postbackErrors)).toEqual([]);
      expect(errors).toEqual([]);
    });
}
