import {test, expect, log} from './bench.js';

test('memoized-portal: retained native children bail out on parent updates while context and each mounted instance remain live', async ({page, open}) => {
  await open('memoized-portal');
  const click = name => page.getByRole('button', {name, exact: true}).click();
  const children = page.getByTestId('memoized-portal-child');
  const pulse = async (expected, texts) => {
    const offset = (await log(page)).length;
    await click('Pulse portal parent');
    // The parent DOM update is the commit barrier. The memoized portal's children
    // must not render or run a dependency-free layout effect for this update.
    await expect(page.getByTestId('portal-parent-pulse')).toHaveText(String(expected));
    await expect(children).toHaveText(texts);
    expect((await log(page)).slice(offset)).toEqual([]);
  };

  await expect(children).toHaveCount(0);
  await expect(page.getByTestId('portal-retry')).toHaveText('uninspected');
  await click('Probe portal construction retry');
  await expect(page.getByTestId('portal-retry')).toHaveText('failed once;empty=true;retry=retained');
  await click('Open memoized portal');
  await expect(children).toHaveText(['light:0']);
  const first = await children.first().elementHandle();
  expect(first).not.toBeNull();
  try {
    await children.first().click();
    await expect(children).toHaveText(['light:1']);
    await pulse(1, ['light:1']);
    expect(await children.first().evaluate((node, original) => node === original, first)).toBe(true);

    await click('Toggle duplicate portal');
    await expect(page.getByTestId('portal-copies')).toHaveText('two');
    await expect(children).toHaveText(['light:1', 'light:0']);
    const second = await children.nth(1).elementHandle();
    expect(second).not.toBeNull();
    try {
      expect(await children.nth(1).evaluate((node, original) => node !== original, first)).toBe(true);
      await children.nth(1).click();
      await children.nth(1).click();
      await expect(children).toHaveText(['light:1', 'light:2']);
      await pulse(2, ['light:1', 'light:2']);

      const offset = (await log(page)).length;
      await click('Change memoized portal context');
      await expect(children).toHaveText(['dark:1', 'dark:2']);
      const contextTrace = (await log(page)).slice(offset);
      for (const count of [1, 2]) {
        expect(contextTrace).toContain('portal-render:dark:' + count);
        expect(contextTrace).toContain('portal-layout:dark:' + count);
        expect(contextTrace).toContain('portal-cleanup:light:' + count);
      }
      expect(await children.first().evaluate((node, original) => node === original, first)).toBe(true);
      expect(await children.nth(1).evaluate((node, original) => node === original, second)).toBe(true);
      await pulse(3, ['dark:1', 'dark:2']);

      await click('Toggle duplicate portal');
      await expect(page.getByTestId('portal-copies')).toHaveText('one');
      await expect(children).toHaveText(['dark:1']);
      expect(await second.evaluate(node => node.isConnected)).toBe(false);
      expect(await children.first().evaluate((node, original) => node === original, first)).toBe(true);
      await pulse(4, ['dark:1']);
    } finally {
      await second.dispose();
    }

    const offset = (await log(page)).length;
    await click('Close memoized portal');
    await expect(children).toHaveCount(0);
    expect(await first.evaluate(node => node.isConnected)).toBe(false);
    expect((await log(page)).slice(offset)).toContain('portal-cleanup:dark:1');
    // Both positions now consume the new portal before its retained slot has
    // been materialized even once. They still receive separate mounted state.
    await click('Toggle duplicate portal');
    await expect(page.getByTestId('portal-copies')).toHaveText('two');
    await click('Open memoized portal');
    await expect(children).toHaveText(['dark:0', 'dark:0']);
    expect(await children.first().evaluate((node, original) => node === original, first)).toBe(false);
    const reopened = await children.first().elementHandle();
    try {
      expect(await children.nth(1).evaluate((node, original) => node !== original, reopened)).toBe(true);
    } finally {
      await reopened.dispose();
    }
    await pulse(5, ['dark:0', 'dark:0']);
  } finally {
    await first.dispose();
  }
});
