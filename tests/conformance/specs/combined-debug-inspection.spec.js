import {test, expect, log, interaction} from './bench.js';
import {attachDevTools, inspectedLabels} from './devtools.js';

test('combined-debug-inspection: native inspection reads committed hook labels without changing their owners', async ({page, open}) => {
  await attachDevTools(page);
  const problems = await open('combined-debug-inspection', {expectErrors: true});
  expect(await page.evaluate(() => Error.stackTraceLimit === globalThis.__benchInitialStackLimit)).toBe(true);
  const click = name => page.getByRole('button', {name, exact: true}).click();
  const command = (owner, name) => page.getByTestId(owner).getByRole('button', {name, exact: true}).click();
  const sheets = page.locator('style[data-insertion-owner^="debug-"]');
  const geometry = async (owner, width) => {
    await expect(page.getByTestId(owner + '-geometry')).toHaveText(width + 'px');
    await expect(page.getByTestId(owner + '-geometry')).toHaveCSS('width', width + 'px');
  };
  const audit = async expected => {
    await click('Audit sources');
    await expect(page.getByTestId('debug-source-audit')).toHaveText(expected);
  };
  const resources = () => page.evaluate(() => ({
    operations: (globalThis.__benchLog || []).filter(entry => !entry.startsWith('format ')),
    markup: document.getElementById('app').innerHTML,
    sheets: [...document.querySelectorAll('style[data-insertion-owner^="debug-"]')].map(node => node.outerHTML),
    stackLimit: Error.stackTraceLimit
  }));
  const inspect = async (owner, expected) => {
    const before = await resources();
    const beforeAudit = await page.getByTestId('debug-source-audit').textContent();
    await page.evaluate(() => {
      globalThis.__debugInspectionSheets = [...document.querySelectorAll('style[data-insertion-owner^="debug-"]')];
    });
    expect(await inspectedLabels(page, `[data-testid="debug-${owner}"]`)).toEqual(expected);
    expect(await resources()).toEqual(before);
    expect(await page.evaluate(() => {
      const current = [...document.querySelectorAll('style[data-insertion-owner^="debug-"]')];
      return current.length === __debugInspectionSheets.length
        && current.every((node, index) => node === __debugInspectionSheets[index] && node.isConnected);
    })).toBe(true);
    await click('Audit sources');
    await expect(page.getByTestId('debug-source-audit')).toHaveText(beforeAudit);
  };
  const labels = (owner, states, policy, store, revision, scope, tag, source, receipt) =>
    states.flatMap(([value, count], index) => {
      const name = owner + (index === 0 ? '-first' : '-second');
      const width = 20 + value + count + store + policy;
      return Object.entries({state: value, reducer: count, memo: `${value}:${count}:${store}:${policy}`,
        callback: policy, scope, tag, store: `${store}:${revision}`, effect: source + ' live',
        event: receipt, rule: width, layout: width + 'px'})
        .map(([kind, current]) => `inspect/${name}/${kind}=${current}`);
    }).sort();
  const initialA = labels('a', [[1, 2], [10, 20]], 1, 1, 0, 'inner', 'tagged', 'primary', 'none');
  const initialB = labels('b', [[1, 2], [10, 20]], 3, 1, 0, 'default', 'default', 'primary', 'none');

  for (const [owner, width] of [['a-first', 25], ['a-second', 52], ['b-first', 27], ['b-second', 54]]) {
    await geometry(owner, width);
    await expect(page.getByTestId(owner + '-status')).toHaveText('primary live|none');
  }
  await expect(sheets).toHaveCount(4);
  expect((await log(page)).filter(entry => entry.startsWith('format '))).toEqual([]);
  await audit('primary 4/4 opened 8/8 closed 4/4; secondary 0/0 opened 0/0 closed 0/0');
  const callbackCommits = () => log(page).then(entries => entries.filter(entry => entry.startsWith('callback commit ')));
  const originalCallbacks = await callbackCommits();

  await interaction(['debug-custom', 'debug-context', 'debug-provider', 'debug-state', 'debug-reducer',
    'debug-memo', 'debug-callback', 'debug-effect', 'debug-event', 'debug-insertion', 'debug-layout', 'debug-store'], async () => {
    await inspect('a', initialA);
    await inspect('a', initialA);
    await inspect('b', initialB);
    expect((await log(page)).filter(entry => entry.startsWith('format '))).toHaveLength(66);
  });

  await interaction(['debug-state', 'debug-custom', 'debug-memo', 'debug-layout', 'debug-insertion'], async () => {
    await command('a-first', 'Advance state');
    await geometry('a-first', 26);
    await geometry('a-second', 52);
    await inspect('a', labels('a', [[2, 2], [10, 20]], 1, 1, 0, 'inner', 'tagged', 'primary', 'none'));
    expect(await callbackCommits()).toEqual(originalCallbacks);
    await inspect('b', initialB);
  });

  await interaction(['debug-reducer', 'debug-memo'], async () => {
    await command('a-first', 'Dispatch action');
    await geometry('a-first', 29);
    await expect(page.getByTestId('a-first-snapshot')).toHaveText('2:5:2:5:1:1');
    await inspect('a', labels('a', [[2, 5], [10, 20]], 1, 1, 0, 'inner', 'tagged', 'primary', 'none'));
    expect(await callbackCommits()).toEqual(originalCallbacks);
  });

  await interaction(['debug-callback', 'debug-insertion', 'debug-layout', 'debug-event'], async () => {
    await click('Change policy');
    await geometry('a-first', 30);
    await geometry('a-second', 53);
    await inspect('a', labels('a', [[2, 5], [10, 20]], 2, 1, 0, 'inner', 'tagged', 'primary', 'none'));
    expect(await callbackCommits()).toEqual([...originalCallbacks, 'callback commit a-first 2', 'callback commit a-second 2']);
    expect((await log(page)).filter(entry => entry.startsWith('invoke '))).toEqual([]);
    await command('a-first', 'Call callback');
    expect((await log(page)).filter(entry => entry.startsWith('invoke '))).toEqual(['invoke a-first 2']);
  });

  await interaction(['debug-context', 'debug-provider'], async () => {
    await click('Set null context');
    await expect(page.getByTestId('a-first-context')).toHaveText('null|tagged');
    await inspect('a', labels('a', [[2, 5], [10, 20]], 2, 1, 0, 'null', 'tagged', 'primary', 'none'));
    await inspect('b', initialB);
    await click('Change context');
    await expect(page.getByTestId('a-second-context')).toHaveText('changed|tagged');
    await inspect('a', labels('a', [[2, 5], [10, 20]], 2, 1, 0, 'changed', 'tagged', 'primary', 'none'));
  });

  await interaction(['debug-store', 'debug-memo'], async () => {
    await click('Publish primary');
    await geometry('a-first', 31);
    await geometry('a-second', 54);
    await geometry('b-first', 28);
    await geometry('b-second', 55);
    await inspect('a', labels('a', [[2, 5], [10, 20]], 2, 2, 1, 'changed', 'tagged', 'primary', 'none'));
    await inspect('b', labels('b', [[1, 2], [10, 20]], 3, 2, 1, 'default', 'default', 'primary', 'none'));
  });

  await interaction(['debug-effect', 'debug-store', 'debug-event'], async () => {
    await click('Switch source');
    await geometry('a-first', 39);
    await geometry('a-second', 62);
    await expect(page.getByTestId('a-first-status')).toHaveText('secondary live|none');
    await audit('primary 2/2 opened 8/8 closed 6/6; secondary 2/2 opened 2/2 closed 0/0');
    const selected = labels('a', [[2, 5], [10, 20]], 2, 10, 0, 'changed', 'tagged', 'secondary', 'none');
    await inspect('a', selected);
    await inspect('a', selected);
    await click('Notify primary');
    await expect(page.getByTestId('b-first-status')).toHaveText('primary live|3:notice');
    await inspect('a', selected);
    await inspect('b', labels('b', [[1, 2], [10, 20]], 3, 2, 1, 'default', 'default', 'primary', '3:notice'));
    await click('Notify secondary');
    await expect(page.getByTestId('a-first-status')).toHaveText('secondary live|2:notice');
    await inspect('a', labels('a', [[2, 5], [10, 20]], 2, 10, 0, 'changed', 'tagged', 'secondary', '2:notice'));
    expect((await log(page)).filter(entry => entry.startsWith('deliver ')).sort()).toEqual([
      'deliver a-first 2 notice', 'deliver a-second 2 notice', 'deliver b-first 3 notice', 'deliver b-second 3 notice'
    ]);
  });

  // A formatter failure is reported by the actual inspector; rendering and the
  // surrounding browser diagnostic configuration must remain usable.
  expect(problems).toEqual([]);
  await click('Fail formatter');
  const beforeFailure = await resources();
  const failure = await page.evaluate(() => __benchInspectHooks('[data-testid="debug-a"]'));
  expect(failure.type).toBe('error');
  expect(failure.errorType).toBe('user');
  await expect.poll(() => problems.length).toBe(2);
  expect(problems[0]).toMatch(/^console: Error rendering inspected element\./);
  expect(problems[1]).toContain('React DevTools encountered an error while trying to inspect hooks.');
  problems.length = 0;
  expect(await resources()).toEqual(beforeFailure);
  await click('Recover formatter');
  await inspect('a', labels('a', [[2, 5], [10, 20]], 2, 10, 0, 'changed', 'tagged', 'secondary', '2:notice'));

  await interaction(['debug-effect', 'debug-insertion', 'debug-layout', 'debug-custom'], async () => {
    await click('Close inspected owners');
    await expect(page.locator('article[data-testid^="debug-"]')).toHaveCount(0);
    await expect(sheets).toHaveCount(0);
    await audit('primary 0/0 opened 8/8 closed 8/8; secondary 0/0 opened 2/2 closed 2/2');
    const before = await log(page);
    await click('Notify primary');
    await click('Notify secondary');
    expect(await log(page)).toEqual(before);
  });
  expect(problems).toEqual([]);
});
