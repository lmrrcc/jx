import {test, expect} from '@playwright/test';

const events = page => page.evaluate(() => globalThis.pureEvents || []);
const capture = page => page.evaluate(() => {
  try { return {snapshot: JSON.parse(JSON.stringify(globalThis.__JX_HOT__.capture()))}; }
  catch (error) { return {error: String(error)}; }
});

async function open(page, custom = false) {
  await page.goto('/hot?fixture=pure-class&custom=' + custom);
  await expect(page.locator('#pure-status')).toHaveText('ready');
  await expect(page.locator('#pure-value')).toHaveText('0:light');
  await page.evaluate(() => globalThis.__JX_HOT__.ready());
  expect(await page.evaluate(() => globalThis.hotPurePeerIdentity())).toBe(true);
}

async function replace(page) {
  return page.evaluate(async () => {
    globalThis.pureDifferentInitial = true;
    const previousRef = globalThis.hotPurePeerIdentity;
    const next = await import('/application.js?pure-generation=' + crypto.randomUUID());
    const independent = next.main !== globalThis.hotFixtureModule.main;
    const snapshot = JSON.parse(JSON.stringify(globalThis.__JX_HOT__.capture()));
    globalThis.__JX_HOT__.dispose();
    const previousDetached = !previousRef();
    globalThis.__JX_HOT__.restore(snapshot);
    next.main([]);
    globalThis.hotFixtureModule = next;
    await globalThis.__JX_HOT__.ready();
    return {independent, previousDetached, snapshot};
  });
}

for (const custom of [false, true]) {
  test((custom ? 'explicit-policy' : 'default') + ' Pure checkpoints preserve native comparison queues context and independent restoration', async ({page}) => {
    const errors = [], warnings = [];
    page.on('pageerror', error => errors.push(error.message));
    page.on('console', message => { if (message.type() === 'error') warnings.push(message.text()); });
    await open(page, custom);
    const ownWarnings = [...warnings];
    const native = await page.evaluate(custom => globalThis.hotPureNativeControl(custom), custom);
    expect(ownWarnings).toEqual(native.warnings);
    if (!custom) expect(native.warnings).toEqual([]);
    else expect(native.warnings).toEqual([expect.stringContaining('has a method called shouldComponentUpdate()')]);
    const oldDom = await page.locator('#pure-value').elementHandle();
    for (const step of native.steps) {
      const offset = (await events(page)).length;
      await page.locator('#pure-' + (step.name === 'equal-props' ? 'equal' : step.name)).click();
      if (step.name === 'equal-props') await expect(page.locator('#pure-pulse')).toHaveText('1');
      await expect.poll(() => page.evaluate(() => globalThis.hotPureState())).toBe(step.state);
      await expect(page.locator('#pure-value')).toHaveText(step.dom);
      await expect.poll(async () => (await events(page)).slice(offset)).toEqual(step.events);
      expect(await page.evaluate(() => globalThis.hotPurePeerIdentity())).toBe(step.sameInstance);
      expect(await page.locator('#pure-value').evaluate((node, old) => node === old, oldDom)).toBe(step.sameDom);
      const result = await capture(page);
      expect(result).toMatchObject({snapshot: {classes: [{payload: String(step.state)}]}});
    }
    const result = await replace(page);
    expect(result).toMatchObject({independent: true, previousDetached: true, snapshot: {classes: [{payload: '5'}]}});
    await expect(page.locator('#pure-value')).toHaveText('5:dark');
    expect(await page.locator('#pure-value').evaluate((node, old) => node === old, oldDom)).toBe(false);
    await oldDom.dispose();
    expect(await page.evaluate(() => globalThis.hotPurePeerIdentity())).toBe(true);
    await page.locator('#pure-triple').click();
    await expect.poll(() => page.evaluate(() => globalThis.hotPureState())).toBe(8);
    expect((await capture(page)).snapshot.classes[0].payload).toBe('8');
    expect(errors).toEqual([]);
    // Native control and each independent JX constructor type have the same warning.
    expect(warnings).toEqual(custom ? [...native.warnings, ...native.warnings, ...native.warnings] : []);
  });
}

test('an abandoned Pure derived render is not promoted by equal props or a retained descendant commit', async ({page}) => {
  const errors = []; page.on('pageerror', error => errors.push(error.message));
  await open(page);
  const old = await page.locator('#pure-value').elementHandle();
  await page.locator('#pure-abandon').click();
  await expect.poll(() => events(page)).toContainEqual({kind: 'render', value: '99:light'});
  await page.locator('#pure-descendant').click();
  await expect(page.locator('#pure-descendant')).toHaveText('Descendant 1');
  await page.locator('#pure-equal').click();
  await expect(page.locator('#pure-pulse')).toHaveText('1');
  expect((await capture(page)).error).toContain('unmatched render candidates');
  await expect(replace(page)).rejects.toThrow('Class checkpoint capture unqualified');
  expect(await page.locator('#pure-value').evaluate((node, previous) => node === previous, old)).toBe(true);
  await old.dispose();
  await expect(page.locator('#pure-value')).toHaveText('0:light');
  expect(await page.evaluate(() => globalThis.hotPurePeerIdentity())).toBe(true);
  expect(errors).toEqual([]);
});

test('a hidden Pure own update remains unqualified and deleting its owner cannot resurrect state', async ({page}) => {
  await open(page);
  await page.locator('#pure-hide').click();
  await expect(page.locator('#pure-value')).toBeHidden();
  await page.evaluate(() => globalThis.hotPureHiddenIncrement());
  expect((await capture(page)).error).toContain('pending native updates');
  await expect(replace(page)).rejects.toThrow('Class checkpoint capture unqualified');
  await page.locator('#pure-remove').click();
  await expect(page.locator('#pure-value')).toHaveCount(0);
  await expect.poll(async () => (await capture(page)).snapshot?.classes).toEqual([]);
  await page.locator('#pure-show').click();
  await page.locator('#pure-remount').click();
  await expect(page.locator('#pure-value')).toHaveText('0:light');
  expect((await capture(page)).snapshot.classes[0].payload).toBe('0');
});

test('default Pure without attempt metadata still rejects an external React root before disposal', async ({page}) => {
  const errors = []; page.on('pageerror', error => errors.push(error.message));
  page.on('console', message => { if (message.type() === 'error') errors.push(message.text()); });
  await open(page);
  await page.evaluate(() => globalThis.hotPureExternalMount());
  await expect(page.locator('#external-pure-root #pure-value')).toHaveText('0:light');
  const owned = await page.locator('#root #pure-value').elementHandle();
  const external = await page.locator('#external-pure-root #pure-value').elementHandle();
  expect((await capture(page)).error).toContain('outside a JX-owned root');
  await expect(replace(page)).rejects.toThrow('Class checkpoint capture unqualified');
  expect(await page.locator('#root #pure-value').evaluate((node, old) => node === old, owned)).toBe(true);
  expect(await page.locator('#external-pure-root #pure-value').evaluate((node, old) => node === old, external)).toBe(true);
  await page.locator('#pure-triple').click();
  await expect(page.locator('#root #pure-value')).toHaveText('3:light');
  await page.evaluate(() => globalThis.hotPureExternalUnmount());
  await expect(page.locator('#external-pure-root')).toHaveCount(0);
  expect(await capture(page)).toMatchObject({snapshot: {classes: [{payload: '3'}]}});
  await owned.dispose(); await external.dispose();
  expect(errors).toEqual([]);
});
