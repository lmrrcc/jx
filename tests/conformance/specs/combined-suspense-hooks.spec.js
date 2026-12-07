import {test, expect, log, interaction} from './bench.js';
import {attachDevTools, inspectedLabels} from './devtools.js';

test('combined-suspense-hooks: only selected committed scopes acquire resources, retain urgent inputs and restore authored styles', async ({page, open}) => {
  await attachDevTools(page);
  const reports = await open('combined-suspense-hooks', {expectErrors: true});
  const url = page.url(), click = name => page.getByRole('button', {name, exact: true}).click();
  const quote = name => page.getByTestId(name + '-quote');
  const scope = owner => page.getByTestId('suspended-scope-' + owner);
  const scene = owner => page.getByTestId('suspended-' + owner);
  const input = owner => page.getByRole('textbox', {name: owner + ' request amount', exact: true});
  const sheets = page.locator('style[data-insertion-owner^="suspended-"]');
  const q = (request, owner, delta, amount, count, source, revision) => `${request}/${owner}:${delta}|${amount}|${count}|${source}@${revision}`;
  const current = new Map();
  const audit = async (owners, consumers, transports, calls) => {
    await click('Audit'); const value = await page.getByTestId('suspended-audit').textContent();
    expect(value).toMatch(new RegExp(`^owners=${owners};consumers=${consumers};transports=${transports}; source ${calls}/${calls} opened `));
    const counts = value.match(/ opened (\d+)\/(\d+) closed (\d+)\/(\d+)$/);
    expect(counts).not.toBeNull();
    expect(Number(counts[1]) - Number(counts[3])).toBe(calls);
    expect(Number(counts[2]) - Number(counts[4])).toBe(calls);
    return counts.slice(1).map(Number);
  };
  const view = async (owner, request, delta, amount, firstCount, source, revision, display = 'inline-block') => {
    const policy = owner === 'a' ? 'alpha' : 'beta';
    await expect(scene(owner)).toBeVisible();
    await expect(scene(owner)).toHaveAttribute('aria-description', 'Selected ' + request);
    await expect(scene(owner)).toHaveCSS('display', display);
    for (const [suffix, count] of [['first', firstCount], ['second', 0]]) {
      const name = owner + '-' + suffix, text = q(request, policy, delta, amount, count, source, revision);
      await expect(quote(name)).toHaveText(text);
      const width = 20 + delta + amount + count + source;
      await expect(page.getByTestId(name)).toHaveCSS('width', width + 'px');
      await expect(page.getByTestId(name + '-geometry')).toHaveText(width + 'px|rgb(10, 20, 30)');
      current.set(name, text);
    }
  };
  const notify = async () => {
    const before = (await log(page)).filter(entry => entry.startsWith('suspended notify ')).length;
    await click('Notify');
    expect((await log(page)).filter(entry => entry.startsWith('suspended notify ')).slice(before).sort())
      .toEqual([...current].map(([name, text]) => 'suspended notify ' + name + ' ' + text + '|probe').sort());
  };
  const inspect = async owner => {
    const before = await log(page), markup = await page.locator('#app').innerHTML();
    expect(await inspectedLabels(page, `[data-testid="suspended-${owner}"]`, 'suspended/')).toEqual([
      'suspended/' + owner + '-first=' + current.get(owner + '-first'),
      'suspended/' + owner + '-second=' + current.get(owner + '-second')
    ]);
    expect(await log(page)).toEqual(before); expect(await page.locator('#app').innerHTML()).toBe(markup);
  };
  const lifecycle = () => log(page).then(entries => entries.filter(entry => /suspended (observe|unobserve|insert|remove|layout|unlayout) /.test(entry)));
  const handles = [];
  try {
    await expect(page.getByRole('button', {name: 'Mount a', exact: true})).toBeEnabled();
    await audit(2, 0, 0, 0);
    await interaction(['suspense-hook-custom', 'suspense-hook-create-context', 'suspense-hook-context',
      'suspense-hook-effect', 'suspense-hook-insertion', 'suspense-hook-memo', 'suspense-hook-store',
      'suspense-hook-attributes'], async () => {
      await click('Mount a'); await click('Mount b');
      await expect(page.getByRole('status', {name: 'Loading a', exact: true})).toHaveText('Loading a');
      await expect(page.getByRole('status', {name: 'Loading b', exact: true})).toHaveText('Loading b');
      await expect(sheets).toHaveCount(0); await audit(2, 2, 2, 0);
      expect(await lifecycle()).toEqual([]);
      await click('Publish source'); await notify();
      expect(await lifecycle()).toEqual([]);
      await click('Resolve PEER'); await view('b', 'PEER', 5, 10, 0, 2, 1);
      await expect(page.getByTestId('fallback-b')).toHaveCount(0);
      await expect(page.getByTestId('fallback-a')).toBeVisible();
      await audit(2, 1, 1, 2); await expect(sheets).toHaveCount(2); await notify();
      await click('Resolve FIRST'); await view('a', 'FIRST', 2, 1, 0, 2, 1);
      await expect(page.getByTestId('fallback-a')).toHaveCount(0);
      await audit(2, 0, 0, 4); await expect(sheets).toHaveCount(4);
      await inspect('a'); await inspect('b'); await notify();
    });
    const retained = await scene('a').elementHandle(), peer = await scene('b').elementHandle(); handles.push(retained, peer);
    await interaction(['suspense-hook-custom', 'suspense-hook-create-context', 'suspense-hook-context',
      'suspense-hook-callback', 'suspense-hook-debug', 'suspense-hook-effect', 'suspense-hook-insertion',
      'suspense-hook-memo', 'suspense-hook-reducer', 'suspense-hook-attributes',
      'suspense-hook-submit', 'suspense-hook-mouse'], async () => {
      await click('Increment a-first'); await view('a', 'FIRST', 2, 1, 1, 2, 1);
      await input('a').fill('2');
      const committed = await lifecycle(), subscriptions = await audit(2, 0, 0, 4);
      await expect(page.locator('style[data-insertion-owner="suspended-a-first"]')).toHaveCount(1);
      const sheet = await page.locator('style[data-insertion-owner="suspended-a-first"]').elementHandle(); handles.push(sheet);
      await click('Transition old');
      await expect(scope('a')).toHaveAttribute('aria-busy', 'true');
      await view('a', 'FIRST', 2, 1, 1, 2, 1);
      await expect(page.getByTestId('fallback-a')).toHaveCount(0);
      expect(await lifecycle()).toEqual(committed); expect(await audit(2, 1, 1, 4)).toEqual(subscriptions);
      expect(await sheet.evaluate(node => node.isConnected)).toBe(true);
      await notify(); await inspect('a');
      await click('Increment a-first'); await view('a', 'FIRST', 2, 1, 2, 2, 1);
      await input('a').fill('3'); await click('Select request'); await input('a').fill('4');
      expect(page.url()).toBe(url);
      await view('a', 'FIRST', 2, 1, 2, 2, 1); await notify(); await inspect('a');
      await audit(2, 1, 2, 4);
      await click('Resolve SUPERSEDED'); await expect.poll(() => log(page)).toContain('snapshot ignored a SUPERSEDED');
      await view('a', 'FIRST', 2, 1, 2, 2, 1); await notify(); await inspect('a');
      await click('Resolve REPLACEMENT'); await view('a', 'REPLACEMENT', 6, 3, 2, 2, 1);
      await expect(scope('a')).toHaveAttribute('aria-busy', 'false'); await expect(input('a')).toHaveValue('4');
      expect(await retained.evaluate(node => node === document.querySelector('[data-testid="suspended-a"]'))).toBe(true);
      expect((await lifecycle()).some(entry => entry.includes('SUPERSEDED/'))).toBe(false);
      expect(await sheet.evaluate(node => node.isConnected)).toBe(false);
      await inspect('a'); await notify(); await audit(2, 0, 0, 4);
      expect((await log(page)).filter(entry => entry.startsWith('suspended command '))).toEqual([
        'suspended command FIRST|alpha:2|1', 'suspended command PEER|beta:5|10',
        'suspended command SUPERSEDED|alpha:4|2', 'suspended command REPLACEMENT|alpha:6|3'
      ]);
    });
    await interaction(['suspense-hook-style', 'suspense-hook-attributes', 'suspense-hook-effect',
      'suspense-hook-callback', 'suspense-hook-memo', 'suspense-hook-store'], async () => {
      await click('Hide urgently'); await expect(page.getByTestId('fallback-a')).toBeVisible();
      await expect(scene('a')).toBeHidden();
      expect(await retained.evaluate(node => node.style.display)).toBe('none');
      expect(await log(page)).toContain('suspended unlayout a-first ' + current.get('a-first'));
      await click('Change display'); await click('Publish source');
      await view('b', 'PEER', 5, 10, 0, 3, 2);
      await expect(quote('a-first')).toHaveText(current.get('a-first'));
      expect(await retained.evaluate(node => getComputedStyle(node).display)).toBe('none');
      await notify(); await audit(2, 1, 1, 4);
      expect((await lifecycle()).some(entry => entry.includes('UPDATED/'))).toBe(false);
      await click('Resolve UPDATED'); await view('a', 'UPDATED', 7, 4, 2, 3, 2, 'grid');
      await expect(page.getByTestId('fallback-a')).toHaveCount(0);
      expect(await retained.evaluate(node => node === document.querySelector('[data-testid="suspended-a"]'))).toBe(true);
      expect(await retained.evaluate(node => node.style.display)).toBe('grid');
      await inspect('a'); await notify(); await expect(sheets).toHaveCount(4); await audit(2, 0, 0, 4);
    });
    await interaction(['suspense-hook-custom', 'suspense-hook-effect', 'suspense-hook-insertion',
      'suspense-hook-memo', 'suspense-hook-store'], async () => {
      await click('Select removal'); await expect(scope('a')).toHaveAttribute('aria-busy', 'true');
      await view('a', 'UPDATED', 7, 4, 2, 3, 2, 'grid');
      await click('Remove alpha'); await expect(scope('a')).toHaveCount(0);
      current.delete('a-first'); current.delete('a-second');
      await audit(1, 0, 1, 2); await expect(sheets).toHaveCount(2); await notify();
      expect(await retained.evaluate(node => node.isConnected)).toBe(false);
      await click('Restore alpha'); await expect(page.getByRole('button', {name: 'Mount a', exact: true})).toBeEnabled();
      await click('Mount fresh'); await expect(page.getByTestId('fallback-a')).toBeVisible();
      await click('Resolve REMOVED'); await expect.poll(() => log(page)).toContain('snapshot ignored a REMOVED');
      await audit(2, 1, 1, 2); await expect(sheets).toHaveCount(2); await notify();
      expect((await lifecycle()).some(entry => entry.includes('REMOVED/'))).toBe(false);
      await click('Resolve FRESH'); await view('a', 'FRESH', 4, 1, 0, 3, 2);
      await audit(2, 0, 0, 4); await notify();
      expect(await peer.evaluate(node => node === document.querySelector('[data-testid="suspended-b"]'))).toBe(true);
    });
    expect(reports).toEqual([]);
    await interaction(['suspense-hook-error', 'suspense-hook-custom', 'suspense-hook-context',
      'suspense-hook-debug', 'suspense-hook-effect', 'suspense-hook-insertion', 'suspense-hook-store'], async () => {
      await click('Select failure'); await expect(page.getByTestId('fallback-a')).toBeVisible();
      expect(reports).toEqual([]);
      await click('Reject FAILED'); await expect(page.getByRole('alert')).toHaveText('rejected FAILED');
      await expect(scene('a')).toHaveCount(0); await expect(page.getByTestId('fallback-a')).toHaveCount(0);
      current.delete('a-first'); current.delete('a-second');
      await audit(2, 0, 0, 2); await expect(sheets).toHaveCount(2); await notify();
      expect(reports.length).toBeGreaterThan(0);
      expect(reports.every(report => report.startsWith('console: ') && report.includes('rejected FAILED'))).toBe(true);
      await click('Reset alpha'); await expect(page.getByRole('alert')).toHaveCount(0);
      await expect(page.getByTestId('fallback-a')).toBeVisible(); await audit(2, 1, 1, 2);
      await click('Resolve RECOVER'); await view('a', 'RECOVER', 9, 1, 0, 3, 2);
      await inspect('a'); await notify(); await audit(2, 0, 0, 4);
      expect(await peer.evaluate(node => node.isConnected)).toBe(true);
    });
    await click('Close all'); await expect(sheets).toHaveCount(0); current.clear();
    await audit(0, 0, 0, 0); await notify();
    const entries = await log(page);
    expect(entries.filter(entry => entry.startsWith('suspended command '))).toHaveLength(9);
    expect(entries.filter(entry => entry.startsWith('snapshot start '))).toHaveLength(9);
    expect(entries.filter(entry => entry.startsWith('snapshot ignored '))).toEqual([
      'snapshot ignored a SUPERSEDED', 'snapshot ignored a REMOVED'
    ]);
    expect(reports.every(report => report.startsWith('console: ') && report.includes('rejected FAILED'))).toBe(true);
  } finally { for (const handle of handles) await handle.dispose(); }
});
