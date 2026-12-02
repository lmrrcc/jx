import {test, expect, log, interaction} from './bench.js';

test('combined-reducer-identity: keys own reducer queues refs identifiers and memoized callback lifetimes', async ({page, open}) => {
  await open('combined-reducer-identity');
  const clear = () => page.evaluate(() => { globalThis.__benchLog = []; });
  const row = id => page.getByTestId('identity-' + id);
  const input = id => row(id).getByRole('textbox');
  const click = name => page.getByRole('button', {name, exact: true}).click();
  const increment = id => row(id).getByRole('button', {name: 'Increment through memo'}).click();
  const state = async (id, count, calls, draft, scaled = count) => {
    await expect(page.getByTestId('count-' + id)).toHaveText(String(count));
    await expect(page.getByTestId('calls-' + id)).toHaveText(String(calls));
    await expect(page.getByTestId('scaled-' + id)).toHaveText(String(scaled));
    await expect(input(id)).toHaveValue(draft);
  };
  await expect.poll(() => log(page)).toContain('callback setup b 1');
  const nodeA = await input('a').elementHandle();
  const nodeB = await input('b').elementHandle();
  const idA = await input('a').getAttribute('id');
  const idB = await input('b').getAttribute('id');
  expect(idA).not.toBe(idB);
  await clear();

  await interaction(['identity-reducer-layout', 'identity-input-layout'], async () => {
    await input('a').fill('alpha');
    await state('a', 0, 0, 'alpha');
    await expect.poll(() => log(page)).toEqual(['layout cleanup a 0', 'layout a 0 alpha']);
    await clear();
    await input('b').fill('beta');
    await state('b', 0, 0, 'beta');
    await expect.poll(() => log(page)).toEqual(['layout cleanup b 0', 'layout b 0 beta']);
    await clear();
    await row('a').getByRole('button', {name: 'Queue twice'}).click();
    await state('a', 2, 2, 'alpha');
    await expect.poll(() => log(page)).toEqual(['layout cleanup a 0', 'layout a 2 alpha']);
  });
  await clear();

  await interaction(['identity-reducer-callback', 'identity-reducer-ref', 'identity-reducer-memo'], async () => {
    await increment('b');
    await state('b', 1, 1, 'beta');
    await expect.poll(() => log(page)).toEqual(['layout cleanup b 0', 'layout b 1 beta']);
    await clear();
    await increment('a');
    await state('a', 3, 3, 'alpha');
    // An old memoized callback still dispatches against current reducer state;
    // its child and callback subscription do not rerender/restart.
    await expect.poll(() => log(page)).toEqual(['layout cleanup a 2', 'layout a 3 alpha']);
  });
  await clear();

  await interaction(['identity-key-reducer', 'identity-key-id', 'identity-key-ref',
    'identity-key-memo', 'identity-key-callback', 'identity-list-reducer', 'identity-list-id'], async () => {
    await click('Reverse rows');
    await expect(page.locator('li')).toHaveCount(2);
    expect(await page.locator('li').evaluateAll(nodes => nodes.map(node => node.dataset.testid))).toEqual(['identity-b', 'identity-a']);
    await state('a', 3, 3, 'alpha');
    await state('b', 1, 1, 'beta');
    expect(await nodeA.evaluate(node => node === document.querySelector('[data-testid="identity-a"] input'))).toBe(true);
    expect(await nodeB.evaluate(node => node === document.querySelector('[data-testid="identity-b"] input'))).toBe(true);
    await expect(input('a')).toHaveAttribute('id', idA);
    await expect(input('b')).toHaveAttribute('id', idB);
    expect(await log(page)).toEqual([]);
    await row('a').getByText('Row a', {exact: true}).click();
    await expect(input('a')).toBeFocused();
    await row('b').getByText('Row b', {exact: true}).click();
    await expect(input('b')).toBeFocused();
    await increment('a');
    await state('a', 4, 4, 'alpha');
    await state('b', 1, 1, 'beta');
    await expect.poll(() => log(page)).toEqual(['layout cleanup a 3', 'layout a 4 alpha']);
  });
  await clear();

  await interaction(['identity-props-reducer', 'identity-props-id', 'identity-reducer-id'], async () => {
    await click('Change labels');
    await expect(page.getByRole('textbox', {name: 'Renamed a', exact: true})).toHaveValue('alpha');
    await expect(page.getByRole('textbox', {name: 'Renamed b', exact: true})).toHaveValue('beta');
    await expect(input('a')).toHaveAttribute('id', idA);
    await expect(input('b')).toHaveAttribute('id', idB);
    await state('a', 4, 4, 'alpha');
    expect(await log(page)).toEqual([]);
  });

  await click('Change step');
  await state('a', 4, 4, 'alpha', 20);
  await state('b', 1, 1, 'beta', 5);
  // Observe the callback's visible result before inspecting subscription logs.
  await increment('a');
  await state('a', 9, 5, 'alpha', 45);
  await expect.poll(() => log(page)).toContain('callback cleanup a 1');
  await expect.poll(() => log(page)).toContain('callback setup a 5');
  await clear();
  await row('b').getByRole('button', {name: 'Queue twice'}).click();
  await state('b', 11, 3, 'beta', 55);
  await clear();

  // Real removal and key replacement must invalidate every instance-owned value;
  // the retained sibling remains independent under the new context.
  await interaction(['identity-key-reducer', 'identity-key-ref', 'identity-key-id', 'identity-list-reducer', 'identity-list-id'], async () => {
    await click('Toggle a');
    await expect(row('a')).toHaveCount(0);
    expect(await nodeA.evaluate(node => node.isConnected)).toBe(false);
    await expect.poll(() => log(page)).toEqual(['layout cleanup a 45', 'callback cleanup a 5']);
    await state('b', 11, 3, 'beta', 55);
    await click('Toggle a');
    await state('a', 0, 0, '', 0);
    await expect(input('a')).not.toHaveAttribute('id', idA);
    await increment('a');
    await state('a', 5, 1, '', 25);
    const restoredId = await input('a').getAttribute('id');
    await click('Replace a key');
    await state('a', 0, 0, '', 0);
    await expect(input('a')).not.toHaveAttribute('id', restoredId);
    await state('b', 11, 3, 'beta', 55);
    await expect(input('b')).toHaveAttribute('id', idB);
    expect(await nodeB.evaluate(node => node.isConnected)).toBe(true);
  });
  await nodeA.dispose();
  await nodeB.dispose();
});
