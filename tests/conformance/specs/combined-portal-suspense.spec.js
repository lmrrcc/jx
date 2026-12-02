import {test, expect, interaction, log, modeOf} from './bench.js';

test('combined-portal-suspense: urgent suspension hides a portal while transitions keep its committed instance interactive', async ({page, open}, info) => {
  await open('combined-portal-suspense');
  const click = name => page.getByRole('button', {name, exact: true}).click();
  const panel = page.getByTestId('suspended-portal-panel');
  const count = page.getByTestId('suspended-portal-count');
  const data = page.getByTestId('suspended-portal-data');
  const fallback = page.getByTestId('suspended-portal-fallback');
  const pending = page.getByTestId('suspended-portal-pending');
  const draft = page.getByLabel('Suspended portal draft', {exact: true});
  const reference = async value => {
    await click('Inspect suspended portal ref');
    await expect(page.getByTestId('suspended-portal-ref')).toHaveText(value);
  };
  await expect(panel).toHaveCount(0);
  await click('Open suspended portal');
  await expect(panel).toBeVisible();
  await expect(data).toHaveText('initial');
  const original = await panel.elementHandle();
  const originalInput = await draft.elementHandle();
  expect(original).not.toBeNull();
  expect(originalInput).not.toBeNull();
  try {
    expect(await original.evaluate(node => node.parentElement === document.body)).toBe(true);
    await count.click();
    await count.click();
    await expect(count).toHaveText('2');
    await draft.fill('draft across suspension');
    await reference('attached');

    await interaction(['suspense-portal-hide', 'suspense-portal-layout', 'suspense-portal-ref', 'suspense-retained-state'], async () => {
      const offset = (await log(page)).length;
      await click('Load urgent portal data');
      await expect(fallback).toBeVisible();
      await expect(panel).toBeHidden();
      expect(await original.evaluate(node => node.isConnected)).toBe(true);
      expect((await log(page)).slice(offset)).toEqual(['suspended-portal-cleanup:initial']);
      await reference('cleared');
      await click('Resolve portal data');
      await expect(data).toHaveText('urgent');
      await expect(panel).toBeVisible();
      await expect(fallback).toHaveCount(0);
      await expect(count).toHaveText('2');
      await expect(draft).toHaveValue('draft across suspension');
      expect(await panel.evaluate((node, before) => node === before, original)).toBe(true);
      expect(await draft.evaluate((node, before) => node === before, originalInput)).toBe(true);
      // Native React repeats reveal effects in the direct/hydrated Strict roots;
      // the separately loaded route has only the reconnect pair. These exact
      // native sequences are required on both sides in the matching host mode.
      expect((await log(page)).slice(offset)).toEqual([
        'suspended-portal-cleanup:initial', 'suspended-portal-layout:urgent',
        ...(modeOf(info) === 'lazy' ? [] : ['suspended-portal-cleanup:urgent', 'suspended-portal-layout:urgent'])
      ]);
      await reference('attached');
    });

    await interaction(['transition-portal-live', 'transition-suspense-retain'], async () => {
      const offset = (await log(page)).length;
      await click('Load transition portal data');
      await expect(pending).toHaveText('pending');
      await expect(panel).toBeVisible();
      await expect(data).toHaveText('urgent');
      await expect(fallback).toHaveCount(0);
      await reference('attached');
      // An urgent update in the already committed portal must remain usable while
      // its replacement render is suspended on the explicitly unresolved gate.
      await count.click();
      await expect(count).toHaveText('3');
      await draft.fill('edited during transition');
      await expect(pending).toHaveText('pending');
      expect((await log(page)).slice(offset)).toEqual([]);
      await click('Resolve portal data');
      await expect(data).toHaveText('transition');
      await expect(pending).toHaveText('idle');
      await expect(count).toHaveText('3');
      await expect(draft).toHaveValue('edited during transition');
      expect(await panel.evaluate((node, before) => node === before, original)).toBe(true);
      expect(await draft.evaluate((node, before) => node === before, originalInput)).toBe(true);
      expect((await log(page)).slice(offset)).toEqual([
        'suspended-portal-cleanup:urgent', 'suspended-portal-layout:transition'
      ]);
    });

    await click('Load transition portal data');
    await expect(pending).toHaveText('pending');
    await click('Close suspended portal');
    await expect(panel).toHaveCount(0);
    expect(await original.evaluate(node => node.isConnected)).toBe(false);
    await reference('cleared');
    await click('Resolve portal data');
    await expect(pending).toHaveText('idle');
    await expect(panel).toHaveCount(0);
    await click('Open suspended portal');
    await expect(panel).toBeVisible();
    await expect(data).toHaveText('initial');
    await expect(count).toHaveText('0');
    await expect(draft).toHaveValue('initial draft');
    expect(await panel.evaluate((node, before) => node === before, original)).toBe(false);
    await reference('attached');
    await click('Close suspended portal');
    await expect(panel).toHaveCount(0);
  } finally {
    await original.dispose();
    await originalInput.dispose();
  }
});
