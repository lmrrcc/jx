import {test, expect, log, interaction} from './bench.js';

test('functional-hook-interactions: callback identity connects context reducer memo and committed effect lifetimes', async ({page, open}) => {
  await open('functional-hook-interactions');
  const clear = () => page.evaluate(() => { globalThis.__benchLog = []; });
  const value = async count => {
    await expect(page.getByTestId('hook-count')).toHaveText(String(count));
    await expect(page.getByTestId('hook-derived')).toHaveText(String(count * 10));
  };
  const click = name => page.getByRole('button', {name, exact: true}).click();
  await value(0);
  await expect.poll(() => log(page)).toContain('subscription setup 1');
  await expect.poll(() => log(page)).toContain('derived setup 0');
  await clear();

  await interaction('callback-memo-bailout', async () => {
    await click('Unrelated update');
    await expect(page.getByTestId('hook-noise')).toHaveText('1');
    expect(await log(page)).toEqual([]);
    await click('Increment through memo');
    await value(1);
    await expect.poll(() => log(page)).toEqual(['derived cleanup 0', 'derived setup 1']);
  });
  await clear();

  await interaction('reducer-memo-derived', async () => {
    await click('Queue twice');
    await value(3);
    await expect.poll(() => log(page)).toEqual(['derived cleanup 1', 'derived setup 3']);
    await clear();
    await click('Unrelated update');
    await expect(page.getByTestId('hook-noise')).toHaveText('2');
    await value(3);
    expect(await log(page)).toEqual([]);
  });

  await interaction(['context-callback-fresh', 'callback-effect-lifetime'], async () => {
    await click('Change step');
    await expect(page.getByTestId('hook-step')).toHaveText('2');
    await value(3);
    await expect.poll(() => log(page)).toEqual([
      'action render', 'action render', 'subscription cleanup 1', 'subscription setup 2'
    ]);
    await clear();
    await click('Increment through memo');
    await value(5);
    await expect.poll(() => log(page)).toEqual(['derived cleanup 3', 'derived setup 5']);
    await clear();
    await click('Invoke committed callback');
    await value(7);
    await expect.poll(() => log(page)).toEqual(['derived cleanup 5', 'derived setup 7']);
    await clear();
    await click('Toggle worker');
    await expect(page.getByRole('region', {name: 'Functional worker'})).toHaveCount(0);
    await expect.poll(() => log(page)).toEqual(['subscription cleanup 2', 'derived cleanup 7']);
    await clear();
    await click('Toggle worker');
    await value(0);
    await expect.poll(() => log(page)).toContain('subscription setup 2');
    await clear();
    await click('Invoke committed callback');
    await value(2);
    await expect.poll(() => log(page)).toEqual(['derived cleanup 0', 'derived setup 2']);
  });
});
