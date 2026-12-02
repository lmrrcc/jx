import {test, expect} from '@playwright/test';
import {readFile} from 'node:fs/promises';
import {compiledClassCheckpointPreflight} from '../../../jx-maven-plugin/src/main/resources/jx-hot-protocol.js';

async function open(page) {
  await page.route('**/preflight-host?*', route => route.fulfill({contentType: 'text/html', body:
    '<!doctype html><html><head><link rel="icon" href="data:,"></head><body style="padding-top:120px"><div id="root"></div></body></html>'}));
  await page.route('**/__jx_dev/version', route => route.fulfill({json: {version: 1, session: 'preflight', state: 'ready'}}));
  await page.goto('/preflight-host?fixture=candidate-preflight');
  const client = (await readFile(new URL('../../../jx-maven-plugin/src/main/resources/jx-dev-client.js', import.meta.url), 'utf8'))
    .replace('__JX_INITIAL_STATUS__', JSON.stringify({version: 1, session: 'preflight', state: 'ready'}));
  await page.addScriptTag({content: client});
  await page.evaluate(async modulePath => {
    globalThis.__JX_HOT__.deferMain = true;
    globalThis.preflightModulePath = modulePath;
    const initial = await import(modulePath + '?preflight=initial');
    globalThis.preflightInitial = initial;
    await globalThis.__JX_HOT__.boot(initial.main, {version: 1}, initial.preflightClasses);
  }, process.env.PREFLIGHT_MAVEN === '1' ? '/maven-entry.js' : '/application.js');
  await expect(page.locator('#candidate-state')).toHaveText('null');
}

async function replace(page, mode = 'valid', missing = false) {
  return page.evaluate(async ({mode, missing}) => {
    globalThis.candidateDecoderMode = mode;
    globalThis.candidateDifferentInitial = true;
    const next = await import(globalThis.preflightModulePath + '?candidate=' + crypto.randomUUID());
    try {
      await globalThis.__JX_HOT__.boot(next.main, {version: 2}, missing ? undefined : next.preflightClasses);
      return {ok: true, independent: next.main !== globalThis.preflightInitial.main};
    } catch (error) { return {error: String(error)}; }
  }, {mode, missing});
}

for (const mode of ['throw', 'invalid']) {
  test('candidate ' + mode + ' decoder rejects before old root disposal or application initialization', async ({page}) => {
    await open(page);
    await page.locator('#candidate-edit').click();
    await expect(page.locator('#candidate-state')).toHaveText('value:1');
    const old = await page.locator('#candidate-state').elementHandle();
    const result = await replace(page, mode);
    expect(result.error).toBeTruthy();
    await expect(page.locator('#candidate-state')).toHaveText('value:1');
    expect(await page.locator('#candidate-state').evaluate((node, old) => node === old, old)).toBe(true);
    expect(await page.evaluate(() => ({main: candidateMainCalls, app: candidateApplicationInitializations,
      runtime: runtimeApplicationInitializations, marker: document.body.dataset.candidateInitialized})))
      .toEqual({main: 1, app: 1, runtime: 1, marker: '1'});
    await page.locator('#candidate-edit').click();
    await expect(page.locator('#candidate-state')).toHaveText('value:2');
    expect(await replace(page)).toEqual({ok: true, independent: true});
    await expect(page.locator('#candidate-state')).toHaveText('value:2');
    expect(await page.locator('#candidate-state').evaluate((node, old) => node === old, old)).toBe(false);
    await old.dispose();
    await page.locator('#candidate-edit').click();
    await expect(page.locator('#candidate-state')).toHaveText('value:3');
  });
}

test('registry export discovery does not invoke validation or accessor properties', () => {
  expect(compiledClassCheckpointPreflight(undefined)).toBeUndefined();
  expect(() => compiledClassCheckpointPreflight(null)).toThrow('registry export');
  function registry() {}
  let calls = 0;
  Object.defineProperty(registry, 'validate', {configurable: true, get() { calls++; throw Error('getter'); }});
  expect(() => compiledClassCheckpointPreflight(registry)).toThrow('validate export');
  expect(calls).toBe(0);
  Object.defineProperty(registry, 'validate', {value: checkpoint => { expect(checkpoint).toEqual({classes: []}); calls++; }});
  const validate = compiledClassCheckpointPreflight(registry);
  expect(calls).toBe(0);
  expect(validate({classes: []})).toBeUndefined();
  expect(calls).toBe(1);
});

test('successful and malformed preflight never initializes the candidate application or mutates old DOM', async ({page}) => {
  await open(page);
  const result = await page.evaluate(async () => {
    const candidate = await import(globalThis.preflightModulePath + '?registry=' + crypto.randomUUID());
    const checkpoint = globalThis.__JX_HOT__.capture();
    const html = document.body.innerHTML;
    const changes = [];
    const observer = new MutationObserver(records => changes.push(...records));
    observer.observe(document.body, {childList: true, subtree: true, attributes: true, characterData: true});
    const failures = [];
    try {
      candidate.preflightClasses(checkpoint);
      for (const change of [value => value.classes[0].signature = 'unknown',
        value => value.classes[0].schema = 'unknown', value => value.classes.push(value.classes[0]),
        value => value.classes[0].payload = 'malformed', value => value.classes[0].payload = 'x'.repeat(1048577)]) {
        const invalid = structuredClone(checkpoint); change(invalid);
        try { candidate.preflightClasses(invalid); failures.push(null); }
        catch (error) { failures.push(String(error)); }
      }
      changes.push(...observer.takeRecords());
      return {failures, unchanged: html === document.body.innerHTML, changes: changes.length,
        main: candidateMainCalls, app: candidateApplicationInitializations, runtime: runtimeApplicationInitializations};
    } finally { observer.disconnect(); }
  });
  expect(result).toMatchObject({unchanged: true, changes: 0, main: 1, app: 1, runtime: 1});
  expect(result.failures).toHaveLength(5);
  expect(result.failures.every(value => typeof value === 'string' && value.length > 0)).toBe(true);
  await page.locator('#candidate-edit').click();
  await expect(page.locator('#candidate-state')).toHaveText('value:1');
});

test('candidate preflight preserves null and sparse state and rejects a missing registry', async ({page}) => {
  await open(page);
  for (const [action, expected] of [[null, 'null'], ['empty', 'absent'], ['undefined', 'undefined'], ['null', 'present-null'], ['edit', 'value:1']]) {
    if (action) await page.locator('#candidate-' + action).click();
    await expect(page.locator('#candidate-state')).toHaveText(expected);
    expect(await replace(page)).toEqual({ok: true, independent: true});
    await expect(page.locator('#candidate-state')).toHaveText(expected);
  }
  const old = await page.locator('#candidate-state').elementHandle();
  expect((await replace(page, 'valid', true)).error).toContain('candidate class checkpoint registry');
  expect(await page.locator('#candidate-state').evaluate((node, old) => node === old, old)).toBe(true);
  await old.dispose();
  await page.locator('#candidate-edit').click();
  await expect(page.locator('#candidate-state')).toHaveText('value:2');
});
