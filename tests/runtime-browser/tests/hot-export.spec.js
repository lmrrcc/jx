import {test, expect} from '@playwright/test';

const counter = (page, id) => page.locator(`[data-counter="${id}"]`);
const operation = (page, action, id) => page.evaluate(({action, id}) => globalThis.hotBoundaryExternal(action, id), {action, id});
const capture = page => page.evaluate(() => {
  try { return {snapshot: JSON.parse(JSON.stringify(globalThis.__JX_HOT__.capture()))}; }
  catch (error) { return {error: error.message}; }
});
async function open(page) {
  const errors = [];
  page.on('pageerror', error => errors.push(error.message));
  page.on('console', message => { if (message.type() === 'error') errors.push(message.text()); });
  await page.goto('/hot?fixture=export-owner');
  await expect(counter(page, 'owned')).toHaveText('owned:0');
  await page.evaluate(() => globalThis.__JX_HOT__.ready());
  expect((await capture(page)).error).toBeUndefined();
  return errors;
}
const rejected = result => expect(result.error).toMatch(/exported.*(owner|checkpoint)|outside.*JX.*root/i);

test('the exported-owner limit rejects a new commit and all real owners can still unmount', async ({page}) => {
  const errors = await open(page);
  await operation(page, 'mount-limit', 'limit');
  rejected(await capture(page));
  await expect(operation(page, 'mount', 'overflow')).rejects.toThrow('JX exported component capacity exceeded');
  rejected(await capture(page));
  await operation(page, 'unmount', 'overflow');
  rejected(await capture(page));
  await counter(page, 'owned').click();
  await expect(counter(page, 'owned')).toHaveText('owned:1');
  await operation(page, 'unmount', 'limit');
  expect((await capture(page)).error).toBeUndefined();
  await operation(page, 'mount', 'recovered');
  await counter(page, 'recovered').click();
  await expect(counter(page, 'recovered')).toHaveText('recovered:1');
  await operation(page, 'unmount', 'recovered');
  expect((await capture(page)).error).toBeUndefined();
  expect(errors).toEqual([]);
});

test('direct exported hooks block incomplete capture until both real instances unmount', async ({page}) => {
  const errors = await open(page);
  await operation(page, 'mount', 'first');
  await operation(page, 'mount', 'second');
  await counter(page, 'first').click();
  await counter(page, 'second').click(); await counter(page, 'second').click();
  await expect(counter(page, 'first')).toHaveText('first:1');
  await expect(counter(page, 'second')).toHaveText('second:2');
  const first = await counter(page, 'first').elementHandle();
  const owned = await counter(page, 'owned').elementHandle();
  rejected(await capture(page));
  const refusedOperations = await page.evaluate(() => ['dispose', 'restore'].map(operation => {
    try { globalThis.__JX_HOT__[operation]({version: 1, components: [], stores: [], classes: []}); return 'accepted'; }
    catch (error) { return error.message; }
  }));
  expect(refusedOperations).toEqual([expect.stringMatching(/Exported React/), expect.stringMatching(/Exported React/)]);
  await operation(page, 'unmount', 'second');
  rejected(await capture(page));
  await operation(page, 'hide', 'first');
  await expect(counter(page, 'first')).toBeHidden();
  rejected(await capture(page));
  await operation(page, 'show', 'first');
  await expect(counter(page, 'first')).toHaveText('first:1');
  expect(await counter(page, 'first').evaluate((node, old) => node === old, first)).toBe(true);
  expect(await counter(page, 'owned').evaluate((node, old) => node === old, owned)).toBe(true);
  await counter(page, 'first').click(); await counter(page, 'owned').click();
  await expect(counter(page, 'first')).toHaveText('first:2');
  await expect(counter(page, 'owned')).toHaveText('owned:1');
  await operation(page, 'unmount', 'first');
  expect((await capture(page)).error).toBeUndefined();
  const effects = await page.evaluate(() => globalThis.hotExportEffects);
  for (const id of ['first', 'second']) {
    const events = effects.filter(event => event.id === id);
    expect(events.filter(event => event.connected).length).toBeGreaterThanOrEqual(2); // Strict Mode
    expect(events.filter(event => event.connected)).toHaveLength(events.filter(event => !event.connected).length);
  }
  await first.dispose(); await owned.dispose();
  expect(errors).toEqual([]);
});

test('an exported component returning null still owns hooks and survives closure of the JX root', async ({page}) => {
  const errors = await open(page);
  await operation(page, 'mount', 'empty');
  await expect.poll(() => page.evaluate(() => globalThis.hotExportEffects?.filter(event => event.id === 'empty').length ?? 0)).toBeGreaterThan(0);
  await expect(counter(page, 'empty')).toHaveCount(0);
  rejected(await capture(page));
  await operation(page, 'close-owned');
  rejected(await capture(page));
  await operation(page, 'unmount', 'empty');
  expect((await capture(page)).snapshot.components).toEqual([]);
  expect(errors).toEqual([]);
});

test('placing a native export inside a JX root does not invent a transferable ownership path', async ({page}) => {
  const errors = await open(page);
  await page.locator('#toggle-export').click();
  await expect(counter(page, 'embedded')).toHaveText('embedded:0');
  await counter(page, 'embedded').click();
  await expect(counter(page, 'embedded')).toHaveText('embedded:1');
  expect(await counter(page, 'embedded').evaluate(node => document.getElementById('root').contains(node))).toBe(true);
  rejected(await capture(page));
  await page.locator('#toggle-export').click();
  await expect(counter(page, 'embedded')).toHaveCount(0);
  expect((await capture(page)).error).toBeUndefined();
  await counter(page, 'owned').click();
  await expect(counter(page, 'owned')).toHaveText('owned:1');
  expect(errors).toEqual([]);
});

test('an exported render abandoned before commit leaves no checkpoint owner', async ({page}) => {
  const errors = await open(page);
  await operation(page, 'mount', 'suspended');
  await expect(page.locator('[data-pending="suspended"]')).toHaveText('Pending');
  expect((await capture(page)).error).toBeUndefined();
  expect(await page.evaluate(() => globalThis.hotExportEffects ?? [])).toEqual([]);
  await operation(page, 'unmount', 'suspended');
  expect((await capture(page)).error).toBeUndefined();
  await counter(page, 'owned').click();
  await expect(counter(page, 'owned')).toHaveText('owned:1');
  expect(errors).toEqual([]);
});

test('an exported render that throws before commit leaves no checkpoint owner', async ({page}) => {
  const errors = await open(page);
  // Public React.act propagates render failures to its caller before the normal
  // root onUncaughtError report. Observe the real rejection, not a fake fallback.
  await expect(operation(page, 'mount', 'throws')).rejects.toThrow('Expected exported render failure');
  expect(await page.evaluate(() => globalThis.hotExportEffects ?? [])).toEqual([]);
  expect((await capture(page)).error).toBeUndefined();
  await operation(page, 'unmount', 'throws');
  expect((await capture(page)).error).toBeUndefined();
  await counter(page, 'owned').click();
  await expect(counter(page, 'owned')).toHaveText('owned:1');
  expect(errors).toEqual([]);
});
