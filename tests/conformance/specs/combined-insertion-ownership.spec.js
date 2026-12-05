import {test, expect, log, interaction} from './bench.js';

test('combined-insertion-ownership: committed rules precede layout and retain independent hook ownership', async ({page, open}) => {
  await open('combined-insertion-ownership');
  const names = ['a-first', 'a-second', 'b-first', 'b-second', 'c-first', 'c-second'];
  const siblings = names.filter(name => !name.startsWith('a-'));
  const oldColor = 'rgb(10, 20, 30)', newColor = 'rgb(40, 50, 60)';
  const input = name => page.getByTestId(name).getByRole('spinbutton');
  const click = name => page.getByRole('button', {name, exact: true}).click();
  const command = (name, label) => page.getByTestId(name).getByRole('button', {name: label, exact: true}).click();
  const clear = () => page.evaluate(() => { globalThis.__benchLog = []; });
  const sheets = page.locator('style[data-insertion-owner]');
  const lines = name => log(page).then(entries => entries.filter(line => line.includes(' ' + name + ' ')));
  const style = async (name, width, color = oldColor) => {
    await expect(page.getByTestId(name + '-width')).toHaveText(String(width));
    await expect(input(name)).toHaveAttribute('data-width', String(width));
    await expect(input(name)).toHaveCSS('width', width + 'px');
    await expect(input(name)).toHaveCSS('color', color);
  };
  const remember = () => page.evaluate(keys => {
    globalThis.__insertionNodes = Object.fromEntries(keys.filter(key =>
      document.querySelector(`[data-testid="${key}"] input`)).map(key => [key, {
        input: document.querySelector(`[data-testid="${key}"] input`),
        sheet: document.querySelector(`style[data-insertion-owner="${key}"]`)
      }]));
  }, names);
  const retained = async keys => expect(await page.evaluate(selected => selected.every(key => {
    const previous = globalThis.__insertionNodes[key];
    return previous.input === document.querySelector(`[data-testid="${key}"] input`)
      && previous.sheet === document.querySelector(`style[data-insertion-owner="${key}"]`)
      && previous.input.isConnected && previous.sheet.isConnected;
  }), keys)).toBe(true);
  const replaced = async name => expect(await page.evaluate(key => {
    const previous = globalThis.__insertionNodes[key];
    return !previous.sheet.isConnected
      && previous.sheet !== document.querySelector(`style[data-insertion-owner="${key}"]`)
      && previous.input === document.querySelector(`[data-testid="${key}"] input`);
  }, name)).toBe(true);
  const removed = async keys => expect(await page.evaluate(selected => selected.every(key => {
    const previous = globalThis.__insertionNodes[key];
    return !previous.sheet.isConnected && !previous.input.isConnected;
  }), keys)).toBe(true);
  const audit = async (primary, secondary) => {
    await click('Inspect stores');
    await expect(page.getByTestId('insertion-audit')).toHaveText(`primary ${primary}; secondary ${secondary}`);
  };
  const layoutAudit = async (primary, secondary) => {
    await click('Inspect layout');
    await expect(page.getByTestId('layout-audit')).toHaveText(`primary ${primary}; secondary ${secondary}`);
  };
  const committed = async (name, before, after, draft, color = oldColor, label = 'Editor') => {
    await style(name, after, color);
    const expectedLayout = `layout ${name} ${after} ${after}px|${color} draft=${draft}`;
    const expectedPassive = `passive ${name} ${after} ${after}px|${color}`;
    await expect.poll(() => lines(name)).toContain(expectedPassive);
    const entries = await lines(name);
    expect(entries.filter(line => line.startsWith('insert '))).toEqual([`insert ${name} ${after}`]);
    expect(entries.filter(line => line.startsWith('remove '))).toEqual([`remove ${name} ${before}`]);
    expect(entries.filter(line => line.startsWith(`layout ${name} `))).toEqual([expectedLayout]);
    expect(entries.filter(line => line.startsWith(`passive ${name} `))).toEqual([expectedPassive]);
    expect(entries.filter(line => line.startsWith('layout cleanup '))).toEqual([`layout cleanup ${name} ${before}`]);
    expect(entries.filter(line => line.startsWith('passive cleanup '))).toEqual([`passive cleanup ${name} ${before}`]);
    expect(entries).toContain(`diagnostic ${name} ${label} ${after}`);
    expect(entries.indexOf(`remove ${name} ${before}`)).toBeLessThan(entries.indexOf(`insert ${name} ${after}`));
    expect(entries.indexOf(`insert ${name} ${after}`)).toBeLessThan(entries.indexOf(expectedLayout));
    expect(entries.indexOf(expectedLayout)).toBeLessThan(entries.indexOf(expectedPassive));
    expect(entries.indexOf(`layout cleanup ${name} ${before}`)).toBeLessThan(entries.indexOf(expectedLayout));
    expect(entries.indexOf(`passive cleanup ${name} ${before}`)).toBeLessThan(entries.indexOf(expectedPassive));
    await replaced(name);
  };

  await interaction('insert-strict', async () => {
    await expect(sheets).toHaveCount(6);
    for (const name of names) {
      const width = name.startsWith('a-') ? 21 : 23;
      await style(name, width);
      await expect.poll(async () => (await lines(name)).filter(line =>
        line === `passive ${name} ${width} ${width}px|${oldColor}`).length).toBe(2);
      const entries = await lines(name);
      expect(entries.filter(line => line === `insert ${name} ${width}`)).toHaveLength(1);
      expect(entries.filter(line => line === `layout ${name} ${width} ${width}px|${oldColor} draft=0`)).toHaveLength(2);
      expect(entries.filter(line => line === `passive ${name} ${width} ${width}px|${oldColor}`)).toHaveLength(2);
      expect(entries.filter(line => line.startsWith('remove '))).toEqual([]);
    }
    await audit('6/6 opened 12/12 closed 6/6', '0/0 opened 0/0 closed 0/0');
    await layoutAudit('6 opened 12 closed 6', '0 opened 0 closed 0');
  });

  await interaction(['insert-state', 'insert-custom', 'insert-layout', 'insert-passive',
    'insert-attributes', 'insert-mouse', 'insert-ref', 'insert-domref', 'insert-state-passive',
    'insert-memo-layout', 'insert-callback-layout', 'insert-callback-memo'], async () => {
    await remember();
    await clear();
    await command('a-first', 'Queue state');
    await committed('a-first', 21, 23, '2');
    expect(await log(page)).toContain('queued state a-first 0');
    await retained(names.filter(name => name !== 'a-first'));
    await command('a-first', 'Inspect rule');
    expect(await log(page)).toContain(`handle a-first true 23px|${oldColor}`);
  });

  await interaction('insert-input', async () => {
    await remember(); await clear();
    await input('a-first').fill('5');
    await committed('a-first', 23, 26, '5');
    await expect(input('a-first')).toHaveValue('5');
    await retained(names.filter(name => name !== 'a-first'));
  });

  await interaction('insert-reducer', async () => {
    await remember(); await clear();
    await command('a-first', 'Queue reducer');
    await committed('a-first', 26, 28, '5');
    expect(await log(page)).toContain('queued reducer a-first 0');
    await expect(page.getByTestId('a-first-count')).toHaveText('2');
    await retained(names.filter(name => name !== 'a-first'));
  });

  await interaction(['insert-provider', 'insert-context', 'insert-callback', 'insert-effect-event'], async () => {
    await remember(); await clear();
    await click('Change a policy');
    await committed('a-first', 28, 29, '5', newColor);
    await committed('a-second', 21, 22, '0', newColor);
    await retained(siblings);
    expect((await log(page)).some(line => siblings.some(name => line.includes(' ' + name + ' ')))).toBe(false);
  });

  await interaction('insert-function-props', async () => {
    await remember(); await clear();
    await command('a-first', 'Queue reducer');
    await committed('a-first', 29, 33, '5', newColor);
    expect(await log(page)).toContain('queued reducer a-first 2');
    await expect(page.getByTestId('a-first-count')).toHaveText('6');
  });

  await interaction(['insert-props', 'insert-memo', 'insert-callback', 'insert-ref', 'insert-state-passive',
    'insert-memo-layout', 'insert-callback-layout', 'insert-callback-memo'], async () => {
    await remember(); await clear();
    await click('Change a bias');
    await committed('a-first', 33, 37, '5', newColor);
    await committed('a-second', 22, 26, '0', newColor);
    await retained(siblings);
    await remember(); await clear();
    await click('Rename a');
    await audit('6/6 opened 12/12 closed 6/6', '0/0 opened 0/0 closed 0/0');
    await retained(names);
    expect(await log(page)).toEqual([]);
    await command('a-first', 'Inspect rule');
    expect(await log(page)).toEqual([`handle a-first true 37px|${newColor}`]);
  });

  await interaction(['insert-callback-event', 'insert-layout-event'], async () => {
    await remember(); await clear();
    await click('Signal primary');
    expect((await log(page)).sort()).toEqual([
      `layout notice a-first Renamed 37 37px|${newColor}`,
      `layout notice a-second Renamed 26 26px|${newColor}`,
      ...siblings.map(name => `layout notice ${name} Sibling 23 23px|${oldColor}`)
    ].sort());
    await layoutAudit('6 opened 12 closed 6', '0 opened 0 closed 0');
    await retained(names);
  });

  await interaction(['insert-custom', 'insert-effect-event'], async () => {
    await remember(); await clear();
    await command('a-second', 'Queue state');
    await committed('a-second', 26, 28, '2', newColor, 'Renamed');
    await retained(names.filter(name => name !== 'a-second'));
    expect(await log(page)).toContain('queued state a-second 0');
  });

  await interaction(['insert-store', 'insert-passive', 'insert-callback-event', 'insert-layout-event'], async () => {
    await remember(); await clear();
    await click('Switch a source');
    await committed('a-first', 37, 55, '5', newColor, 'Renamed');
    await committed('a-second', 28, 46, '2', newColor, 'Renamed');
    await audit('4/4 opened 12/12 closed 8/8', '2/2 opened 2/2 closed 0/0');
    await remember(); await clear();
    await click('Publish primary');
    for (const name of siblings) await style(name, 26);
    await retained(['a-first', 'a-second']);
    expect((await log(page)).some(line => line.includes(' a-'))).toBe(false);
    await remember(); await clear();
    await click('Publish secondary');
    await committed('a-first', 55, 57, '5', newColor, 'Renamed');
    await committed('a-second', 46, 48, '2', newColor, 'Renamed');
    await retained(siblings);
    await clear(); await click('Notify primary'); await click('Notify secondary');
    expect((await log(page)).sort()).toEqual([
      `notice a-first secondary 57px|${newColor}`, `notice a-second secondary 48px|${newColor}`,
      ...siblings.map(name => `notice ${name} primary 26px|${oldColor}`)
    ].sort());
    await clear(); await click('Signal primary');
    expect((await log(page)).sort()).toEqual(siblings.map(name =>
      `layout notice ${name} Sibling 26 26px|${oldColor}`).sort());
    await clear(); await click('Signal secondary');
    expect((await log(page)).sort()).toEqual([
      `layout notice a-first Renamed 57 57px|${newColor}`,
      `layout notice a-second Renamed 48 48px|${newColor}`
    ].sort());
    await layoutAudit('4 opened 12 closed 8', '2 opened 2 closed 0');
  });

  await interaction(['insert-list', 'insert-key', 'insert-id'], async () => {
    await remember(); await clear();
    const ids = await Promise.all(names.map(name => input(name).getAttribute('id')));
    expect(new Set(ids).size).toBe(6);
    await click('Reverse styles');
    expect(await page.getByRole('listitem').evaluateAll(rows => rows.map(row => row.dataset.testid)))
      .toEqual(['style-owner-c', 'style-owner-b', 'style-owner-a']);
    await retained(names);
    expect(await log(page)).toEqual([]);
    await page.getByText('Renamed a-first', {exact: true}).click();
    await expect(input('a-first')).toBeFocused();
    await click('Toggle b');
    await removed(['b-first', 'b-second']);
    await retained(['a-first', 'a-second', 'c-first', 'c-second']);
    await expect(sheets).toHaveCount(4);
    await clear(); await click('Replace a key');
    await removed(['a-first', 'a-second']);
    for (const [index, name] of ['a-first', 'a-second'].entries()) {
      await expect(input(name)).not.toHaveAttribute('id', ids[index]);
      await expect(input(name)).toHaveValue('0');
      await expect(page.getByTestId(name + '-count')).toHaveText('0');
      await style(name, 46, newColor);
      expect((await lines(name)).filter(line => line === `insert ${name} 46`)).toHaveLength(1);
    }
    await retained(['c-first', 'c-second']);
    await expect(sheets).toHaveCount(4);
  });

  await interaction(['insert-conditional', 'insert-custom', 'insert-strict', 'insert-store', 'insert-passive',
    'insert-layout-event'], async () => {
    await remember(); await clear();
    await click('Toggle a');
    await removed(['a-first', 'a-second']);
    await retained(['c-first', 'c-second']);
    await expect(sheets).toHaveCount(2);
    await audit('2/2 opened 12/12 closed 10/10', '0/0 opened 6/6 closed 6/6');
    await clear(); await click('Publish secondary'); await click('Notify secondary');
    await click('Signal secondary');
    expect(await log(page)).toEqual([]);
    await click('Toggle a');
    for (const name of ['a-first', 'a-second']) {
      await style(name, 48, newColor);
      await expect(input(name)).toHaveValue('0');
    }
    await audit('2/2 opened 12/12 closed 10/10', '2/2 opened 10/10 closed 8/8');
    await remember(); await clear();
    await click('Clear owners');
    await expect(sheets).toHaveCount(0);
    await removed(['a-first', 'a-second', 'c-first', 'c-second']);
    await audit('0/0 opened 12/12 closed 12/12', '0/0 opened 10/10 closed 10/10');
    await layoutAudit('0 opened 12 closed 12', '0 opened 10 closed 10');
    await clear(); await click('Notify primary'); await click('Notify secondary');
    await click('Signal primary'); await click('Signal secondary');
    expect(await log(page)).toEqual([]);
  });
});
