import {test, expect, log, interaction} from './bench.js';

test('combined-composed-hooks: independent custom-hook calls retain queued snapshots and transfer owned subscriptions', async ({page, open}) => {
  await open('combined-composed-hooks');
  const names = ['a-first', 'a-second', 'b-first', 'b-second'];
  const field = name => page.getByTestId(name);
  const input = name => field(name).getByRole('textbox');
  const value = (name, suffix) => page.getByTestId(name + '-' + suffix);
  const click = name => page.getByRole('button', {name, exact: true}).click();
  const queue = name => field(name).getByRole('button', {name: 'Queue two', exact: true}).click();
  const clear = () => page.evaluate(() => { globalThis.__benchLog = []; });
  const quote = async (name, expected) => expect(value(name, 'quote')).toHaveText(expected);
  const audit = async (primary, secondary) => {
    await click('Inspect hooks');
    await expect(page.getByTestId('composed-audit')).toHaveText(`primary ${primary}; secondary ${secondary}`);
  };
  const lifecycle = name => log(page).then(lines => lines.filter(line => line.includes(' ' + name + ' ')));
  const ids = {};
  for (const name of names) ids[name] = await input(name).getAttribute('id');
  await page.evaluate(keys => {
    globalThis.__composedNodes = Object.fromEntries(keys.map(key =>
      [key, document.querySelector(`[data-testid="${key}"] input`)]));
  }, names);

  await interaction(['composed-custom-strict', 'composed-custom-ref'], async () => {
    await audit('4/4 opened 8/8 closed 4/4', '0/0 opened 0/0 closed 0/0');
    const initial = await lifecycle('a-first');
    expect(initial.filter(line => line === 'passive setup a-first Editor|1|1|0|')).toHaveLength(2);
    expect(initial.filter(line => line === 'passive cleanup a-first Editor|1|1|0|')).toHaveLength(1);
    await clear();
    await click('Notify primary');
    for (const name of names) await expect(value(name, 'notices')).toHaveText('1');
    expect((await log(page)).filter(line => line.startsWith('notice '))).toHaveLength(4);
    await audit('4/4 opened 8/8 closed 4/4', '0/0 opened 0/0 closed 0/0');
  });

  await interaction(['composed-custom-state', 'composed-custom-reducer', 'composed-custom-callback',
    'composed-custom-memo', 'composed-custom-layout', 'composed-custom-passive', 'composed-custom-input',
    'composed-queue-state-reducer', 'composed-queue-state-callback', 'composed-queue-state-layout',
    'composed-queue-state-memo', 'composed-queue-reducer-effect', 'composed-custom-domref'], async () => {
    await input('a-first').fill('alpha');
    await input('a-second').fill('beta');
    await input('b-first').fill('gamma');
    await clear();
    await queue('a-first');
    await quote('a-first', 'Editor|1|1|2|alpha!!');
    await expect(input('a-first')).toHaveValue('alpha!!');
    await quote('a-second', 'Editor|1|1|0|beta');
    await quote('b-first', 'Sibling|3|1|0|gamma');
    await quote('b-second', 'Sibling|3|1|0|');
    await expect.poll(() => log(page)).toEqual([
      'queued a-first 0 alpha',
      'layout cleanup a-first Editor|1|1|0|alpha',
      'layout setup a-first Editor|1|1|2|alpha!! dom=alpha!!',
      'passive cleanup a-first Editor|1|1|0|alpha',
      'passive setup a-first Editor|1|1|2|alpha!!'
    ]);
    await clear();
    await queue('a-second');
    await quote('a-second', 'Editor|1|1|2|beta!!');
    await quote('a-first', 'Editor|1|1|2|alpha!!');
    expect((await log(page)).some(line => line.startsWith('callback '))).toBe(false);
    expect((await log(page)).some(line => line.includes(' a-first '))).toBe(false);
  });

  await interaction(['composed-custom-context', 'composed-custom-provider', 'composed-provider-context',
    'composed-provider-reducer', 'composed-provider-callback', 'composed-provider-memo',
    'composed-provider-layout', 'composed-provider-effect', 'composed-provider-state',
    'composed-context-layout', 'composed-context-memo'], async () => {
    await clear();
    await click('Change a policy');
    await quote('a-first', 'Editor|2|1|2|alpha!!');
    await quote('a-second', 'Editor|2|1|2|beta!!');
    await quote('b-first', 'Sibling|3|1|0|gamma');
    await expect.poll(() => lifecycle('a-first')).toEqual([
      'layout cleanup a-first Editor|1|1|2|alpha!!',
      'layout setup a-first Editor|2|1|2|alpha!! dom=alpha!!',
      'callback cleanup a-first 1', 'passive cleanup a-first Editor|1|1|2|alpha!!',
      'callback setup a-first 2', 'passive setup a-first Editor|2|1|2|alpha!!'
    ]);
    expect((await log(page)).some(line => line.includes(' b-'))).toBe(false);
    await queue('a-first');
    await quote('a-first', 'Editor|2|1|6|alpha!!!!');
    await expect(input('a-first')).toHaveValue('alpha!!!!');
    await quote('a-second', 'Editor|2|1|2|beta!!');
  });

  await interaction(['composed-custom-event', 'composed-event-reducer', 'composed-custom-memo',
    'composed-queue-state-memo'], async () => {
    await clear();
    await click('Notify primary');
    await expect(value('a-first', 'receipt')).toHaveText('Editor|2|1|6|alpha!!!!|notice=2');
    await expect(value('a-second', 'receipt')).toHaveText('Editor|2|1|2|beta!!|notice=2');
    await expect(value('b-first', 'receipt')).toHaveText('Sibling|3|1|0|gamma|notice=2');
    await expect.poll(async () => (await log(page)).sort()).toEqual([
      'notice a-first primary Editor|2|1|6|alpha!!!!', 'notice a-second primary Editor|2|1|2|beta!!',
      'notice b-first primary Sibling|3|1|0|gamma', 'notice b-second primary Sibling|3|1|0|'
    ]);
    await audit('4/4 opened 8/8 closed 4/4', '0/0 opened 0/0 closed 0/0');
  });

  await interaction('composed-custom-props', async () => {
    await click('Rename a');
    await quote('a-first', 'Renamed|2|1|6|alpha!!!!');
    await click('Notify primary');
    await expect(value('a-first', 'receipt')).toHaveText('Renamed|2|1|6|alpha!!!!|notice=3');
    await expect(value('a-second', 'receipt')).toHaveText('Renamed|2|1|2|beta!!|notice=3');
    await expect(value('b-first', 'receipt')).toHaveText('Sibling|3|1|0|gamma|notice=3');
    await audit('4/4 opened 8/8 closed 4/4', '0/0 opened 0/0 closed 0/0');
  });

  await interaction(['composed-custom-store', 'composed-callback-store', 'composed-reducer-store'], async () => {
    await click('Switch a source');
    await quote('a-first', 'Renamed|2|10|6|alpha!!!!');
    await audit('2/2 opened 8/8 closed 6/6', '2/2 opened 2/2 closed 0/0');
    await click('Publish primary');
    await quote('b-first', 'Sibling|3|2|0|gamma');
    await quote('a-first', 'Renamed|2|10|6|alpha!!!!');
    await clear();
    await click('Notify primary');
    await expect(value('b-first', 'notices')).toHaveText('4');
    await expect(value('a-first', 'notices')).toHaveText('3');
    expect((await log(page)).some(line => line.includes(' a-'))).toBe(false);
    await queue('a-first');
    await quote('a-first', 'Renamed|2|10|46|alpha!!!!!!');
    await click('Publish secondary');
    await quote('a-first', 'Renamed|2|11|46|alpha!!!!!!');
    await queue('a-first');
    await quote('a-first', 'Renamed|2|11|90|alpha!!!!!!!!');
    await click('Notify secondary');
    await expect(value('a-first', 'receipt')).toHaveText('Renamed|2|11|90|alpha!!!!!!!!|notice=4');
    await expect(value('a-second', 'receipt')).toHaveText('Renamed|2|11|2|beta!!|notice=4');
    await audit('2/2 opened 8/8 closed 6/6', '2/2 opened 2/2 closed 0/0');
  });

  await interaction(['composed-custom-id', 'composed-custom-list', 'composed-custom-key'], async () => {
    expect(new Set(Object.values(ids)).size).toBe(4);
    await click('Reverse owners');
    expect(await page.getByRole('listitem').evaluateAll(rows => rows.map(row => row.dataset.testid)))
      .toEqual(['hook-owner-b', 'hook-owner-a']);
    for (const name of names) await expect(input(name)).toHaveAttribute('id', ids[name]);
    expect(await page.evaluate(keys => keys.every(key => globalThis.__composedNodes[key]
      === document.querySelector(`[data-testid="${key}"] input`)), names)).toBe(true);
    await page.getByText('Renamed a-first', {exact: true}).click();
    await expect(input('a-first')).toBeFocused();
    await quote('a-first', 'Renamed|2|11|90|alpha!!!!!!!!');
    await quote('a-second', 'Renamed|2|11|2|beta!!');
    await quote('b-first', 'Sibling|3|2|0|gamma');
    await expect(value('a-first', 'notices')).toHaveText('4');
    await click('Replace a key');
    for (const name of ['a-first', 'a-second']) {
      await expect(input(name)).not.toHaveAttribute('id', ids[name]);
      await expect(input(name)).toHaveValue('');
      await expect(value(name, 'count')).toHaveText('0');
      await expect(value(name, 'notices')).toHaveText('0');
    }
    await quote('b-first', 'Sibling|3|2|0|gamma');
    await expect(value('b-first', 'notices')).toHaveText('4');
    await expect(input('b-first')).toHaveAttribute('id', ids['b-first']);
    await audit('2/2 opened 8/8 closed 6/6', '2/2 opened 6/6 closed 4/4');
  });

  await interaction(['composed-custom-conditional', 'composed-custom-domref'], async () => {
    await click('Notify secondary');
    await expect(value('a-first', 'notices')).toHaveText('1');
    await page.evaluate(() => {
      globalThis.__composedRemovingNode = document.querySelector('[data-testid="a-first"] input');
    });
    await clear();
    await click('Toggle a');
    await expect(page.getByTestId('hook-owner-a')).toHaveCount(0);
    await audit('2/2 opened 8/8 closed 6/6', '0/0 opened 6/6 closed 6/6');
    expect(await page.evaluate(() => globalThis.__composedRemovingNode.isConnected)).toBe(false);
    expect(await page.evaluate(() => globalThis.__composedNodes['b-first'].isConnected)).toBe(true);
    await expect.poll(() => lifecycle('a-first')).toEqual([
      'layout cleanup a-first Renamed|2|11|0|', 'callback cleanup a-first 22',
      'passive cleanup a-first Renamed|2|11|0|'
    ]);
    await clear();
    await click('Publish secondary');
    await click('Notify secondary');
    expect(await log(page)).toEqual([]);
    await click('Toggle a');
    await quote('a-first', 'Renamed|2|12|0|');
    await expect(value('a-first', 'notices')).toHaveText('0');
    await quote('b-first', 'Sibling|3|2|0|gamma');
    await audit('2/2 opened 8/8 closed 6/6', '2/2 opened 10/10 closed 8/8');
    await click('Notify secondary');
    await expect(value('a-first', 'receipt')).toHaveText('Renamed|2|12|0||notice=1');
    await expect(value('a-second', 'receipt')).toHaveText('Renamed|2|12|0||notice=1');
    await expect(value('b-first', 'notices')).toHaveText('4');
  });
});
