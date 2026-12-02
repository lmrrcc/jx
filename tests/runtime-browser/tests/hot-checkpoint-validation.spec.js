import {test, expect} from '@playwright/test';

test('invalid functional and store checkpoints reject atomically before replacing valid pending state', async ({page}) => {
  const errors = [];
  page.on('pageerror', error => errors.push(error.message));
  await page.goto('/hot');
  await expect(page.locator('#hot-label')).toHaveText('Before edit');
  await page.locator('#hot-counter-A').click();
  await page.locator('#hot-model').click();
  await page.evaluate(() => globalThis.__JX_HOT__.ready());
  const original = await page.locator('#hot-counter-A').elementHandle();
  const result = await page.evaluate(() => {
    const hot = globalThis.__JX_HOT__;
    const valid = JSON.parse(JSON.stringify(hot.capture()));
    hot.restore(valid);
    const pending = () => JSON.stringify({components: [...hot.incomingComponents], stores: [...hot.incomingStores],
      classes: [...hot.incomingClasses], classesClosed: hot.classRestoreClosed});
    const cases = [
      ['component-path-type', value => { value.components[0].path = 42; }],
      ['component-path-empty', value => { value.components[0].path = ''; }],
      ['component-path-limit', value => { value.components[0].path = 'x'.repeat(32769); }],
      ['component-signature', value => { value.components[0].signature = null; }],
      ['component-hooks-missing', value => { delete value.components[0].hooks; }],
      ['component-hooks-count', value => { value.components[0].hooks = Array(257).fill({kind: 'ref', schema: '', payload: null}); }],
      ['component-hook-null', value => { value.components[0].hooks[0] = null; }],
      ['component-hook-kind', value => { value.components[0].hooks[0].kind = {}; }],
      ['component-hook-payload-type', value => { value.components[0].hooks[0].payload = {}; }],
      ['component-hook-payload-limit', value => { value.components[0].hooks[0].payload = 'x'.repeat(1048577); }],
      ['component-hook-schema-limit', value => { value.components[0].hooks[0].schema = 'x'.repeat(1025); }],
      ['component-hook-no-codec', value => { value.components[0].hooks[0] = {kind: 'state', schema: '', payload: '1'}; }],
      ['component-hook-no-payload', value => { value.components[0].hooks[0] = {kind: 'state', schema: 'jx:int:1', payload: null}; }],
      ['component-duplicate', value => { value.components.push(value.components[0]); }],
      ['component-class-duplicate', value => { value.classes = [{path: value.components[0].path, signature: 'class:1', schema: 'class:1', payload: '{}'}]; }],
      ['store-null', value => { value.stores[0] = null; }],
      ['store-id-type', value => { value.stores[0].id = false; }],
      ['store-id-empty', value => { value.stores[0].id = ''; }],
      ['store-id-limit', value => { value.stores[0].id = 'x'.repeat(1025); }],
      ['store-signature', value => { value.stores[0].signature = ''; }],
      ['store-schema', value => { value.stores[0].schema = null; }],
      ['store-payload', value => { value.stores[0].payload = 1; }],
      ['store-duplicate', value => { value.stores.push(value.stores[0]); }],
    ];
    return cases.map(([name, mutate]) => {
      const ready = hot.ready(), before = pending();
      const candidate = JSON.parse(JSON.stringify(valid)); mutate(candidate);
      let rejected = false;
      try { hot.restore(candidate); } catch { rejected = true; }
      const unchanged = before === pending() && ready === hot.ready();
      // Each negative probe starts from the same valid state, even on the old
      // implementation that accepts or partially applies the malformed input.
      if (!unchanged) hot.restore(valid);
      return {name, rejected, unchanged};
    });
  });
  expect(result.filter(value => !value.rejected || !value.unchanged)).toEqual([]);
  expect(await page.locator('#hot-counter-A').evaluate((node, old) => node === old, original)).toBe(true);
  await page.locator('#hot-counter-A').click();
  await expect(page.locator('#hot-counter-A')).toHaveText('A: 2');
  await expect(page.locator('#hot-model')).toHaveText('Model 1 elm');
  await page.evaluate(async () => {
    const next = await import('/application.js?validated=' + crypto.randomUUID());
    if (next.main === globalThis.hotFixtureModule.main) throw new Error('Expected an independent TeaVM generation');
    const hot = globalThis.__JX_HOT__, valid = hot.capture();
    hot.dispose(); hot.restore(valid); next.main([]);
    globalThis.hotFixtureModule = next;
    await hot.ready();
  });
  await expect(page.locator('#hot-counter-A')).toHaveText('A: 2');
  await expect(page.locator('#hot-model')).toHaveText('Model 1 elm');
  await original.dispose();
  expect(errors).toEqual([]);
});

for (const length of [32768, 32769]) test(`capture validates a real functional owner path of ${length} characters before teardown`, async ({page}) => {
  const errors = []; page.on('pageerror', error => errors.push(error.message));
  await page.goto('/hot');
  await expect(page.locator('#hot-counter-A')).toHaveText('A: 0');
  const overhead = await page.evaluate(() => {
    const frame = globalThis.__JX_HOT__.capture().components.find(frame => frame.path.endsWith('/component:hot.Counter'));
    if (!frame) throw new Error('Missing actual Java counter frame');
    return frame.path.length - 'hot.Counter'.length;
  });
  // This is an ordinary Java ComponentType name, not a rewritten registry entry.
  await page.addInitScript(name => { globalThis.hotFixtureCounterName = name; }, 'X'.repeat(length - overhead));
  await page.goto('/hot');
  await expect(page.locator('#hot-counter-A')).toHaveText('A: 0');
  await page.locator('#hot-counter-A').click();
  await page.locator('#hot-model').click();
  await page.evaluate(() => globalThis.__JX_HOT__.ready());
  const original = await page.locator('#hot-counter-A').elementHandle();
  const captured = await page.evaluate(() => {
    const hot = globalThis.__JX_HOT__, ready = hot.ready();
    const before = JSON.stringify({components: [...hot.incomingComponents], stores: [...hot.incomingStores],
      classes: [...hot.incomingClasses], closed: hot.classRestoreClosed});
    const owners = [...hot.components.values()], stores = [...hot.stores.values()];
    let error = null, checkpoint;
    try { checkpoint = hot.capture(); } catch (failure) { error = String(failure); }
    const unchanged = ready === hot.ready() && before === JSON.stringify({components: [...hot.incomingComponents],
      stores: [...hot.incomingStores], classes: [...hot.incomingClasses], closed: hot.classRestoreClosed})
      && owners.length === hot.components.size && stores.length === hot.stores.size
      && owners.every((value, index) => [...hot.components.values()][index] === value)
      && stores.every((value, index) => [...hot.stores.values()][index] === value);
    return {error, unchanged, maximum: Math.max(...owners.map(owner => owner.frame.path.length))};
  });
  expect(captured.maximum).toBe(length);
  expect(captured.unchanged).toBe(true);
  if (length === 32769) expect(captured.error).toContain('invalid or duplicate owner path');
  else expect(captured.error).toBeNull();
  expect(await page.locator('#hot-counter-A').evaluate((node, old) => node === old, original)).toBe(true);
  await page.locator('#hot-counter-A').click();
  await expect(page.locator('#hot-counter-A')).toHaveText('A: 2');
  await expect(page.locator('#hot-model')).toHaveText('Model 1 elm');
  if (length === 32768) {
    const independent = await page.evaluate(async () => {
      const hot = globalThis.__JX_HOT__, checkpoint = hot.capture();
      // Version-1 functional/store snapshots predating the optional class section remain valid.
      delete checkpoint.classes;
      const next = await import('/application.js?path-boundary=' + crypto.randomUUID());
      const independent = next.main !== globalThis.hotFixtureModule.main;
      hot.dispose(); hot.restore(JSON.parse(JSON.stringify(checkpoint))); next.main([]);
      globalThis.hotFixtureModule = next; await hot.ready();
      return independent;
    });
    expect(independent).toBe(true);
    await expect(page.locator('#hot-counter-A')).toHaveText('A: 2');
    await expect(page.locator('#hot-model')).toHaveText('Model 1 elm');
    await page.locator('#hot-counter-A').click();
    await expect(page.locator('#hot-counter-A')).toHaveText('A: 3');
  }
  await original.dispose();
  expect(errors).toEqual([]);
});
