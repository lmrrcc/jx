import {test, expect} from '@playwright/test';

const component = (snapshot, name) => snapshot.components.find(frame => frame.path.endsWith('/component:' + name));
const countPayload = frame => frame?.hooks.find(slot => slot.kind === 'state')?.payload;
const capture = page => page.evaluate(() => JSON.parse(JSON.stringify(globalThis.__JX_HOT__.capture())));

async function open(page) {
  await page.goto('/hot?fixture=activity-checkpoint');
  await expect(page.locator('#activity-counter')).toHaveText('Counter 0');
  await page.evaluate(() => globalThis.__JX_HOT__.ready());
}

async function replace(page) {
  return page.evaluate(async () => {
    const next = await import('/application.js?activity-generation=' + crypto.randomUUID());
    const independent = next.main !== globalThis.hotFixtureModule.main;
    const snapshot = JSON.parse(JSON.stringify(globalThis.__JX_HOT__.capture()));
    globalThis.__JX_HOT__.dispose();
    globalThis.__JX_HOT__.restore(snapshot);
    next.main([]);
    globalThis.hotFixtureModule = next;
    await globalThis.__JX_HOT__.ready();
    return {independent, snapshot};
  });
}

test('visible Activity retains its committed counter across independent Java generations', async ({page}) => {
  const errors = []; page.on('pageerror', error => errors.push(error.message));
  await open(page);
  await page.locator('#activity-counter').click();
  await page.locator('#activity-counter').click();
  await expect(page.locator('#activity-counter')).toHaveText('Counter 2');
  const result = await replace(page);
  expect(result.independent).toBe(true);
  expect(countPayload(component(result.snapshot, 'hot.ActivityCounter'))).toBe('12');
  await expect(page.locator('#activity-counter')).toHaveText('Counter 2');
  expect(errors).toEqual([]);
});

test('hidden Activity keeps its committed checkpoint and restores it when shown in the new generation', async ({page}) => {
  const errors = []; page.on('pageerror', error => errors.push(error.message));
  await open(page);
  await page.locator('#activity-counter').click();
  await page.locator('#activity-counter').click();
  const before = component(await capture(page), 'hot.ActivityCounter');
  expect(countPayload(before)).toBe('12');
  const original = await page.locator('#activity-counter').elementHandle();
  try {
    await page.locator('#activity-hide').click();
    await expect(page.locator('#activity-counter')).toBeHidden();
    await page.locator('#activity-show').click();
    await expect(page.locator('#activity-counter')).toHaveText('Counter 2');
    expect(await page.locator('#activity-counter').evaluate((node, old) => node === old, original)).toBe(true);
    await page.locator('#activity-hide').click();
    await expect(page.locator('#activity-mode')).toHaveText('hidden');
    await expect(page.locator('#activity-counter')).toBeHidden();
    const hidden = await capture(page);
    await test.info().attach('hidden-checkpoint.json', {body: JSON.stringify(hidden, null, 2), contentType: 'application/json'});
    expect.soft(component(hidden, 'hot.ActivityCounter')).toEqual(before);
    const result = await replace(page);
    expect(result.independent).toBe(true);
    await expect(page.locator('#activity-mode')).toHaveText('hidden');
    await page.locator('#activity-show').click();
    await expect(page.locator('#activity-counter')).toHaveText('Counter 2');
    expect(errors).toEqual([]);
  } finally { await original.dispose(); }
});

test('a truly deleted counter leaves no checkpoint and remounts from its initial value', async ({page}) => {
  const errors = []; page.on('pageerror', error => errors.push(error.message));
  await open(page);
  await page.locator('#activity-counter').click();
  await expect(page.locator('#activity-counter')).toHaveText('Counter 1');
  await page.locator('#activity-remove').click();
  await expect(page.locator('#activity-counter')).toHaveCount(0);
  expect(component(await capture(page), 'hot.ActivityCounter')).toBeUndefined();
  const result = await replace(page);
  expect(result.independent).toBe(true);
  await expect(page.locator('#activity-counter')).toHaveCount(0);
  await page.locator('#activity-remount').click();
  await expect(page.locator('#activity-counter')).toHaveText('Counter 0');
  expect(errors).toEqual([]);
});

test('suspended render and an urgent sibling commit cannot replace the last committed checkpoint', async ({page}) => {
  const errors = []; page.on('pageerror', error => errors.push(error.message));
  await open(page);
  await page.locator('#pending-counter').click();
  await expect(page.locator('#pending-counter')).toHaveText('Pending counter 1');
  await page.locator('#start-pending').click();
  await expect.poll(() => page.evaluate(() => globalThis.hotActivityEvents.some(event => event.kind === 'pending-render' && event.value === 99))).toBe(true);
  await expect(page.locator('#pending-status')).toHaveText('pending');
  await expect(page.locator('#pending-counter')).toHaveText('Pending counter 1');
  await page.locator('#activity-pulse').click();
  await expect(page.locator('#activity-pulse-value')).toHaveText('1');
  expect(await page.evaluate(() => globalThis.hotActivityEvents.some(event => event.kind === 'pending-commit' && event.value === 99))).toBe(false);
  const snapshot = await capture(page);
  expect(countPayload(component(snapshot, 'hot.PendingCounter'))).toBe('11');
  const result = await replace(page);
  expect(result.independent).toBe(true);
  expect(countPayload(component(result.snapshot, 'hot.PendingCounter'))).toBe('11');
  await expect(page.locator('#pending-counter')).toHaveText('Pending counter 1');
  await expect(page.locator('#pending-status')).toHaveText('idle');
  expect(errors).toEqual([]);
});
