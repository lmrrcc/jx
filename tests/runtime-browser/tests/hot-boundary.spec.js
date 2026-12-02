import {test, expect} from '@playwright/test';

const counter = (page, id) => page.locator(`[data-counter="${id}"]`);
const capture = page => page.evaluate(() => {
  try { return {snapshot: JSON.parse(JSON.stringify(globalThis.__JX_HOT__.capture()))}; }
  catch (error) { return {error: error.message}; }
});
async function open(page, portal = false) {
  const errors = [];
  page.on('pageerror', error => errors.push(error.message));
  page.on('console', message => { if (message.type() === 'error') errors.push(message.text()); });
  await page.goto('/hot?fixture=boundary-owner&portal=' + portal);
  await expect(counter(page, 'left')).toHaveText('left:0');
  await expect(counter(page, 'right')).toHaveText('right:0');
  await page.evaluate(() => globalThis.__JX_HOT__.ready());
  return errors;
}
async function replace(page) {
  return page.evaluate(async () => {
    const next = await import('/application.js?boundary-generation=' + crypto.randomUUID());
    const previous = globalThis.hotFixtureModule;
    const snapshot = JSON.parse(JSON.stringify(globalThis.__JX_HOT__.capture()));
    globalThis.__JX_HOT__.dispose();
    globalThis.__JX_HOT__.restore(snapshot);
    next.main([]); globalThis.hotFixtureModule = next;
    await globalThis.__JX_HOT__.ready();
    return {snapshot, independent: previous.main !== next.main};
  });
}

for (const portal of [false, true]) test(`two ${portal ? 'portal' : 'local'} error fallbacks keep separate functional checkpoints`, async ({page}) => {
  const errors = await open(page, portal);
  await counter(page, 'left').click();
  await counter(page, 'right').click();
  await counter(page, 'right').click();
  const left = await counter(page, 'left').elementHandle(), right = await counter(page, 'right').elementHandle();
  await page.locator('#boundary-pulse-button').click();
  await expect(page.locator('#boundary-pulse')).toHaveText('1');
  await page.locator('#boundary-reverse').click();
  expect(await counter(page, 'left').evaluate((node, old) => node === old, left)).toBe(true);
  expect(await counter(page, 'right').evaluate((node, old) => node === old, right)).toBe(true);
  if (portal) expect(await counter(page, 'left').evaluate(node => document.getElementById('root').contains(node))).toBe(false);
  const result = await capture(page);
  expect(result.error).toBeUndefined();
  const frames = result.snapshot.components.filter(value => value.signature === 'state:1');
  expect(frames).toHaveLength(2);
  expect(new Set(frames.map(value => value.path)).size).toBe(2);
  expect(frames.every(value => value.hooks[0].schema === 'jx:int:1')).toBe(true);
  expect(frames.map(value => value.hooks[0].payload).sort()).toEqual(['11', '12']);
  const replacement = await replace(page);
  expect(replacement.independent).toBe(true);
  await expect(counter(page, 'left')).toHaveText('left:1');
  await expect(counter(page, 'right')).toHaveText('right:2');
  expect(await counter(page, 'left').evaluate((node, old) => node === old, left)).toBe(false);
  expect(await counter(page, 'right').evaluate((node, old) => node === old, right)).toBe(false);
  await left.dispose(); await right.dispose();
  await counter(page, 'left').click(); await counter(page, 'right').click();
  await expect(counter(page, 'left')).toHaveText('left:2');
  await expect(counter(page, 'right')).toHaveText('right:3');
  const caught = await page.evaluate(() => globalThis.hotBoundaryCaught);
  expect(caught.length).toBeGreaterThanOrEqual(4);
  expect(caught.every(value => value.includes('Expected boundary fixture failure'))).toBe(true);
  expect(errors).toEqual([]);
});

test('functional owners in external roots reject capture until every external owner unmounts', async ({page}) => {
  const errors = await open(page);
  await page.evaluate(() => globalThis.hotBoundaryExternal('mount', 'external-a'));
  await page.evaluate(() => globalThis.hotBoundaryExternal('mount', 'external-b'));
  await counter(page, 'external-a').click(); await counter(page, 'external-b').click();
  const oldA = await counter(page, 'external-a').elementHandle();
  const oldLeft = await counter(page, 'left').elementHandle();
  expect((await capture(page)).error).toMatch(/outside.*JX.*root|external.*root/i);
  // Removing the most recently committed duplicate path must not hide the first owner.
  await page.evaluate(() => globalThis.hotBoundaryExternal('unmount', 'external-b'));
  expect((await capture(page)).error).toMatch(/outside.*JX.*root|external.*root/i);
  expect(await counter(page, 'external-a').evaluate((node, old) => node === old, oldA)).toBe(true);
  expect(await counter(page, 'left').evaluate((node, old) => node === old, oldLeft)).toBe(true);
  await counter(page, 'external-a').click(); await counter(page, 'left').click();
  await expect(counter(page, 'external-a')).toHaveText('external-a:2');
  await expect(counter(page, 'left')).toHaveText('left:1');
  await page.evaluate(() => globalThis.hotBoundaryExternal('hide', 'external-a'));
  await expect(counter(page, 'external-a')).toBeHidden();
  expect((await capture(page)).error).toMatch(/outside.*JX.*root|external.*root/i);
  await page.evaluate(() => globalThis.hotBoundaryExternal('show', 'external-a'));
  await expect(counter(page, 'external-a')).toHaveText('external-a:2');
  expect(await counter(page, 'external-a').evaluate((node, old) => node === old, oldA)).toBe(true);
  await page.evaluate(() => globalThis.hotBoundaryExternal('close-owned'));
  expect((await capture(page)).error).toMatch(/outside.*JX.*root|external.*root/i);
  await page.evaluate(() => globalThis.hotBoundaryExternal('unmount', 'external-a'));
  expect((await capture(page)).snapshot.components).toEqual([]);
  await oldA.dispose(); await oldLeft.dispose();
  expect(errors).toEqual([]);
});
