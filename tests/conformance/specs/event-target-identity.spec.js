import {test, expect, log} from './bench.js';

test('event-target-identity: the same native DOM target has one Java identity across getters handlers and events', async ({page, open}) => {
  await open('event-target-identity');
  const inspect = page.getByRole('button', {name: 'Inspect target', exact: true});
  const clear = () => page.evaluate(() => { globalThis.__benchLog = []; });
  const expected = previous => [
    'child:self=true;target=true;current=true;capture=true;previous=' + previous,
    'parent:self=false;target=true;current=true;capture=true;previous=false'
  ];
  await inspect.click();
  expect(await log(page)).toEqual(expected(false));
  await clear();
  await inspect.click();
  expect(await log(page)).toEqual(expected(true));

  // Reusing an HTML id must not conflate a replacement node with the old target.
  await inspect.evaluate(node => { globalThis.__oldEventTarget = node; });
  await page.getByRole('button', {name: 'Replace target', exact: true}).click();
  expect(await inspect.evaluate(node => node !== globalThis.__oldEventTarget && !globalThis.__oldEventTarget.isConnected)).toBe(true);
  await page.evaluate(() => { delete globalThis.__oldEventTarget; });
  await clear();
  await inspect.click();
  expect(await log(page)).toEqual(expected(false));

  await page.getByLabel('Identity first').focus();
  await clear();
  await page.getByLabel('Identity second').focus();
  expect(await log(page)).toEqual(['identity-second:self=true;related=true;previous=true']);
  await clear();
  await page.getByLabel('Identity first').focus();
  expect(await log(page)).toEqual(['identity-first:self=true;related=true;previous=true']);
});
