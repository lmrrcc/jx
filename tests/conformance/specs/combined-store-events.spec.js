import {test, expect, log, interaction} from './bench.js';

test('combined-store-events: notifications read committed context snapshots and drafts while subscriptions follow their owner', async ({page, open}) => {
  await open('combined-store-events');
  const click = name => page.getByRole('button', {name, exact: true}).click();
  const row = owner => page.getByTestId('store-reader-' + owner);
  const input = owner => row(owner).getByRole('textbox');
  const quote = owner => page.getByTestId('store-quote-' + owner);
  const receipt = owner => page.getByTestId('store-receipt-' + owner);
  const clear = () => page.evaluate(() => { globalThis.__benchLog = []; });
  const audit = async (primary, secondary) => {
    await click('Inspect subscriptions');
    await expect(page.getByTestId('store-audit')).toHaveText('primary ' + primary + '; secondary ' + secondary);
  };
  const snapshots = async (a, b) => {
    await expect(page.getByTestId('store-snapshot-a')).toHaveText(a);
    await expect(page.getByTestId('store-snapshot-b')).toHaveText(b);
  };
  // The harness mounts in StrictMode: setup/cleanup/setup leaves two live owners.
  await audit('2/2 opened 4/4 closed 2/2', '0/0 opened 0/0 closed 0/0');
  const nodeA = await input('a').elementHandle();
  const nodeB = await input('b').elementHandle();
  const idA = await input('a').getAttribute('id');
  const idB = await input('b').getAttribute('id');
  expect(idA).not.toBe(idB);
  try {
    await interaction(['store-local-state', 'store-controlled-draft', 'store-derived-memo',
      'store-layout-snapshot', 'store-dom-ref', 'store-generated-id'], async () => {
      await input('a').fill('alpha');
      await input('b').fill('beta');
      await clear();
      await click('Publish primary');
      await snapshots('2@1', '2@1');
      await expect(quote('a')).toHaveText('light:2');
      await expect.poll(async () => (await log(page)).sort()).toEqual(['commit a light:2 alpha', 'commit b light:2 beta']);
      await expect(input('a')).toHaveAttribute('id', idA);
      await expect(input('b')).toHaveAttribute('id', idB);
      expect(await nodeA.evaluate(node => node === document.querySelector('[data-testid="store-reader-a"] input'))).toBe(true);
      expect(await nodeB.evaluate(node => node === document.querySelector('[data-testid="store-reader-b"] input'))).toBe(true);
    });

    await interaction(['event-store-snapshot', 'event-local-state', 'event-controlled-draft',
      'event-ref-owner', 'event-strict-owner'], async () => {
      await clear();
      await click('Notify primary');
      await expect(receipt('a')).toHaveText('Reader a|light:2|alpha|1');
      await expect(receipt('b')).toHaveText('Reader b|light:2|beta|1');
      // Hydration may subscribe the independent Suspense owner after its sibling.
      // Require exactly one delivery to each owner, without inventing a sibling order.
      await expect.poll(async () => (await log(page)).sort()).toEqual([
        'notice a primary Reader a|light:2|alpha|1', 'notice b primary Reader b|light:2|beta|1'
      ]);
    });

    await interaction(['event-context', 'event-provider', 'event-derived-memo',
      'event-effect-lifetime', 'event-current-props'], async () => {
      await click('Change policy');
      await expect(quote('a')).toHaveText('dark:2');
      await expect(quote('b')).toHaveText('light:2');
      await click('Rename reader');
      await expect(page.getByRole('textbox', {name: 'Renamed a', exact: true})).toHaveValue('alpha');
      await click('Notify primary');
      await expect(receipt('a')).toHaveText('Renamed a|dark:2|alpha|2');
      await expect(receipt('b')).toHaveText('Reader b|light:2|beta|2');
      await audit('2/2 opened 4/4 closed 2/2', '0/0 opened 0/0 closed 0/0');
    });

    await interaction(['event-transition-commit', 'event-suspense-commit',
      'event-promise-commit', 'context-transition-commit'], async () => {
      // A rendered but suspended callback must not expose uncommitted Context.
      await input('a').fill('edited');
      await click('Stage policy');
      await expect(page.getByTestId('policy-pending')).toHaveText('pending');
      await expect(quote('a')).toHaveText('dark:2');
      await expect(page.getByTestId('store-fallback')).toHaveCount(0);
      await clear();
      await click('Notify primary');
      await expect(receipt('a')).toHaveText('Renamed a|dark:2|edited|3');
      await expect(receipt('b')).toHaveText('Reader b|light:2|beta|3');
      await expect(page.getByTestId('policy-pending')).toHaveText('pending');
      expect((await log(page)).some(entry => entry.includes('amber'))).toBe(false);
      await click('Commit policy');
      await expect(page.getByTestId('policy-pending')).toHaveText('idle');
      await expect(quote('a')).toHaveText('amber:2');
      await expect(input('a')).toHaveValue('edited');
      await expect(input('a')).toHaveAttribute('id', idA);
      expect(await nodeA.evaluate(node => node === document.querySelector('[data-testid="store-reader-a"] input'))).toBe(true);
      await click('Notify primary');
      await expect(receipt('a')).toHaveText('Renamed a|amber:2|edited|4');
      await expect(receipt('b')).toHaveText('Reader b|light:2|beta|4');
      await audit('2/2 opened 4/4 closed 2/2', '0/0 opened 0/0 closed 0/0');
    });

    await interaction(['store-context-source', 'store-provider-source', 'store-effect-ownership'], async () => {
      // Context replaces only a's source, keeping its local state and DOM owner.
      await click('Switch a to secondary');
      await snapshots('10@0', '2@1');
      await expect(input('a')).toHaveValue('edited');
      await expect(input('a')).toHaveAttribute('id', idA);
      await audit('1/1 opened 4/4 closed 3/3', '1/1 opened 1/1 closed 0/0');
      await clear();
      await click('Notify primary');
      await expect(receipt('b')).toHaveText('Reader b|light:2|beta|5');
      await expect(receipt('a')).toHaveText('Renamed a|amber:2|edited|4');
      await expect.poll(() => log(page)).toEqual(['notice b primary Reader b|light:2|beta|5']);
      await click('Publish primary');
      await snapshots('10@0', '3@2');
      await click('Notify secondary');
      await expect(receipt('a')).toHaveText('Renamed a|amber:10|edited|5');
    });

    await interaction(['store-key-owner', 'store-conditional-owner', 'store-strict-owner',
      'event-key-owner', 'event-conditional-owner'], async () => {
      // A new key and a true unmount reset the owner, while b remains independent.
      await click('Replace reader key');
      await expect(input('a')).toHaveValue('');
      await expect(receipt('a')).toHaveText('none');
      await expect(page.getByTestId('store-notices-a')).toHaveText('0');
      await expect(input('a')).not.toHaveAttribute('id', idA);
      expect(await nodeA.evaluate(node => node.isConnected)).toBe(false);
      await audit('1/1 opened 4/4 closed 3/3', '1/1 opened 3/3 closed 2/2');
      await click('Toggle reader a');
      await expect(row('a')).toHaveCount(0);
      await audit('1/1 opened 4/4 closed 3/3', '0/0 opened 3/3 closed 3/3');
      await clear();
      await click('Notify secondary');
      expect(await log(page)).toEqual([]);
      await click('Publish secondary');
      await click('Notify primary');
      await expect(receipt('b')).toHaveText('Reader b|light:3|beta|6');
      await expect.poll(() => log(page)).toEqual(['notice b primary Reader b|light:3|beta|6']);
      await click('Toggle reader a');
      await snapshots('11@1', '3@2');
      await expect(input('a')).toHaveValue('');
      await expect(receipt('a')).toHaveText('none');
      await audit('1/1 opened 4/4 closed 3/3', '1/1 opened 5/5 closed 4/4');
      await click('Notify secondary');
      await expect(receipt('a')).toHaveText('Renamed a|amber:11||1');
      await expect(input('b')).toHaveValue('beta');
      await expect(input('b')).toHaveAttribute('id', idB);
      expect(await nodeB.evaluate(node => node === document.querySelector('[data-testid="store-reader-b"] input'))).toBe(true);
    });
  } finally {
    await nodeA.dispose();
    await nodeB.dispose();
  }
});
