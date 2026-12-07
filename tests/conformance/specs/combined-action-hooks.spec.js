import {test, expect, log, interaction} from './bench.js';
import {attachDevTools, inspectedLabels} from './devtools.js';

test('combined-action-hooks: captured submissions accumulate ordered results while urgent owners retain drafts, validation and resources', async ({page, open}) => {
  await attachDevTools(page);
  const reports = await open('combined-action-hooks', {expectErrors: true});
  const click = name => page.getByRole('button', {name, exact: true}).click();
  const field = name => page.getByTestId('action-' + name);
  const item = (name, kind) => page.getByTestId('action-' + name + '-' + kind);
  const command = (name, action) => field(name).getByRole('button', {name: action, exact: true}).click();
  const edit = (name, value) => field(name).getByRole('textbox', {name: name + ' amount', exact: true}).fill(value);
  const text = (total, request, policy, amount, count, store, revision, valid = true) =>
    `${total}|${request}/${policy}|${amount}:${count}|${store}@${revision}|${valid ? 'valid' : 'invalid'}`;
  const initial = '0|initial|valid';
  const finalFirst = text(6, 'FIRST', 'alpha:2', 1, 2, 1, 0);
  const finalSecond = text(19, 'SECOND', 'alpha:4', 2, 5, 2, 1);
  const finalPeer = text(38, 'PEER', 'beta:5', 10, 20, 3, 2);
  const sheets = page.locator('style[data-insertion-owner^="action-"]');
  const operations = () => log(page).then(entries => entries.filter(entry => !entry.startsWith('action format ')));
  const view = async (name, receipt, pending, total, valid = true) => {
    await expect(item(name, 'result')).toHaveText(receipt);
    await expect(field(name)).toHaveAttribute('aria-busy', String(pending));
    const width = 20 + total + (valid ? 0 : 7);
    await expect(item(name, 'result')).toHaveAttribute('data-width', String(width));
    await expect(item(name, 'result')).toHaveCSS('width', width + 'px');
    await expect(item(name, 'result')).toHaveCSS('margin-left', (valid ? total : 0) + 'px');
    expect(await item(name, 'result').evaluate(node => node.style.marginLeft)).toBe(valid ? total + 'px' : '');
    await expect(item(name, 'geometry')).toHaveText(width + 'px|rgb(10, 20, 30)');
    const input = field(name).getByRole('textbox');
    await expect(input).toHaveAttribute('aria-invalid', String(!valid));
    await expect(input).toBeEditable();
    const exported = field(name).getByRole('button', {name: 'Export receipt', exact: true});
    if (pending || !valid) await expect(exported).toBeDisabled();
    else await expect(exported).toBeEnabled();
    if (valid) {
      await expect(input).not.toHaveAttribute('aria-describedby');
      await expect(item(name, 'error')).toHaveCount(0);
    } else {
      await expect(item(name, 'error')).toHaveText('Amount must be between 0 and 20');
      await expect(input).toHaveAttribute('aria-describedby', await item(name, 'error').getAttribute('id'));
    }
  };
  const audit = async (owners, consumers, transports) => {
    await click('Audit tasks');
    const value = await page.getByTestId('action-audit').textContent();
    expect(value).toMatch(new RegExp(`^owners=${owners};consumers=${consumers};transports=${transports}; source ${owners}/${owners * 2} opened `));
    const counts = value.match(/ opened (\d+)\/(\d+) closed (\d+)\/(\d+)$/);
    expect(counts).not.toBeNull();
    expect(Number(counts[1]) - Number(counts[3])).toBe(owners);
    expect(Number(counts[2]) - Number(counts[4])).toBe(owners * 2);
    return counts.slice(1).map(Number);
  };
  const inspect = async (owner, first, second) => {
    const before = await operations();
    const markup = await page.locator('#app').innerHTML();
    expect(await inspectedLabels(page, `[data-testid="action-owner-${owner}"]`, 'action/')).toEqual([
      `action/${owner}-first=${first}`, `action/${owner}-second=${second}`
    ]);
    expect(await operations()).toEqual(before);
    expect(await page.locator('#app').innerHTML()).toBe(markup);
  };
  const notify = async expected => {
    const before = (await log(page)).filter(entry => /action (notify|status) /.test(entry)).length;
    await click('Notify receipts');
    expect((await log(page)).filter(entry => /action (notify|status) /.test(entry)).slice(before).sort())
      .toEqual(expected.flatMap(([name, pending, receipt]) => ['notify', 'status']
        .map(kind => `action ${kind} ${name} ${pending}|${receipt}|probe`)).sort());
  };
  const exportReceipt = async (name, expected, disabled = false) => {
    const before = (await log(page)).filter(entry => entry.startsWith('action export ')).length;
    // Real native click on a disabled control must not dispatch its handler.
    await field(name).getByRole('button', {name: 'Export receipt', exact: true}).click({force: disabled});
    expect((await log(page)).filter(entry => entry.startsWith('action export ')).slice(before))
      .toEqual(disabled ? [] : [`action export ${name} ${expected}`]);
  };
  const bodyCalls = () => log(page).then(entries => entries.filter(entry => entry.startsWith('action begin ')));
  const currentAll = [ ['a-first', false, initial], ['a-second', false, initial],
    ['b-first', false, initial], ['b-second', false, initial] ];

  await expect(field('a-first').getByRole('button', {name: 'Queue FIRST', exact: true})).toBeEnabled();
  await audit(4, 0, 0);
  await expect(sheets).toHaveCount(4);
  const original = await item('a-first', 'result').elementHandle();
  const peer = await item('b-second', 'result').elementHandle();
  const firstSheet = await page.locator('style[data-insertion-owner="action-a-first"]').elementHandle();
  const originalId = await item('a-first', 'result').getAttribute('id');
  try {
    await interaction(['action-hook-custom', 'action-hook-create-context', 'action-hook-context',
      'action-hook-callback', 'action-hook-debug', 'action-hook-effect', 'action-hook-event',
      'action-hook-insertion', 'action-hook-layout', 'action-hook-memo', 'action-hook-reducer',
      'action-hook-state', 'action-hook-store', 'action-hook-attributes', 'action-hook-submit',
      'action-hook-mouse', 'action-hook-style'], async () => {
      await view('a-first', initial, false, 0);
      await view('a-second', initial, false, 0);
      await view('b-second', initial, false, 0);
      await inspect('a', 'false|' + initial, 'false|' + initial);
      await exportReceipt('a-first', initial);
      await notify(currentAll);
      await command('a-first', 'Queue FIRST');
      await expect.poll(bodyCalls).toEqual(['action begin a-first previous=0 FIRST/alpha:2|1:2|1@0']);
      await view('a-first', initial, true, 0);
      const observersPending = await audit(4, 1, 1);
      const committedBeforeEdits = (await operations()).filter(entry => /action (observe|unobserve|insert|remove|measure|unmeasure) /.test(entry));
      await edit('a-first', '2');
      await command('a-first', 'Dispatch draft');
      await click('Change alpha policy');
      await click('Publish source');
      await command('a-first', 'Queue SECOND');
      await edit('a-first', '3');
      await click('Publish source');
      await expect(item('a-first', 'draft')).toHaveText('3:5');
      await expect(item('a-first', 'current')).toHaveText('alpha:4|3@2');
      await expect(item('a-second', 'current')).toHaveText('alpha:4|3@2');
      await expect(item('b-second', 'current')).toHaveText('beta:5|3@2');
      await expect(item('a-second', 'draft')).toHaveText('10:20');
      expect(await bodyCalls()).toEqual(['action begin a-first previous=0 FIRST/alpha:2|1:2|1@0']);
      expect(await audit(4, 1, 1)).toEqual(observersPending);
      expect((await operations()).filter(entry => /action (observe|unobserve|insert|remove|measure|unmeasure) /.test(entry)))
        .toEqual(committedBeforeEdits);
      expect(await firstSheet.evaluate(node => node.isConnected)).toBe(true);
      await exportReceipt('a-first', initial, true);
      await view('a-second', initial, false, 0);
      await command('b-second', 'Queue PEER');
      await expect.poll(bodyCalls).toEqual([
        'action begin a-first previous=0 FIRST/alpha:2|1:2|1@0',
        'action begin b-second previous=0 PEER/beta:5|10:20|3@2'
      ]);
      await view('b-second', initial, true, 0);
      await audit(4, 2, 2);
      const pending = [['a-first', true, initial], ['a-second', false, initial],
        ['b-first', false, initial], ['b-second', true, initial]];
      await notify(pending);
      await inspect('a', 'true|' + initial, 'false|' + initial);
      await inspect('a', 'true|' + initial, 'false|' + initial);
      await click('Resolve PEER');
      await expect.poll(() => log(page)).toContain('action finish b-second ' + finalPeer);
      await audit(4, 1, 1);
      // Native React entangles these overlapping actions. A completed peer
      // transport and the first queue result are not yet committed receipts.
      await view('b-second', initial, true, 0);
      await notify(pending);
      await click('Resolve FIRST');
      await expect.poll(bodyCalls).toEqual([
        'action begin a-first previous=0 FIRST/alpha:2|1:2|1@0',
        'action begin b-second previous=0 PEER/beta:5|10:20|3@2',
        'action begin a-first previous=6 SECOND/alpha:4|2:5|2@1'
      ]);
      expect(await log(page)).toContain('action finish a-first ' + finalFirst);
      await view('a-first', initial, true, 0);
      await view('b-second', initial, true, 0);
      expect(await firstSheet.evaluate(node => node.isConnected)).toBe(true);
      await notify(pending);
      await inspect('a', 'true|' + initial, 'false|' + initial);
      await click('Resolve SECOND');
      await view('a-first', finalSecond, false, 19);
      await view('b-second', finalPeer, false, 38);
      await view('a-second', initial, false, 0);
      await expect(item('a-first', 'draft')).toHaveText('3:5');
      expect(await original.evaluate(node => node === document.querySelector('[data-testid="action-a-first-result"]'))).toBe(true);
      expect(await firstSheet.evaluate(node => node.isConnected)).toBe(false);
      await expect(sheets).toHaveCount(4);
      await audit(4, 0, 0);
      const entries = await log(page);
      expect(entries).toContain('action unobserve a-first true|' + initial);
      expect(entries).toContain('action observe a-first false|' + finalSecond);
      expect(entries).toContain('action measure a-first ' + finalSecond);
      expect(entries.some(entry => /action (observe|insert|measure) a-first /.test(entry) && entry.includes(finalFirst))).toBe(false);
      currentAll[0] = ['a-first', false, finalSecond];
      currentAll[3] = ['b-second', false, finalPeer];
      await notify(currentAll);
      await inspect('a', 'false|' + finalSecond, 'false|' + initial);
      await exportReceipt('a-first', finalSecond);
    });

    await interaction(['action-hook-attributes', 'action-hook-style', 'action-hook-submit',
      'action-hook-memo', 'action-hook-effect', 'action-hook-event', 'action-hook-insertion',
      'action-hook-layout', 'action-hook-debug'], async () => {
      await edit('a-first', '-1');
      await command('a-first', 'Queue INVALID');
      await view('a-first', finalSecond, true, 19);
      await view('b-second', finalPeer, false, 38);
      await click('Resolve INVALID');
      const invalid = text(19, 'INVALID', 'alpha:4', -1, 5, 3, 2, false);
      await view('a-first', invalid, false, 19, false);
      await exportReceipt('a-first', invalid, true);
      await exportReceipt('b-second', finalPeer);
      currentAll[0] = ['a-first', false, invalid];
      await notify(currentAll);
      await inspect('a', 'false|' + invalid, 'false|' + initial);
      await edit('a-first', '3');
      await command('a-first', 'Queue VALID');
      await view('a-first', invalid, true, 19, false);
      await click('Resolve VALID');
      const valid = text(34, 'VALID', 'alpha:4', 3, 5, 3, 2);
      await view('a-first', valid, false, 34);
      currentAll[0] = ['a-first', false, valid];
      await notify(currentAll);
      await exportReceipt('a-first', valid);
      expect(await original.evaluate(node => node.isConnected)).toBe(true);
      await audit(4, 0, 0);
    });

    await interaction(['action-hook-custom', 'action-hook-state', 'action-hook-reducer',
      'action-hook-store', 'action-hook-effect', 'action-hook-event', 'action-hook-insertion'], async () => {
      await command('a-second', 'Queue REMOVED');
      await command('a-second', 'Queue DISPOSED_QUEUED');
      await view('a-second', initial, true, 0);
      await click('Remove alpha');
      await expect(page.getByTestId('action-owner-a')).toHaveCount(0);
      await expect(sheets).toHaveCount(2);
      await audit(2, 0, 1);
      await expect.poll(() => log(page)).toContain('action ignored a-second DISPOSED_QUEUED');
      expect(await log(page)).toContain('action cancelled a-second REMOVED');
      expect(await original.evaluate(node => node.isConnected)).toBe(false);
      await click('Restore alpha');
      await view('a-first', initial, false, 0);
      await view('a-second', initial, false, 0);
      await expect(item('a-first', 'result')).not.toHaveAttribute('id', originalId);
      await expect(item('a-first', 'draft')).toHaveText('1:2');
      await command('a-second', 'Queue FRESH');
      await edit('a-second', '11');
      await click('Resolve REMOVED');
      await expect.poll(() => log(page)).toContain('queue task ignored a-second REMOVED');
      await view('a-second', initial, true, 0);
      await audit(4, 1, 1);
      await click('Resolve FRESH');
      const fresh = text(37, 'FRESH', 'alpha:4', 10, 20, 3, 2);
      await view('a-second', fresh, false, 37);
      await expect(item('a-second', 'draft')).toHaveText('11:20');
      await view('b-second', finalPeer, false, 38);
      expect(await peer.evaluate(node => node === document.querySelector('[data-testid="action-b-second-result"]'))).toBe(true);
      currentAll[0] = ['a-first', false, initial];
      currentAll[1] = ['a-second', false, fresh];
      await notify(currentAll);
      await audit(4, 0, 0);
    });

    expect(reports).toEqual([]);
    await interaction(['action-hook-error', 'action-hook-custom', 'action-hook-context',
      'action-hook-effect', 'action-hook-event', 'action-hook-insertion', 'action-hook-layout',
      'action-hook-state', 'action-hook-reducer', 'action-hook-debug'], async () => {
      await command('a-first', 'Queue FAILED');
      await command('a-first', 'Queue REJECTED_QUEUED');
      await view('a-first', initial, true, 0);
      await click('Reject FAILED');
      await expect(page.getByRole('alert')).toHaveText('failed alpha: queued rejection FAILED');
      await expect(page.getByTestId('action-owner-a')).toHaveCount(0);
      await expect(sheets).toHaveCount(2);
      await audit(2, 0, 0);
      expect((await bodyCalls()).some(entry => entry.includes('REJECTED_QUEUED'))).toBe(false);
      const successful = (await operations()).filter(entry => /action (finish|observe|insert|measure) /.test(entry));
      expect(successful.some(entry => entry.includes('FAILED/'))).toBe(false);
      await notify(currentAll.slice(2));
      expect(reports.length).toBeGreaterThan(0);
      expect(reports.every(report => report.startsWith('console: ') && report.includes('queued rejection FAILED'))).toBe(true);
      await click('Reset alpha');
      await expect(page.getByRole('alert')).toHaveCount(0);
      await view('a-first', initial, false, 0);
      await view('a-second', initial, false, 0);
      await inspect('a', 'false|' + initial, 'false|' + initial);
      await command('a-first', 'Queue RECOVER');
      await edit('a-first', '4');
      await command('a-first', 'Dispatch draft');
      await view('a-first', initial, true, 0);
      await click('Resolve RECOVER');
      const recovered = text(10, 'RECOVER', 'alpha:4', 1, 2, 3, 2);
      await view('a-first', recovered, false, 10);
      await expect(item('a-first', 'draft')).toHaveText('4:5');
      await expect(item('a-second', 'draft')).toHaveText('10:20');
      await view('b-second', finalPeer, false, 38);
      currentAll[0] = ['a-first', false, recovered];
      currentAll[1] = ['a-second', false, initial];
      await notify(currentAll);
      await inspect('a', 'false|' + recovered, 'false|' + initial);
      await exportReceipt('a-first', recovered);
      expect(await peer.evaluate(node => node.isConnected)).toBe(true);
      await audit(4, 0, 0);
    });

    await click('Close all');
    await expect(sheets).toHaveCount(0);
    await audit(0, 0, 0);
    const before = await operations();
    await click('Notify receipts');
    expect(await operations()).toEqual(before);
    const entries = await log(page);
    expect(entries.filter(entry => entry.startsWith('queue task start '))).toHaveLength(9);
    expect(entries.filter(entry => entry.startsWith('queue task ignored '))).toEqual(['queue task ignored a-second REMOVED']);
    expect(entries.filter(entry => entry.startsWith('action ignored '))).toEqual(['action ignored a-second DISPOSED_QUEUED']);
    expect((await bodyCalls()).some(entry => /DISPOSED_QUEUED|REJECTED_QUEUED/.test(entry))).toBe(false);
    expect(reports.every(report => report.startsWith('console: ') && report.includes('queued rejection FAILED'))).toBe(true);
  } finally {
    await original.dispose(); await peer.dispose(); await firstSheet.dispose();
  }
});
