import {test, expect, log, interaction} from './bench.js';
import {attachDevTools, inspectedLabels} from './devtools.js';

test('combined-async-snapshots: captured async inputs compose with current independent owners and disposed consumers cannot publish', async ({page, open}) => {
  await attachDevTools(page);
  await open('combined-async-snapshots');
  const click = name => page.getByRole('button', {name, exact: true}).click();
  const field = name => page.getByTestId('async-' + name);
  const command = (name, action) => field(name).getByRole('button', {name: action, exact: true}).click();
  const item = (name, kind) => page.getByTestId('async-' + name + '-' + kind);
  const sheets = page.locator('style[data-insertion-owner^="snapshot-"]');
  const captured = (name, value, count, policy, delta, store, revision) =>
    `${name}|${value}:${count}|${policy}:${delta}|${store}@${revision}|${policy}:${value}:${count}:${store}@${revision}`;
  const audit = async (owners, consumers, transports, subscriptions) => {
    await click('Audit tasks');
    await expect(page.getByTestId('async-audit')).toHaveText(
      `owners=${owners};consumers=${consumers};transports=${transports}; source ${subscriptions}`);
  };
  const live = '4/4 opened 8/8 closed 4/4';
  const remounted = '4/4 opened 12/12 closed 8/8';
  const geometry = async (name, width) => {
    await expect(item(name, 'geometry')).toHaveText(width + 'px');
    await expect(item(name, 'geometry')).toHaveCSS('width', width + 'px');
  };
  const values = async (name, value, count, store, revision, policy) => {
    await expect(item(name, 'value')).toHaveText(value + ':' + count);
    await expect(item(name, 'store')).toHaveText(store + '@' + revision);
    await expect(item(name, 'quote')).toHaveText(`${policy}:${value}:${count}:${store}@${revision}`);
  };
  const operations = () => log(page).then(entries => entries.filter(entry => !entry.startsWith('snapshot format ')));
  const inspect = async (owner, first, second) => {
    const before = await operations();
    const markup = await page.locator('#app').innerHTML();
    const beforeAudit = await page.getByTestId('async-audit').textContent();
    expect(await inspectedLabels(page, `[data-testid="async-owner-${owner}"]`, 'async/')).toEqual([
      `async/${owner}-first=${first}`, `async/${owner}-second=${second}`
    ]);
    expect(await operations()).toEqual(before);
    expect(await page.locator('#app').innerHTML()).toBe(markup);
    await click('Audit tasks');
    await expect(page.getByTestId('async-audit')).toHaveText(beforeAudit);
  };

  await expect(field('a-first').getByRole('button', {name: 'Start FIRST', exact: true})).toBeEnabled();
  await audit(4, 0, 0, live);
  await expect(sheets).toHaveCount(4);
  const firstNode = await item('a-first', 'geometry').elementHandle();
  const originalId = await item('a-first', 'geometry').getAttribute('id');
  const first = captured('a-first', 1, 2, 'alpha', 2, 1, 0);
  const second = captured('a-second', 10, 20, 'alpha', 2, 1, 0);
  const peer = captured('b-second', 10, 20, 'beta', 5, 1, 0);
  try {
    await interaction(['async-snapshot-custom', 'async-snapshot-provider', 'async-snapshot-context',
      'async-snapshot-state', 'async-snapshot-reducer', 'async-snapshot-memo', 'async-snapshot-callback',
      'async-snapshot-store', 'async-snapshot-event', 'async-snapshot-insertion', 'async-snapshot-layout',
      'async-snapshot-debug'], async () => {
      const derivations = (await log(page)).filter(entry => entry.startsWith('snapshot derive '));
      await command('a-first', 'Start FIRST');
      await command('a-second', 'Start SECOND');
      await command('b-second', 'Start PEER');
      await audit(4, 3, 3, live);
      await inspect('a', 'none', 'none');
      await inspect('b', 'none', 'none');
      expect((await log(page)).filter(entry => entry.startsWith('snapshot derive '))).toEqual(derivations);
      await command('a-first', 'Edit value');
      await command('a-first', 'Edit value');
      await command('a-first', 'Dispatch action');
      await command('b-second', 'Edit value');
      await click('Publish source');
      await click('Publish source');
      await click('Change alpha policy');
      await values('a-first', 3, 5, 3, 2, 'alpha');
      await values('a-second', 10, 20, 3, 2, 'alpha');
      await values('b-second', 11, 20, 3, 2, 'beta');
      await expect(item('a-first', 'policy')).toHaveText('alpha:4');
      await expect(item('b-second', 'policy')).toHaveText('beta:5');
      await geometry('a-first', 35);
      await geometry('a-second', 57);
      await geometry('b-second', 59);
      await expect(item('a-first', 'pending')).toHaveText('waiting FIRST');
      await expect(item('a-second', 'pending')).toHaveText('waiting SECOND');
      expect((await log(page)).filter(entry => entry.startsWith('snapshot publish '))).toEqual([]);
      await inspect('a', 'none', 'none');

      // Three distinct awaits finish in reverse order; each keeps its captured
      // policy/quote while its updates apply to the current hook and store.
      await click('Resolve PEER');
      await expect(item('b-second', 'receipt')).toHaveText(peer);
      await expect(item('b-second', 'notification')).toHaveText(peer + '|current=beta:5');
      await values('b-second', 16, 30, 4, 3, 'beta');
      await geometry('b-second', 75);
      await expect(item('a-second', 'receipt')).toHaveText('none');
      await click('Resolve SECOND');
      await expect(item('a-second', 'receipt')).toHaveText(second);
      await expect(item('a-second', 'notification')).toHaveText(second + '|current=alpha:4');
      await values('a-second', 12, 30, 5, 4, 'alpha');
      await geometry('a-second', 71);
      await expect(item('a-first', 'receipt')).toHaveText('none');
      await click('Resolve FIRST');
      await expect(item('a-first', 'receipt')).toHaveText(first);
      await expect(item('a-first', 'notification')).toHaveText(first + '|current=alpha:4');
      await values('a-first', 5, 6, 6, 5, 'alpha');
      await values('a-second', 12, 30, 6, 5, 'alpha');
      await values('b-second', 16, 30, 6, 5, 'beta');
      await values('b-first', 1, 2, 6, 5, 'beta');
      await geometry('a-first', 41);
      await geometry('a-second', 72);
      await geometry('b-second', 77);
      await audit(4, 0, 0, live);
      await inspect('a', first, second);
      await inspect('a', first, second);
      await inspect('b', 'none', peer);
      expect((await log(page)).filter(entry => entry.startsWith('snapshot publish ')).map(entry => entry.split(' ')[2]))
        .toEqual(['PEER', 'SECOND', 'FIRST']);
    });

    await interaction(['async-snapshot-callback', 'async-snapshot-provider', 'async-snapshot-context',
      'async-snapshot-memo', 'async-snapshot-event'], async () => {
      const updated = captured('a-first', 5, 6, 'alpha', 4, 6, 5);
      await command('a-first', 'Start UPDATED');
      await expect(item('a-first', 'pending')).toHaveText('waiting UPDATED');
      await click('Resolve UPDATED');
      await expect(item('a-first', 'receipt')).toHaveText(updated);
      await expect(item('a-first', 'notification')).toHaveText(updated + '|current=alpha:4');
      await values('a-first', 9, 11, 7, 6, 'alpha');
      await geometry('a-first', 51);
      await audit(4, 0, 0, live);
      await inspect('a', updated, second);
    });

    await interaction(['async-snapshot-custom', 'async-snapshot-state', 'async-snapshot-reducer',
      'async-snapshot-store', 'async-snapshot-insertion', 'async-snapshot-layout', 'async-snapshot-event'], async () => {
      await command('a-second', 'Start REMOVED');
      await click('Remove alpha');
      await expect(page.getByTestId('async-owner-a')).toHaveCount(0);
      await expect(sheets).toHaveCount(2);
      await audit(2, 0, 1, '2/2 opened 8/8 closed 6/6');
      expect(await firstNode.evaluate(node => node.isConnected)).toBe(false);
      await click('Restore alpha');
      await values('a-first', 1, 2, 7, 6, 'alpha');
      await values('a-second', 10, 20, 7, 6, 'alpha');
      await expect(item('a-first', 'geometry')).not.toHaveAttribute('id', originalId);
      await geometry('a-first', 34);
      await geometry('a-second', 61);
      await command('a-second', 'Start FRESH');
      await command('a-second', 'Edit value');
      await click('Resolve REMOVED');
      await expect.poll(() => log(page)).toContain('snapshot ignored a-second REMOVED');
      await values('a-second', 11, 20, 7, 6, 'alpha');
      await expect(item('a-second', 'pending')).toHaveText('waiting FRESH');
      await expect(item('a-second', 'receipt')).toHaveText('none');
      await audit(4, 1, 1, remounted);
      await click('Resolve FRESH');
      const fresh = captured('a-second', 10, 20, 'alpha', 4, 7, 6);
      await expect(item('a-second', 'receipt')).toHaveText(fresh);
      await values('a-second', 15, 30, 8, 7, 'alpha');
      await values('b-second', 16, 30, 8, 7, 'beta');
      await geometry('a-second', 77);
      await audit(4, 0, 0, remounted);
      await inspect('a', 'none', fresh);
      expect((await log(page)).some(entry => entry.startsWith('snapshot publish REMOVED '))).toBe(false);
    });

    await interaction(['async-snapshot-debug', 'async-snapshot-state', 'async-snapshot-store', 'async-snapshot-memo',
      'async-snapshot-insertion', 'async-snapshot-layout'], async () => {
      const resourceTrace = () => log(page).then(entries => entries.filter(entry => /^snapshot (derive|insert|remove|layout|unlayout) /.test(entry)));
      const before = await resourceTrace();
      await command('a-first', 'Start FAILED');
      await click('Reject FAILED');
      await expect(item('a-first', 'receipt')).toHaveText('failed rejected FAILED');
      await expect(item('a-first', 'pending')).toHaveText('idle');
      await values('a-first', 1, 2, 8, 7, 'alpha');
      await geometry('a-first', 35);
      expect(await resourceTrace()).toEqual(before);
      await audit(4, 0, 0, remounted);
      await inspect('a', 'failed rejected FAILED', captured('a-second', 10, 20, 'alpha', 4, 7, 6));

      // A handled rejection leaves the same mounted owner available for new work.
      await command('a-first', 'Start RECOVER');
      await audit(4, 1, 1, remounted);
      await inspect('a', 'failed rejected FAILED', captured('a-second', 10, 20, 'alpha', 4, 7, 6));
      await click('Resolve RECOVER');
      const recovered = captured('a-first', 1, 2, 'alpha', 4, 8, 7);
      await expect(item('a-first', 'receipt')).toHaveText(recovered);
      await expect(item('a-first', 'notification')).toHaveText(recovered + '|current=alpha:4');
      await values('a-first', 5, 3, 9, 8, 'alpha');
      await geometry('a-first', 41);
      await audit(4, 0, 0, remounted);
      await inspect('a', recovered, captured('a-second', 10, 20, 'alpha', 4, 7, 6));
    });

    await interaction(['async-snapshot-custom', 'async-snapshot-state', 'async-snapshot-reducer',
      'async-snapshot-store', 'async-snapshot-insertion', 'async-snapshot-layout', 'async-snapshot-debug'], async () => {
      // Replacing work on a still-mounted owner settles its old local await. The
      // independent transport can finish later but cannot replace current state.
      await command('a-first', 'Start SUPERSEDED');
      await command('a-first', 'Edit value');
      await command('a-first', 'Start REPLACEMENT');
      await audit(4, 1, 2, remounted);
      await expect.poll(() => log(page)).toContain('snapshot cancelled a-first SUPERSEDED');
      await click('Resolve REPLACEMENT');
      const replacement = captured('a-first', 6, 3, 'alpha', 4, 9, 8);
      await expect(item('a-first', 'receipt')).toHaveText(replacement);
      await values('a-first', 10, 9, 10, 9, 'alpha');
      await geometry('a-first', 53);
      await audit(4, 0, 1, remounted);
      const before = await page.locator('#app').innerHTML();
      const resources = (await log(page)).filter(entry => /^snapshot (insert|remove|layout|unlayout|notify|publish) /.test(entry));
      await click('Resolve SUPERSEDED');
      await expect.poll(() => log(page)).toContain('snapshot ignored a-first SUPERSEDED');
      expect(await page.locator('#app').innerHTML()).toBe(before);
      expect((await log(page)).filter(entry => /^snapshot (insert|remove|layout|unlayout|notify|publish) /.test(entry)))
        .toEqual(resources);
      await audit(4, 0, 0, remounted);
      await values('a-second', 15, 30, 10, 9, 'alpha');
      await values('b-second', 16, 30, 10, 9, 'beta');
      await inspect('a', replacement, captured('a-second', 10, 20, 'alpha', 4, 7, 6));
      expect((await log(page)).some(entry => entry.startsWith('snapshot publish SUPERSEDED '))).toBe(false);
    });

    await click('Close all');
    await expect(sheets).toHaveCount(0);
    await audit(0, 0, 0, '0/0 opened 12/12 closed 12/12');
    const before = await operations();
    await click('Notify closed');
    expect(await operations()).toEqual(before);
    const finalLog = await log(page);
    expect(finalLog.filter(entry => entry.startsWith('snapshot start '))).toHaveLength(10);
    expect(finalLog.filter(entry => entry.startsWith('snapshot publish ')).map(entry => entry.split(' ')[2]))
      .toEqual(['PEER', 'SECOND', 'FIRST', 'UPDATED', 'FRESH', 'RECOVER', 'REPLACEMENT']);
    expect(finalLog.filter(entry => entry.startsWith('snapshot failure '))).toEqual(['snapshot failure a-first FAILED']);
    expect(finalLog.filter(entry => entry.startsWith('snapshot cancelled ')))
      .toEqual(['snapshot cancelled a-second REMOVED', 'snapshot cancelled a-first SUPERSEDED']);
    expect(finalLog.filter(entry => entry.startsWith('snapshot ignored ')))
      .toEqual(['snapshot ignored a-second REMOVED', 'snapshot ignored a-first SUPERSEDED']);
  } finally {
    await firstNode.dispose();
  }
});
