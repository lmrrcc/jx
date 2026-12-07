import {test, expect, log, interaction} from './bench.js';
import {attachDevTools, inspectedLabels} from './devtools.js';

test('combined-optimistic-hooks: distinct actions rebase on current authority, converge once and dispose rejected projections', async ({page, open}) => {
  await attachDevTools(page);
  const reports = await open('combined-optimistic-hooks', {expectErrors: true});
  const url = page.url();
  const click = name => page.getByRole('button', {name, exact: true}).click();
  const field = name => page.getByTestId('optimistic-' + name);
  const item = (name, kind) => page.getByTestId('optimistic-' + name + '-' + kind);
  const command = (name, label) => field(name).getByRole('button', {name: label, exact: true}).click();
  const edit = (name, value) => field(name).getByRole('textbox').fill(value);
  const submit = async (name, request) => {
    await field(name).getByRole('combobox').selectOption(request);
    await command(name, 'Queue ' + request);
    expect(page.url()).toBe(url);
  };
  const sheets = page.locator('style[data-insertion-owner^="optimistic-"]');
  const diagnostic = (base, total, pending, rows) => `${base}=>${total}|${pending}|${rows}`;
  const view = async (name, base, total, rows, pending, target = 'base', phase = 'confirmed') => {
    await expect(item(name, 'projection')).toHaveText(total + '|' + rows);
    await expect(item(name, 'diagnostic')).toHaveText(diagnostic(base, total, pending, rows));
    await expect(field(name)).toHaveAttribute('aria-busy', String(pending));
    await expect(field(name)).toHaveAttribute('aria-description', 'Projection ' + total);
    await expect(field(name).getByRole('textbox')).toBeEditable();
    await expect(item(name, 'row-' + target)).toHaveCSS('width', (20 + total) + 'px');
    if (target !== 'base') await expect(item(name, 'row-' + target)).toHaveAttribute('data-phase', phase);
    await expect(item(name, 'geometry')).toHaveText(`${target}|${phase}|${20 + total}px|rgb(10, 20, 30)`);
    await expect(item(name, 'style')).toHaveCSS('margin-left', total + 'px');
    await expect(item(name, 'style')).toHaveCSS('padding-left', (pending ? 7 : 0) + 'px');
    expect(await item(name, 'style').evaluate(node => node.style.paddingLeft)).toBe(pending ? '7px' : '');
    const exported = field(name).getByRole('button', {name: 'Export projection', exact: true});
    if (pending || total > 55) await expect(exported).toBeDisabled();
    else await expect(exported).toBeEnabled();
  };
  const audit = async (owners, consumers, transports) => {
    await click('Audit');
    const value = await page.getByTestId('optimistic-audit').textContent();
    expect(value).toMatch(new RegExp(`^owners=${owners};consumers=${consumers};transports=${transports}; source 0/${owners * 2} opened `));
    const counts = value.match(/ opened (\d+)\/(\d+) closed (\d+)\/(\d+)$/);
    expect(counts).not.toBeNull();
    expect(Number(counts[1]) - Number(counts[3])).toBe(0);
    expect(Number(counts[2]) - Number(counts[4])).toBe(owners * 2);
    return counts.slice(1).map(Number);
  };
  const inspect = async (owner, first, second) => {
    const before = await log(page), markup = await page.locator('#app').innerHTML();
    expect(await inspectedLabels(page, `[data-testid="optimistic-owner-${owner}"]`, 'optimistic/')).toEqual([
      `optimistic/${owner}-first=${first}`, `optimistic/${owner}-second=${second}`
    ]);
    expect(await log(page)).toEqual(before);
    expect(await page.locator('#app').innerHTML()).toBe(markup);
  };
  const notify = async expected => {
    const before = (await log(page)).filter(entry => /optimistic (notify|status) /.test(entry)).length;
    await click('Notify');
    expect((await log(page)).filter(entry => /optimistic (notify|status) /.test(entry)).slice(before).sort())
      .toEqual(expected.flatMap(([name, value]) => ['notify', 'status'].map(kind => `optimistic ${kind} ${name} ${value}|probe`)).sort());
  };
  const exported = async (name, value, disabled = false) => {
    const before = (await log(page)).filter(entry => entry.startsWith('optimistic export ')).length;
    await field(name).getByRole('button', {name: 'Export projection', exact: true}).click({force: disabled});
    expect((await log(page)).filter(entry => entry.startsWith('optimistic export ')).slice(before))
      .toEqual(disabled ? [] : ['optimistic export ' + name + ' ' + value]);
  };
  const lifecycle = () => log(page).then(entries => entries.filter(entry => /optimistic (observe|unobserve|insert|remove|measure|unmeasure) /.test(entry)));
  const current = [ ['a-first', diagnostic(13, 13, false, '')], ['a-second', diagnostic(40, 40, false, '')],
    ['b-first', diagnostic(103, 103, false, '')], ['b-second', diagnostic(130, 130, false, '')] ];
  await expect(field('a-first').getByRole('button', {name: 'Queue FIRST', exact: true})).toBeEnabled();
  await audit(4, 0, 0);
  await expect(sheets).toHaveCount(4);
  const original = await field('a-first').elementHandle(), peer = await field('b-second').elementHandle();
  const firstSheet = await page.locator('style[data-insertion-owner="optimistic-a-first"]').elementHandle();
  const handles = [original, peer, firstSheet];
  try {
    await interaction(['optimistic-hook-custom', 'optimistic-hook-create-context', 'optimistic-hook-context',
      'optimistic-hook-callback', 'optimistic-hook-debug', 'optimistic-hook-effect', 'optimistic-hook-event',
      'optimistic-hook-insertion', 'optimistic-hook-layout', 'optimistic-hook-memo', 'optimistic-hook-reducer',
      'optimistic-hook-state', 'optimistic-hook-attributes', 'optimistic-hook-submit', 'optimistic-hook-mouse',
      'optimistic-hook-style'], async () => {
      await view('a-first', 13, 13, '', false);
      await view('a-second', 40, 40, '', false);
      await view('b-second', 130, 130, '', false);
      await notify(current); await inspect('a', current[0][1], current[1][1]);
      await exported('a-first', '13|');
      await submit('a-first', 'FIRST');
      await view('a-first', 13, 16, 'FIRST:3', true, 'FIRST', 'provisional');
      const firstRow = await item('a-first', 'row-FIRST').elementHandle(); handles.push(firstRow);
      expect(await firstSheet.evaluate(node => node.isConnected)).toBe(false);
      await edit('a-first', '2'); await click('Change policy');
      await view('a-first', 23, 26, 'FIRST:3', true, 'FIRST', 'provisional');
      await submit('a-first', 'SECOND');
      await command('a-first', 'Confirm base'); await command('a-first', 'Reduce base');
      await view('a-first', 31, 40, 'FIRST:3,SECOND:6', true, 'SECOND', 'provisional');
      const resources = await audit(4, 2, 2), events = await lifecycle();
      await edit('a-first', '3');
      expect(await lifecycle()).toEqual(events); expect(await audit(4, 2, 2)).toEqual(resources);
      await expect(item('a-first', 'draft')).toHaveText('3:5:6');
      await submit('b-second', 'PEER');
      await view('b-second', 130, 145, 'PEER:15', true, 'PEER', 'provisional');
      await view('a-second', 50, 50, '', false);
      current[0] = ['a-first', diagnostic(31, 40, true, 'FIRST:3,SECOND:6')];
      current[1] = ['a-second', diagnostic(50, 50, false, '')];
      current[3] = ['b-second', diagnostic(130, 145, true, 'PEER:15')];
      await notify(current); await inspect('a', current[0][1], current[1][1]);
      await inspect('a', current[0][1], current[1][1]);
      await exported('a-first', '', true);
      expect((await log(page)).filter(entry => entry.startsWith('optimistic submit '))).toEqual([
        'optimistic submit a-first FIRST/alpha:2|1', 'optimistic submit a-first SECOND/alpha:4|2',
        'optimistic submit b-second PEER/beta:5|10'
      ]);
      await click('Resolve SECOND'); await expect.poll(() => log(page)).toContain('optimistic confirmed a-first SECOND');
      await click('Resolve PEER'); await expect.poll(() => log(page)).toContain('optimistic confirmed b-second PEER');
      await audit(4, 1, 1);
      // Native urgent confirmations publish while overlapping action pending flags
      // remain entangled. Replay must omit the already-confirmed SECOND overlay.
      await view('a-first', 37, 40, 'SECOND:6,FIRST:3', true, 'FIRST', 'provisional');
      await view('b-second', 145, 145, 'PEER:15', true, 'PEER');
      current[0] = ['a-first', diagnostic(37, 40, true, 'SECOND:6,FIRST:3')];
      current[3] = ['b-second', diagnostic(145, 145, true, 'PEER:15')];
      await notify(current); await inspect('a', current[0][1], current[1][1]);
      await click('Resolve FIRST');
      await view('a-first', 40, 40, 'SECOND:6,FIRST:3', false, 'FIRST');
      await view('b-second', 145, 145, 'PEER:15', false, 'PEER');
      await expect(item('a-first', 'draft')).toHaveText('3:5:6');
      expect(await firstRow.evaluate(node => node === document.querySelector('[data-testid="optimistic-a-first-row-FIRST"]'))).toBe(true);
      expect(await original.evaluate(node => node === document.querySelector('[data-testid="optimistic-a-first"]'))).toBe(true);
      current[0] = ['a-first', diagnostic(40, 40, false, 'SECOND:6,FIRST:3')];
      current[3] = ['b-second', diagnostic(145, 145, false, 'PEER:15')];
      await notify(current); await inspect('a', current[0][1], current[1][1]);
      await exported('a-first', '40|SECOND:6,FIRST:3'); await audit(4, 0, 0);
    });

    await interaction(['optimistic-hook-custom', 'optimistic-hook-create-context', 'optimistic-hook-context',
      'optimistic-hook-callback', 'optimistic-hook-debug', 'optimistic-hook-effect', 'optimistic-hook-event',
      'optimistic-hook-insertion', 'optimistic-hook-layout', 'optimistic-hook-memo', 'optimistic-hook-state',
      'optimistic-hook-reducer', 'optimistic-hook-attributes', 'optimistic-hook-submit', 'optimistic-hook-style'], async () => {
      await edit('a-first', '4'); await submit('a-first', 'HANDLED'); await click('Advance base');
      await edit('a-first', '5');
      await view('a-first', 50, 58, 'SECOND:6,FIRST:3,HANDLED:8', true, 'HANDLED', 'provisional');
      const rejectedRow = await item('a-first', 'row-HANDLED').elementHandle();
      const rejectedSheet = await page.locator('style[data-insertion-owner="optimistic-a-first"]').elementHandle();
      handles.push(rejectedRow, rejectedSheet);
      current[0] = ['a-first', diagnostic(50, 58, true, 'SECOND:6,FIRST:3,HANDLED:8')];
      current[1] = ['a-second', diagnostic(60, 60, false, '')];
      await notify(current); await inspect('a', current[0][1], current[1][1]);
      await click('Reject HANDLED');
      await view('a-first', 50, 50, 'SECOND:6,FIRST:3', false, 'FIRST');
      await expect(item('a-first', 'failure')).toHaveText('optimistic rejection HANDLED');
      await expect(item('a-first', 'draft')).toHaveText('5:5:6');
      await expect(item('a-first', 'row-HANDLED')).toHaveCount(0);
      expect(await rejectedRow.evaluate(node => node.isConnected)).toBe(false);
      expect(await rejectedSheet.evaluate(node => node.isConnected)).toBe(false);
      expect(await original.evaluate(node => node.isConnected)).toBe(true);
      expect(await log(page)).toContain('optimistic unmeasure a-first HANDLED|provisional|78px|rgb(10, 20, 30)');
      expect(await log(page)).toContain('optimistic unobserve a-first ' + current[0][1]);
      current[0] = ['a-first', diagnostic(50, 50, false, 'SECOND:6,FIRST:3')];
      await notify(current); await inspect('a', current[0][1], current[1][1]);
      await exported('a-first', '50|SECOND:6,FIRST:3'); await audit(4, 0, 0);
      await expect(sheets).toHaveCount(4); expect(reports).toEqual([]);
    });

    await interaction(['optimistic-hook-custom', 'optimistic-hook-effect', 'optimistic-hook-event', 'optimistic-hook-insertion'], async () => {
      await submit('a-second', 'REMOVED'); await view('a-second', 60, 74, 'REMOVED:14', true, 'REMOVED', 'provisional');
      await click('Remove alpha'); await expect(page.getByTestId('optimistic-owner-a')).toHaveCount(0);
      await audit(2, 0, 1); await expect(sheets).toHaveCount(2);
      await expect.poll(() => log(page)).toContain('optimistic cancelled a-second REMOVED');
      expect(await original.evaluate(node => node.isConnected)).toBe(false);
      await click('Restore alpha'); await view('a-first', 33, 33, '', false);
      await submit('a-second', 'FRESH'); await edit('a-second', '11');
      await click('Resolve REMOVED'); await expect.poll(() => log(page)).toContain('optimistic ignored a-second REMOVED');
      await view('a-second', 60, 74, 'FRESH:14', true, 'FRESH', 'provisional');
      await audit(4, 1, 1); await click('Resolve FRESH');
      await view('a-second', 74, 74, 'FRESH:14', false, 'FRESH');
      await expect(item('a-second', 'draft')).toHaveText('11:20:10');
      current[0] = ['a-first', diagnostic(33, 33, false, '')]; current[1] = ['a-second', diagnostic(74, 74, false, 'FRESH:14')];
      await notify(current); await view('b-second', 145, 145, 'PEER:15', false, 'PEER');
      expect(await peer.evaluate(node => node.isConnected)).toBe(true);
    });

    await interaction(['optimistic-hook-error', 'optimistic-hook-context', 'optimistic-hook-debug',
      'optimistic-hook-effect', 'optimistic-hook-event', 'optimistic-hook-layout', 'optimistic-hook-insertion'], async () => {
      await submit('a-first', 'FAILED'); await view('a-first', 33, 38, 'FAILED:5', true, 'FAILED', 'provisional');
      await click('Reject FAILED');
      await expect(page.getByRole('alert')).toHaveText('failed alpha: optimistic rejection FAILED');
      await expect(page.getByTestId('optimistic-owner-a')).toHaveCount(0); await expect(sheets).toHaveCount(2);
      await audit(2, 0, 0); await notify(current.slice(2));
      expect(reports.length).toBeGreaterThan(0);
      expect(reports.every(report => report.startsWith('console: ') && report.includes('optimistic rejection FAILED'))).toBe(true);
      await click('Reset alpha'); await expect(page.getByRole('alert')).toHaveCount(0);
      await view('a-first', 33, 33, '', false); await view('a-second', 60, 60, '', false);
      await submit('a-first', 'RECOVER'); await edit('a-first', '6');
      await click('Resolve RECOVER'); await view('a-first', 38, 38, 'RECOVER:5', false, 'RECOVER');
      await expect(item('a-first', 'draft')).toHaveText('6:2:1');
      current[0] = ['a-first', diagnostic(38, 38, false, 'RECOVER:5')]; current[1] = ['a-second', diagnostic(60, 60, false, '')];
      await notify(current); await inspect('a', current[0][1], current[1][1]);
      await exported('a-first', '38|RECOVER:5'); await view('b-second', 145, 145, 'PEER:15', false, 'PEER');
      expect(await peer.evaluate(node => node.isConnected)).toBe(true);
    });
    await click('Close all'); await expect(sheets).toHaveCount(0); await audit(0, 0, 0);
    const before = await log(page); await click('Notify'); expect(await log(page)).toEqual(before);
    expect(before.filter(entry => entry.startsWith('optimistic task start '))).toHaveLength(8);
    expect(before.filter(entry => entry.startsWith('optimistic submit '))).toHaveLength(8);
    expect(before.filter(entry => entry.startsWith('optimistic ignored '))).toEqual(['optimistic ignored a-second REMOVED']);
    expect(before.filter(entry => entry.startsWith('optimistic confirmed '))).toHaveLength(5);
    expect(reports.every(report => report.startsWith('console: ') && report.includes('optimistic rejection FAILED'))).toBe(true);
  } finally { for (const handle of handles) await handle.dispose(); }
});
