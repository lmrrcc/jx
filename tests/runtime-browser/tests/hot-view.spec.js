import {test, expect} from '@playwright/test';

for (const reference of [true, false]) for (const portal of [false, true]) {
  test(`${reference ? 'React' : 'JX'} retained ${portal ? 'portal' : 'DOM'} view keeps its creator through two hot forwarding positions`, async ({page}) => {
    await page.addInitScript(portal => { globalThis.hotBindingPortal = portal; }, portal);
    await page.goto('/hot?fixture=view-binding' + (reference ? '&reference=1' : ''));
    await expect(page.getByTestId('bound-counter')).toHaveText(['light:0', 'light:0']);
    const owners = await page.evaluate(() => globalThis.hotBindingOwners);
    expect(owners.length).toBeGreaterThan(0);
    for (const owner of owners) {
      expect(owner).toMatch(/ViewApplication/);
      expect(owner).not.toMatch(/ViewForwarder/);
    }
  });
  test(`${reference ? 'React' : 'JX'} retained ${portal ? 'portal' : 'DOM'} view skips a parent pulse and keeps independent mounted state`, async ({page}) => {
    const errors = []; page.on('pageerror', e => errors.push(e.message));
    await page.addInitScript(portal => { globalThis.hotBindingPortal = portal; }, portal);
    await page.goto('/hot?fixture=view-binding' + (reference ? '&reference=1' : ''));
    const counters = page.getByTestId('bound-counter');
    await expect(counters).toHaveText(['light:0', 'light:0']);
    await counters.first().click();
    await counters.nth(1).click(); await counters.nth(1).click();
    await expect(counters).toHaveText(['light:1', 'light:2']);
    await page.evaluate(() => { globalThis.hotBindingEvents = []; globalThis.hotBindingNodes = [...document.querySelectorAll('[data-testid="bound-counter"]')]; });
    await page.getByRole('button', {name: 'Pulse binding owner', exact: true}).click();
    await expect(page.getByTestId('bound-pulse')).toHaveText('1');
    expect(await page.evaluate(() => globalThis.hotBindingEvents)).toEqual([]);
    await expect(counters).toHaveText(['light:1', 'light:2']);
    expect(await page.evaluate(() => [...document.querySelectorAll('[data-testid="bound-counter"]')].every((node, i) => node === globalThis.hotBindingNodes[i]))).toBe(true);
    await page.getByRole('button', {name: 'Reverse binding owners', exact: true}).click();
    // Portal DOM order belongs to its destination; keyed logical owners still retain each counter.
    await expect(counters).toHaveText(portal ? ['light:1', 'light:2'] : ['light:2', 'light:1']);
    await page.getByRole('button', {name: 'Change binding context', exact: true}).click();
    await expect(counters).toHaveText(portal ? ['dark:1', 'dark:2'] : ['dark:2', 'dark:1']);
    expect(errors).toEqual([]);
  });
}
