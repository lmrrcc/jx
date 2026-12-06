import {test, expect, log, interaction} from './bench.js';
import {attachDevTools, inspectedLabels} from './devtools.js';

test('combined-deferred-hooks: urgent owners retain committed previews through controlled selection, failure and replacement', async ({page, open}) => {
  await attachDevTools(page);
  const reports = await open('combined-deferred-hooks', {expectErrors: true});
  const click = name => page.getByRole('button', {name, exact: true}).click();
  const field = name => page.getByTestId('deferred-' + name);
  const item = (name, kind) => page.getByTestId('deferred-' + name + '-' + kind);
  const command = (name, action) => field(name).getByRole('button', {name: action, exact: true}).click();
  const text = (request, policy, value, count, store, revision) => `${request}/${policy}|${value}:${count}|${store}@${revision}`;
  const initialA = text('initial', 'alpha:2', 1, 2, 1, 0);
  const initialA2 = text('initial', 'alpha:2', 10, 20, 1, 0);
  const initialB = text('initial', 'beta:5', 1, 2, 1, 0);
  const initialB2 = text('initial', 'beta:5', 10, 20, 1, 0);
  const sheets = page.locator('style[data-insertion-owner^="deferred-"]');
  const operations = () => log(page).then(entries => entries.filter(entry => !entry.startsWith('deferred format ')));
  const view = async (name, current, preview, stale, width) => {
    await expect(item(name, 'current')).toHaveText(current);
    await expect(item(name, 'preview')).toHaveText(preview);
    await expect(item(name, 'preview')).toHaveAttribute('data-preview', preview);
    await expect(field(name)).toHaveAttribute('aria-busy', String(stale));
    await expect(item(name, 'preview')).toHaveCSS('opacity', stale ? '0.5' : '1');
    await expect(item(name, 'preview')).toHaveCSS('width', width + 'px');
    await expect(item(name, 'geometry')).toHaveText(width + 'px|rgb(10, 20, 30)');
  };
  const audit = async (owners, consumers, transports) => {
    await click('Audit tasks');
    const value = await page.getByTestId('deferred-audit').textContent();
    expect(value).toMatch(new RegExp(`^owners=${owners};consumers=${consumers};transports=${transports}; source ${owners}/${owners} opened `));
    const counts = value.match(/ opened (\d+)\/(\d+) closed (\d+)\/(\d+)$/);
    expect(counts).not.toBeNull();
    expect(Number(counts[1]) - Number(counts[3])).toBe(owners);
    expect(Number(counts[2]) - Number(counts[4])).toBe(owners);
    return [Number(counts[2]), Number(counts[4])];
  };
  const inspect = async (owner, firstCurrent, firstPreview, secondCurrent, secondPreview) => {
    const before = await operations();
    const markup = await page.locator('#app').innerHTML();
    expect(await inspectedLabels(page, `[data-testid="deferred-owner-${owner}"]`, 'deferred/')).toEqual([
      `deferred/${owner}-first=${firstCurrent} => ${firstPreview}`,
      `deferred/${owner}-second=${secondCurrent} => ${secondPreview}`
    ]);
    expect(await operations()).toEqual(before);
    expect(await page.locator('#app').innerHTML()).toBe(markup);
  };
  const notify = async expected => {
    const before = (await log(page)).filter(entry => entry.startsWith('deferred notify ')).length;
    await click('Notify previews');
    expect((await log(page)).filter(entry => entry.startsWith('deferred notify ')).slice(before).sort())
      .toEqual(expected.map(([name, current, preview]) => `deferred notify ${name} ${current} => ${preview}|probe`).sort());
  };
  const action = async (name, expected) => {
    const before = (await log(page)).filter(entry => entry.startsWith('deferred action ')).length;
    await command(name, 'Preview action');
    expect((await log(page)).filter(entry => entry.startsWith('deferred action ')).slice(before))
      .toEqual([`deferred action ${name} ${expected}`]);
  };

  await expect(field('a-first').getByRole('button', {name: 'Start FIRST', exact: true})).toBeEnabled();
  const observerCounts = await audit(4, 0, 0);
  await expect(sheets).toHaveCount(4);
  const original = await item('a-first', 'preview').elementHandle();
  const peer = await item('b-second', 'preview').elementHandle();
  const firstSheet = await page.locator('style[data-insertion-owner="deferred-a-first"]').elementHandle();
  const originalId = await item('a-first', 'preview').getAttribute('id');
  let selectedA, selectedA2, selectedB, selectedB2;
  try {
    await interaction(['deferred-hook-custom', 'deferred-hook-callback', 'deferred-hook-debug',
      'deferred-hook-event', 'deferred-hook-insertion', 'deferred-hook-reducer', 'deferred-hook-store',
      'deferred-hook-attributes', 'deferred-hook-mouse', 'deferred-hook-style'], async () => {
      await command('a-first', 'Start FIRST');
      // Assert urgent ownership before any next click: removing deferral must
      // fail this assertion instead of timing out on controls hidden by Suspense.
      await view('a-first', text('FIRST', 'alpha:2', 1, 2, 1, 0), initialA, true, 26);
      await command('a-second', 'Start SECOND');
      await command('b-second', 'Start PEER');
      await command('a-first', 'Edit value');
      await command('a-first', 'Edit value');
      await command('a-first', 'Dispatch action');
      await command('b-second', 'Edit value');
      await click('Publish source');
      await click('Publish source');
      await click('Change alpha policy');
      selectedA = text('FIRST', 'alpha:4', 3, 5, 3, 2);
      selectedA2 = text('SECOND', 'alpha:4', 10, 20, 3, 2);
      selectedB = text('initial', 'beta:5', 1, 2, 3, 2);
      selectedB2 = text('PEER', 'beta:5', 11, 20, 3, 2);
      await view('a-first', selectedA, initialA, true, 26);
      await view('a-second', selectedA2, initialA2, true, 53);
      await view('b-first', selectedB, initialB, true, 29);
      await view('b-second', selectedB2, initialB2, true, 56);
      await expect(item('a-first', 'value')).toHaveText('3:5');
      expect(await audit(4, 3, 3)).toEqual(observerCounts);
      expect(await firstSheet.evaluate(node => node.isConnected)).toBe(true);
      await action('a-first', initialA);
      await notify([['a-first', selectedA, initialA], ['a-second', selectedA2, initialA2],
        ['b-first', selectedB, initialB], ['b-second', selectedB2, initialB2]]);
      await inspect('a', selectedA, initialA, selectedA2, initialA2);
      await inspect('a', selectedA, initialA, selectedA2, initialA2);
      await expect(page.getByTestId('deferred-fallback-a')).toHaveCount(0);
      await expect(page.getByTestId('deferred-fallback-b')).toHaveCount(0);

      await click('Resolve PEER');
      await audit(4, 2, 2);
      await view('b-second', selectedB2, initialB2, true, 56);
      await click('Resolve SECOND');
      await audit(4, 1, 1);
      await view('a-second', selectedA2, initialA2, true, 53);
      await view('a-first', selectedA, initialA, true, 26);
      expect(await firstSheet.evaluate(node => node.isConnected)).toBe(true);
      await click('Resolve FIRST');
      await view('a-first', selectedA, selectedA, false, 35);
      await view('a-second', selectedA2, selectedA2, false, 57);
      await view('b-first', selectedB, selectedB, false, 31);
      await view('b-second', selectedB2, selectedB2, false, 59);
      expect(await firstSheet.evaluate(node => node.isConnected)).toBe(false);
      expect(await original.evaluate(node => node === document.querySelector('[data-testid="deferred-a-first-preview"]'))).toBe(true);
      await expect(sheets).toHaveCount(4);
      expect(await audit(4, 0, 0)).toEqual(observerCounts);
      await action('a-first', selectedA);
      await notify([['a-first', selectedA, selectedA], ['a-second', selectedA2, selectedA2],
        ['b-first', selectedB, selectedB], ['b-second', selectedB2, selectedB2]]);
      await inspect('a', selectedA, selectedA, selectedA2, selectedA2);
    });

    await interaction(['deferred-hook-callback', 'deferred-hook-debug', 'deferred-hook-insertion', 'deferred-hook-style'], async () => {
      const previous = await page.locator('style[data-insertion-owner="deferred-a-first"]').elementHandle();
      try {
        const updated = text('UPDATED', 'alpha:4', 3, 5, 3, 2);
        await command('a-first', 'Start UPDATED');
        await view('a-first', updated, selectedA, true, 35);
        await action('a-first', selectedA);
        expect(await previous.evaluate(node => node.isConnected)).toBe(true);
        await inspect('a', updated, selectedA, selectedA2, selectedA2);
        await click('Resolve UPDATED');
        await view('a-first', updated, updated, false, 35);
        await action('a-first', updated);
        expect(await previous.evaluate(node => node.isConnected)).toBe(false);
        selectedA = updated;
        await audit(4, 0, 0);
      } finally { await previous.dispose(); }
    });

    await interaction(['deferred-hook-custom', 'deferred-hook-event', 'deferred-hook-insertion', 'deferred-hook-reducer'], async () => {
      await command('a-second', 'Start REMOVED');
      await view('a-second', text('REMOVED', 'alpha:4', 10, 20, 3, 2), selectedA2, true, 57);
      await click('Remove alpha');
      await expect(page.getByTestId('deferred-owner-a')).toHaveCount(0);
      await expect(sheets).toHaveCount(2);
      await audit(2, 0, 1);
      expect(await original.evaluate(node => node.isConnected)).toBe(false);
      await click('Restore alpha');
      selectedA = text('initial', 'alpha:4', 1, 2, 3, 2);
      selectedA2 = text('initial', 'alpha:4', 10, 20, 3, 2);
      await view('a-first', selectedA, selectedA, false, 30);
      await view('a-second', selectedA2, selectedA2, false, 57);
      await expect(item('a-first', 'preview')).not.toHaveAttribute('id', originalId);
      await command('a-second', 'Start FRESH');
      await command('a-second', 'Edit value');
      await click('Resolve REMOVED');
      await expect.poll(() => log(page)).toContain('snapshot ignored a-second REMOVED');
      const fresh = text('FRESH', 'alpha:4', 11, 20, 3, 2);
      await view('a-second', fresh, selectedA2, true, 57);
      await audit(4, 1, 1);
      await click('Resolve FRESH');
      await view('a-second', fresh, fresh, false, 58);
      selectedA2 = fresh;
      await view('b-second', selectedB2, selectedB2, false, 59);
      expect(await peer.evaluate(node => node === document.querySelector('[data-testid="deferred-b-second-preview"]'))).toBe(true);
      await audit(4, 0, 0);
    });

    expect(reports).toEqual([]);
    await interaction(['deferred-hook-custom', 'deferred-hook-event', 'deferred-hook-debug', 'deferred-hook-reducer'], async () => {
      await command('a-first', 'Start FAILED');
      await view('a-first', text('FAILED', 'alpha:4', 1, 2, 3, 2), selectedA, true, 30);
      await click('Reject FAILED');
      await expect(page.getByRole('alert')).toHaveText('failed alpha: rejected FAILED');
      await expect(page.getByTestId('deferred-owner-a')).toHaveCount(0);
      await expect(sheets).toHaveCount(2);
      await audit(2, 0, 0);
      await notify([['b-first', selectedB, selectedB], ['b-second', selectedB2, selectedB2]]);
      expect(reports.length).toBeGreaterThan(0);
      expect(reports.every(report => report.startsWith('console: ') && report.includes('rejected FAILED'))).toBe(true);
      await click('Reset alpha');
      await expect(page.getByRole('alert')).toHaveCount(0);
      selectedA2 = text('initial', 'alpha:4', 10, 20, 3, 2);
      await view('a-first', selectedA, selectedA, false, 30);
      await view('a-second', selectedA2, selectedA2, false, 57);
      await inspect('a', selectedA, selectedA, selectedA2, selectedA2);
      await command('a-first', 'Start RECOVER');
      await command('a-first', 'Edit value');
      await command('a-first', 'Dispatch action');
      const recovered = text('RECOVER', 'alpha:4', 2, 5, 3, 2);
      await view('a-first', recovered, selectedA, true, 30);
      await click('Resolve RECOVER');
      await view('a-first', recovered, recovered, false, 34);
      selectedA = recovered;
      await audit(4, 0, 0);
      expect(await peer.evaluate(node => node.isConnected)).toBe(true);
    });

    await interaction(['deferred-hook-custom', 'deferred-hook-callback', 'deferred-hook-debug',
      'deferred-hook-event', 'deferred-hook-insertion', 'deferred-hook-store', 'deferred-hook-style'], async () => {
      await command('a-first', 'Start SUPERSEDED');
      await command('a-first', 'Edit value');
      await click('Publish source');
      await command('a-first', 'Start REPLACEMENT');
      await audit(4, 1, 2);
      const replacement = text('REPLACEMENT', 'alpha:4', 3, 5, 4, 3);
      await view('a-first', replacement, selectedA, true, 34);
      await action('a-first', selectedA);
      await click('Resolve REPLACEMENT');
      await view('a-first', replacement, replacement, false, 36);
      await action('a-first', replacement);
      await audit(4, 0, 1);
      selectedA = replacement;
      selectedA2 = text('initial', 'alpha:4', 10, 20, 4, 3);
      selectedB = text('initial', 'beta:5', 1, 2, 4, 3);
      selectedB2 = text('PEER', 'beta:5', 11, 20, 4, 3);
      await view('a-second', selectedA2, selectedA2, false, 58);
      await view('b-second', selectedB2, selectedB2, false, 60);
      const markup = await page.locator('#app').innerHTML();
      const before = await operations();
      await click('Resolve SUPERSEDED');
      await expect.poll(() => log(page)).toContain('snapshot ignored a-first SUPERSEDED');
      expect(await page.locator('#app').innerHTML()).toBe(markup);
      expect((await operations()).filter(entry => !entry.startsWith('snapshot ignored ')))
        .toEqual(before.filter(entry => !entry.startsWith('snapshot ignored ')));
      await audit(4, 0, 0);
      await inspect('a', selectedA, selectedA, selectedA2, selectedA2);
      await notify([['a-first', selectedA, selectedA], ['a-second', selectedA2, selectedA2],
        ['b-first', selectedB, selectedB], ['b-second', selectedB2, selectedB2]]);
      expect((await log(page)).some(entry => entry.startsWith('deferred commit a-first SUPERSEDED/'))).toBe(false);
    });

    await click('Close all');
    await expect(sheets).toHaveCount(0);
    await audit(0, 0, 0);
    const before = await operations();
    await click('Notify previews');
    expect(await operations()).toEqual(before);
    expect((await log(page)).filter(entry => entry.startsWith('snapshot start '))).toHaveLength(10);
    expect((await log(page)).filter(entry => entry.startsWith('snapshot ignored ')))
      .toEqual(['snapshot ignored a-second REMOVED', 'snapshot ignored a-first SUPERSEDED']);
    expect(reports.every(report => report.startsWith('console: ') && report.includes('rejected FAILED'))).toBe(true);
  } finally {
    await original.dispose(); await peer.dispose(); await firstSheet.dispose();
  }
});
