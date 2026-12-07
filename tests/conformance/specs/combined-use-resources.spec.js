import {test, expect, log, interaction} from './bench.js';
import {attachDevTools, inspectedLabels} from './devtools.js';

test('combined-use-resources: selected immutable replies commit together with current retained owners and dispose obsolete work', async ({page, open}) => {
  await attachDevTools(page);
  const reports = await open('combined-use-resources', {expectErrors: true});
  const url = page.url(), click = name => page.getByRole('button', {name, exact: true}).click();
  const scene = owner => page.getByTestId('resource-scene-' + owner);
  const scope = owner => page.getByTestId('resource-scope-' + owner);
  const input = owner => page.getByRole('textbox', {name: owner + ' resource amount', exact: true});
  const quote = name => page.getByTestId(name + '-quote');
  const sheets = page.locator('style[data-insertion-owner^="resource-"]');
  const current = new Map(), handles = [];
  const lifecycle = () => log(page).then(entries => entries.filter(entry => /resource (observe|unobserve|insert|remove|layout|unlayout) /.test(entry)));
  const audit = async (owners, consumers, transports, calls) => {
    await click('Audit'); const value = await page.getByTestId('resource-audit').textContent();
    expect(value).toMatch(new RegExp(`^owners=${owners};consumers=${consumers};transports=${transports}; source ${calls}/${calls} opened `));
    const counts = value.match(/ opened (\d+)\/(\d+) closed (\d+)\/(\d+)$/);
    expect(counts).not.toBeNull();
    expect(Number(counts[1]) - Number(counts[3])).toBe(calls);
    expect(Number(counts[2]) - Number(counts[4])).toBe(calls);
    return counts.slice(1).map(Number);
  };
  const view = async (owner, request, delta, amount, firstState, firstReducer, secondState, source, revision, margin = true) => {
    await expect(scene(owner)).toBeVisible();
    const label = owner === 'a' ? 'alpha' : 'beta';
    for (const [slot, state, reducer, offset] of [['first', firstState, firstReducer, 0], ['second', secondState, 0, 5]]) {
      const name = owner + '-' + slot;
      const text = `${request}/${slot}/${label}:${delta}|${amount}|${state}|${reducer}|${source}@${revision}`;
      await expect(quote(name)).toHaveText(text);
      await expect(page.getByTestId(name)).toHaveAttribute('aria-description', request + '/' + slot + '/' + label);
      const width = 20 + delta + amount + offset + state + reducer + source;
      await expect(page.getByTestId(name)).toHaveCSS('width', width + 'px');
      await expect(page.getByTestId(name + '-geometry')).toHaveText(width + 'px|rgb(10, 20, 30)');
      await expect(page.getByTestId(name)).toHaveCSS('margin-left', (margin ? delta + (slot === 'second' ? 1 : 0) : 0) + 'px');
      await expect(page.getByTestId(name)).toHaveCSS('padding-left', (margin ? 7 : 9) + 'px');
      current.set(name, text);
    }
  };
  const notify = async () => {
    const before = (await log(page)).filter(entry => entry.startsWith('resource notify ')).length;
    await click('Notify');
    expect((await log(page)).filter(entry => entry.startsWith('resource notify ')).slice(before).sort())
      .toEqual([...current].map(([name, text]) => 'resource notify ' + name + ' ' + text + '|probe').sort());
  };
  const inspect = async owner => {
    const before = await log(page), markup = await page.locator('#app').innerHTML();
    expect(await inspectedLabels(page, `[data-testid="resource-scene-${owner}"]`, 'resource/')).toEqual([
      'resource/' + owner + '-first=' + current.get(owner + '-first'),
      'resource/' + owner + '-second=' + current.get(owner + '-second')
    ]);
    expect(await log(page)).toEqual(before); expect(await page.locator('#app').innerHTML()).toBe(markup);
  };
  try {
    await expect(page.getByRole('button', {name: 'Mount a', exact: true})).toBeEnabled();
    await audit(4, 0, 0, 0);
    await interaction(['use-suspense-readiness', 'use-resource-custom', 'use-resource-effect', 'use-resource-insertion',
      'use-resource-layout', 'use-resource-store', 'use-resource-attributes'], async () => {
      await click('Mount a'); await click('Mount b');
      await expect(page.getByTestId('resource-fallback-a')).toBeVisible();
      await expect(page.getByTestId('resource-fallback-b')).toBeVisible();
      await audit(4, 4, 4, 0); await expect(sheets).toHaveCount(0); expect(await lifecycle()).toEqual([]);
      await click('Publish source'); await notify();
      await click('Resolve PEER second'); await audit(4, 3, 3, 0); expect(await lifecycle()).toEqual([]);
      await click('Resolve PEER first'); await view('b', 'PEER', 5, 10, 0, 0, 0, 2, 1);
      await audit(4, 2, 2, 2); await expect(sheets).toHaveCount(2); await notify();
      await click('Resolve FIRST first'); await audit(4, 1, 1, 2);
      expect((await lifecycle()).some(entry => entry.includes('FIRST/'))).toBe(false);
      await expect(page.getByTestId('resource-fallback-a')).toBeVisible();
      await click('Publish source'); await view('b', 'PEER', 5, 10, 0, 0, 0, 3, 2);
      await notify(); await expect(sheets).toHaveCount(2);
      await click('Resolve FIRST second'); await view('a', 'FIRST', 2, 1, 0, 0, 0, 3, 2);
      await expect(page.getByTestId('resource-fallback-a')).toHaveCount(0);
      await expect(page.getByTestId('resource-fallback-b')).toHaveCount(0);
      await audit(4, 0, 0, 4); await expect(sheets).toHaveCount(4); await notify(); await inspect('a'); await inspect('b');
    });
    const retained = await scene('a').elementHandle(), peer = await scene('b').elementHandle(); handles.push(retained, peer);
    await interaction(['use-suspense-readiness', 'use-resource-custom', 'use-resource-callback', 'use-resource-debug', 'use-resource-effect',
      'use-resource-insertion', 'use-resource-layout', 'use-resource-memo', 'use-resource-reducer',
      'use-resource-state', 'use-resource-attributes', 'use-resource-submit', 'use-resource-mouse', 'use-resource-style'], async () => {
      await click('Increment a-first'); await click('Increment a-second');
      await view('a', 'FIRST', 2, 1, 1, 0, 1, 3, 2);
      await input('a').fill('2'); await click('Policy old');
      const before = await lifecycle(), subscriptions = await audit(4, 0, 0, 4);
      expect(await audit(4, 0, 0, 4)).toEqual(subscriptions); expect(await lifecycle()).toEqual(before);
      await expect(page.locator('style[data-insertion-owner="resource-a-first"]')).toHaveCount(1);
      const sheet = await page.locator('style[data-insertion-owner="resource-a-first"]').elementHandle(); handles.push(sheet);
      await click('Select old'); await expect(scope('a')).toHaveAttribute('aria-busy', 'true');
      await view('a', 'FIRST', 2, 1, 1, 0, 1, 3, 2);
      expect(await lifecycle()).toEqual(before); expect(await audit(4, 2, 2, 4)).toEqual(subscriptions);
      expect(await sheet.evaluate(node => node.isConnected)).toBe(true);
      await notify(); await inspect('a');
      await click('Increment a-first'); await click('Add a-first'); await click('Add a-first');
      await view('a', 'FIRST', 2, 1, 2, 6, 1, 3, 2); await notify(); await inspect('a');
      expect(await sheet.evaluate(node => node.isConnected)).toBe(false);
      await expect(page.locator('style[data-insertion-owner="resource-a-first"]')).toHaveCount(1);
      const selectedSheet = await page.locator('style[data-insertion-owner="resource-a-first"]').elementHandle(); handles.push(selectedSheet);
      await input('a').fill('3'); await click('Policy selected'); await click('Submit resource'); await input('a').fill('4');
      expect(page.url()).toBe(url); await audit(4, 2, 4, 4);
      await view('a', 'FIRST', 2, 1, 2, 6, 1, 3, 2);
      await click('Resolve OLD first'); await click('Resolve OLD second');
      await expect.poll(() => log(page)).toContain('resource ignored a-second OLD/second');
      await audit(4, 2, 2, 4); await view('a', 'FIRST', 2, 1, 2, 6, 1, 3, 2); await notify(); await inspect('a');
      const selectedBefore = await lifecycle();
      await click('Resolve SELECTED first'); await audit(4, 1, 1, 4);
      await view('a', 'FIRST', 2, 1, 2, 6, 1, 3, 2);
      expect(await lifecycle()).toEqual(selectedBefore); await notify(); await inspect('a');
      expect(await selectedSheet.evaluate(node => node.isConnected)).toBe(true);
      await click('Resolve SELECTED second'); await view('a', 'SELECTED', 6, 3, 2, 6, 1, 3, 2, false);
      expect(await selectedSheet.evaluate(node => node.isConnected)).toBe(false);
      await expect(scope('a')).toHaveAttribute('aria-busy', 'false'); await expect(input('a')).toHaveValue('4');
      expect(await retained.evaluate(node => node === document.querySelector('[data-testid="resource-scene-a"]'))).toBe(true);
      expect((await lifecycle()).some(entry => entry.includes('OLD/'))).toBe(false);
      await audit(4, 0, 0, 4); await expect(sheets).toHaveCount(4); await notify(); await inspect('a');
      expect((await log(page)).filter(entry => entry.startsWith('resource command '))).toEqual([
        'resource command FIRST|alpha:2|1', 'resource command PEER|beta:5|10',
        'resource command OLD|alpha:4|2', 'resource command SELECTED|alpha:6|3'
      ]);
      await click('Policy styled'); await click('Select styled');
      await view('a', 'SELECTED', 6, 3, 2, 6, 1, 3, 2, false);
      await click('Resolve AFTER_STYLE second'); await audit(4, 1, 1, 4);
      await view('a', 'SELECTED', 6, 3, 2, 6, 1, 3, 2, false);
      await click('Resolve AFTER_STYLE first'); await view('a', 'AFTER_STYLE', 7, 4, 2, 6, 1, 3, 2);
      await audit(4, 0, 0, 4); await notify(); await inspect('a');
    });
    await interaction(['use-resource-custom', 'use-resource-effect', 'use-resource-insertion',
      'use-resource-layout', 'use-resource-memo', 'use-resource-state', 'use-resource-store'], async () => {
      await click('Select removal'); await expect(scope('a')).toHaveAttribute('aria-busy', 'true');
      await click('Remove alpha'); await expect(scope('a')).toHaveCount(0);
      current.delete('a-first'); current.delete('a-second');
      await audit(2, 0, 2, 2); await expect(sheets).toHaveCount(2); await notify();
      expect(await retained.evaluate(node => node.isConnected)).toBe(false);
      await click('Restore alpha'); await expect(page.getByRole('button', {name: 'Mount a', exact: true})).toBeEnabled();
      await click('Mount fresh'); await audit(4, 2, 4, 2);
      await click('Resolve REMOVED first'); await click('Resolve REMOVED second');
      await expect.poll(() => log(page)).toContain('resource ignored a-second REMOVED/second');
      await audit(4, 2, 2, 2); await expect(sheets).toHaveCount(2);
      expect((await lifecycle()).some(entry => entry.includes('REMOVED/'))).toBe(false);
      await click('Resolve FRESH second'); await click('Resolve FRESH first');
      await view('a', 'FRESH', 2, 1, 0, 0, 0, 3, 2); await audit(4, 0, 0, 4); await notify();
      expect(await peer.evaluate(node => node === document.querySelector('[data-testid="resource-scene-b"]'))).toBe(true);
    });
    expect(reports).toEqual([]);
    await interaction(['use-suspense-readiness', 'use-resource-error', 'use-resource-debug', 'use-resource-effect', 'use-resource-insertion',
      'use-resource-layout', 'use-resource-state', 'use-resource-store'], async () => {
      await click('Policy selected'); await input('a').fill('5'); await click('Select failure'); await input('a').fill('6');
      await expect(page.getByTestId('resource-fallback-a')).toBeVisible(); expect(reports).toEqual([]);
      await click('Resolve FAILED second'); await audit(4, 1, 1, 4);
      expect((await lifecycle()).some(entry => entry.includes('FAILED/'))).toBe(false);
      await click('Reject FAILED first'); await expect(page.getByRole('alert')).toHaveText('rejected FAILED/first');
      await expect(scene('a')).toHaveCount(0); current.delete('a-first'); current.delete('a-second');
      await audit(4, 0, 0, 2); await expect(sheets).toHaveCount(2); await notify(); await inspect('b');
      await expect(input('a')).toHaveValue('6');
      expect(reports.length).toBeGreaterThan(0);
      expect(reports.every(report => report.startsWith('console: ') && report.includes('rejected FAILED/first'))).toBe(true);
      await click('Reset alpha'); await expect(page.getByRole('alert')).toHaveCount(0); await input('a').fill('7');
      await click('Resolve RECOVER first'); await audit(4, 1, 1, 2); await expect(sheets).toHaveCount(2);
      await click('Resolve RECOVER second'); await view('a', 'RECOVER', 6, 6, 0, 0, 0, 3, 2, false);
      await expect(input('a')).toHaveValue('7'); await audit(4, 0, 0, 4); await notify(); await inspect('a');
      expect(await peer.evaluate(node => node.isConnected)).toBe(true);
    });
    await click('Close all'); await expect(sheets).toHaveCount(0); current.clear(); await audit(0, 0, 0, 0); await notify();
    const entries = await log(page);
    expect(entries.filter(entry => entry.startsWith('resource command '))).toHaveLength(9);
    expect(entries.filter(entry => entry.startsWith('resource start '))).toHaveLength(18);
    expect(entries.filter(entry => entry.startsWith('resource ignored '))).toEqual([
      'resource ignored a-first OLD/first', 'resource ignored a-second OLD/second',
      'resource ignored a-first REMOVED/first', 'resource ignored a-second REMOVED/second'
    ]);
    expect(reports.every(report => report.startsWith('console: ') && report.includes('rejected FAILED/first'))).toBe(true);
  } finally { for (const handle of handles) await handle.dispose(); }
});
