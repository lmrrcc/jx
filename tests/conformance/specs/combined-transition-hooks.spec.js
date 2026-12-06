import {test, expect, log, interaction} from './bench.js';
import {attachDevTools, inspectedLabels} from './devtools.js';

test('combined-transition-hooks: controlled transitions retain urgent owners and commit selected snapshots with balanced resources', async ({page, open}) => {
  await attachDevTools(page);
  await open('combined-transition-hooks');
  const click = name => page.getByRole('button', {name, exact: true}).click();
  const field = name => page.getByTestId('transition-' + name);
  const item = (name, kind) => page.getByTestId('transition-' + name + '-' + kind);
  const command = (name, action) => field(name).getByRole('button', {name: action, exact: true}).click();
  const sheets = page.locator('style[data-insertion-owner^="transition-"]');
  const operations = () => log(page).then(entries => entries.filter(entry => !entry.startsWith('transition format ')));
  const quote = (scene, value, count, store, revision) => `${scene}|${value}:${count}|${store}@${revision}`;
  const audit = async (owners, consumers, transports) => {
    await click('Audit tasks');
    const text = await page.getByTestId('transition-audit').textContent();
    const expected = `owners=${owners};consumers=${consumers};transports=${transports}; source ${owners}/${owners}`;
    expect(text.startsWith(expected + ' opened ')).toBe(true);
    const counts = text.match(/ opened (\d+)\/(\d+) closed (\d+)\/(\d+)$/);
    expect(counts).not.toBeNull();
    expect(Number(counts[1]) - Number(counts[3])).toBe(owners);
    expect(Number(counts[2]) - Number(counts[4])).toBe(owners);
  };
  const values = async (name, value, count, store, revision, scene, pending) => {
    await expect(item(name, 'value')).toHaveText(value + ':' + count);
    await expect(item(name, 'store')).toHaveText(store + '@' + revision);
    await expect(item(name, 'scene')).toHaveText(scene);
    await expect(item(name, 'quote')).toHaveText(quote(scene, value, count, store, revision));
    await expect(item(name, 'pending')).toHaveText(pending ? 'pending' : 'idle');
    await expect(field(name)).toHaveAttribute('aria-busy', String(pending));
    await expect(item(name, 'geometry')).toHaveCSS('margin-left', scene.split(':').at(-1) + 'px');
    const exportButton = field(name).getByRole('button', {name: 'Export scene', exact: true});
    if (pending) await expect(exportButton).toBeDisabled();
    else await expect(exportButton).toBeEnabled();
    await expect(field(name).getByRole('button', {name: 'Edit value', exact: true})).toBeEnabled();
  };
  const geometry = async (name, width, pending) => {
    await expect(item(name, 'geometry')).toHaveText(width + 'px|' + pending);
    await expect(item(name, 'geometry')).toHaveCSS('width', width + 'px');
  };
  const inspect = async (owner, first, second) => {
    const before = await operations();
    const markup = await page.locator('#app').innerHTML();
    expect(await inspectedLabels(page, `[data-testid="transition-owner-${owner}"]`, 'transition/')).toEqual([
      `transition/${owner}-first=${first}`, `transition/${owner}-second=${second}`
    ]);
    expect(await operations()).toEqual(before);
    expect(await page.locator('#app').innerHTML()).toBe(markup);
  };
  const label = (pending, scene, value, count, store, revision) =>
    `${pending}|${scene}|${quote(scene, value, count, store, revision)}`;
  const status = async expected => {
    const before = (await log(page)).filter(entry => entry.startsWith('transition observed ')).length;
    await click('Notify status');
    const observations = (await log(page)).filter(entry => entry.startsWith('transition observed ')).slice(before).sort();
    expect(observations).toEqual(expected.map(value => 'transition observed ' + value + '|probe').sort());
  };

  await expect(field('a-first').getByRole('button', {name: 'Start FIRST', exact: true})).toBeEnabled();
  await audit(4, 0, 0);
  await expect(sheets).toHaveCount(4);
  const firstNode = await item('a-first', 'geometry').elementHandle();
  const originalId = await item('a-first', 'geometry').getAttribute('id');
  try {
    await interaction(['transition-hook-custom', 'transition-hook-state', 'transition-hook-reducer',
      'transition-hook-store', 'transition-hook-memo', 'transition-hook-effect', 'transition-hook-debug',
      'transition-hook-nested', 'transition-hook-attributes', 'transition-hook-mouse'], async () => {
      await command('a-first', 'Export scene');
      const exported = (await log(page)).filter(entry => entry.startsWith('transition export '));
      expect(exported).toEqual(['transition export a-first initial/alpha:2']);
      const derived = (await log(page)).filter(entry => entry.startsWith('transition derive '));
      await command('a-first', 'Start FIRST');
      await command('a-second', 'Start SECOND');
      await command('b-second', 'Start PEER');
      await audit(4, 3, 3);
      await values('a-first', 1, 2, 1, 0, 'initial/alpha:2', true);
      await values('a-second', 10, 20, 1, 0, 'initial/alpha:2', true);
      await values('b-first', 1, 2, 1, 0, 'initial/beta:5', false);
      await values('b-second', 10, 20, 1, 0, 'initial/beta:5', true);
      await field('a-first').getByRole('button', {name: 'Export scene', exact: true}).evaluate(node => node.click());
      expect((await log(page)).filter(entry => entry.startsWith('transition export '))).toEqual(exported);
      expect((await log(page)).filter(entry => entry.startsWith('transition derive '))).toEqual(derived);
      await inspect('a', label(true, 'initial/alpha:2', 1, 2, 1, 0), label(true, 'initial/alpha:2', 10, 20, 1, 0));
      await inspect('a', label(true, 'initial/alpha:2', 1, 2, 1, 0), label(true, 'initial/alpha:2', 10, 20, 1, 0));
      const observers = (await log(page)).filter(entry => /^transition (observe|unobserve) /.test(entry));
      await command('a-first', 'Edit value');
      await command('a-first', 'Edit value');
      await command('a-first', 'Dispatch action');
      await command('b-second', 'Edit value');
      await click('Publish source');
      await click('Publish source');
      await click('Change alpha policy');
      await values('a-first', 3, 5, 3, 2, 'initial/alpha:2', true);
      await values('b-second', 11, 20, 3, 2, 'initial/beta:5', true);
      await geometry('a-first', 33, true);
      await geometry('b-second', 59, true);
      expect((await log(page)).filter(entry => /^transition (observe|unobserve) /.test(entry))).toEqual(observers);
      await status(['a-first|true|initial/alpha:2', 'a-second|true|initial/alpha:2',
        'b-first|false|initial/beta:5', 'b-second|true|initial/beta:5']);
      await inspect('a', label(true, 'initial/alpha:2', 3, 5, 3, 2), label(true, 'initial/alpha:2', 10, 20, 3, 2));

      // Overlapping native async actions share completion. Returned continuations
      // have selected their scenes, but those scenes stay uncommitted until all
      // actions in this scope settle. Urgent state remains interactive throughout.
      await click('Resolve PEER');
      await expect.poll(() => log(page)).toContain('transition selected b-second PEER/beta:5');
      await values('b-second', 11, 20, 3, 2, 'initial/beta:5', true);
      await values('a-first', 3, 5, 3, 2, 'initial/alpha:2', true);
      await geometry('b-second', 59, true);
      await audit(4, 2, 2);
      await click('Resolve SECOND');
      await expect.poll(() => log(page)).toContain('transition selected a-second SECOND/alpha:2');
      await values('a-second', 10, 20, 3, 2, 'initial/alpha:2', true);
      await values('b-second', 11, 20, 3, 2, 'initial/beta:5', true);
      await status(['a-first|true|initial/alpha:2', 'a-second|true|initial/alpha:2',
        'b-first|false|initial/beta:5', 'b-second|true|initial/beta:5']);
      await audit(4, 1, 1);
      await click('Resolve FIRST');
      await values('a-first', 3, 5, 3, 2, 'FIRST/alpha:2', false);
      await values('a-second', 10, 20, 3, 2, 'SECOND/alpha:2', false);
      await values('b-second', 11, 20, 3, 2, 'PEER/beta:5', false);
      await command('a-first', 'Export scene');
      expect((await log(page)).filter(entry => entry.startsWith('transition export ')))
        .toEqual([...exported, 'transition export a-first FIRST/alpha:2']);
      await geometry('a-first', 33, false);
      await audit(4, 0, 0);
      await status(['a-first|false|FIRST/alpha:2', 'a-second|false|SECOND/alpha:2',
        'b-first|false|initial/beta:5', 'b-second|false|PEER/beta:5']);
      await inspect('a', label(false, 'FIRST/alpha:2', 3, 5, 3, 2), label(false, 'SECOND/alpha:2', 10, 20, 3, 2));
    });

    await interaction(['transition-hook-provider', 'transition-hook-callback', 'transition-hook-memo',
      'transition-hook-insertion', 'transition-hook-layout', 'transition-hook-debug', 'transition-hook-style'], async () => {
      const initialSheet = await page.locator('style[data-insertion-owner="transition-a-first"]').elementHandle();
      const resources = (await log(page)).filter(entry => /^transition (derive|insert|remove) /.test(entry));
      try {
        await command('a-first', 'Start UPDATED');
        await values('a-first', 3, 5, 3, 2, 'FIRST/alpha:2', true);
        await geometry('a-first', 33, true);
        expect(await initialSheet.evaluate(node => node.isConnected)).toBe(true);
        expect((await log(page)).filter(entry => /^transition (derive|insert|remove) /.test(entry))).toEqual(resources);
        await values('b-second', 11, 20, 3, 2, 'PEER/beta:5', false);
        await inspect('a', label(true, 'FIRST/alpha:2', 3, 5, 3, 2), label(false, 'SECOND/alpha:2', 10, 20, 3, 2));
        await click('Resolve UPDATED');
        await values('a-first', 3, 5, 3, 2, 'UPDATED/alpha:4', false);
        await geometry('a-first', 35, false);
        expect(await initialSheet.evaluate(node => node.isConnected)).toBe(false);
        await expect(sheets).toHaveCount(4);
        expect(await firstNode.evaluate(node => node === document.querySelector('[data-testid="transition-a-first-geometry"]'))).toBe(true);
        await values('a-second', 10, 20, 3, 2, 'SECOND/alpha:2', false);
        await values('b-second', 11, 20, 3, 2, 'PEER/beta:5', false);
        await audit(4, 0, 0);
        await status(['a-first|false|UPDATED/alpha:4', 'a-second|false|SECOND/alpha:2',
          'b-first|false|initial/beta:5', 'b-second|false|PEER/beta:5']);
        await inspect('a', label(false, 'UPDATED/alpha:4', 3, 5, 3, 2), label(false, 'SECOND/alpha:2', 10, 20, 3, 2));
      } finally { await initialSheet.dispose(); }
    });

    await interaction(['transition-hook-custom', 'transition-hook-state', 'transition-hook-reducer',
      'transition-hook-insertion', 'transition-hook-layout', 'transition-hook-effect'], async () => {
      await command('a-second', 'Start REMOVED');
      await expect(item('a-second', 'pending')).toHaveText('pending');
      await click('Remove alpha');
      await expect(page.getByTestId('transition-owner-a')).toHaveCount(0);
      await expect(sheets).toHaveCount(2);
      await audit(2, 0, 1);
      expect(await firstNode.evaluate(node => node.isConnected)).toBe(false);
      await click('Restore alpha');
      await values('a-first', 1, 2, 3, 2, 'initial/alpha:4', false);
      await values('a-second', 10, 20, 3, 2, 'initial/alpha:4', false);
      await expect(item('a-first', 'geometry')).not.toHaveAttribute('id', originalId);
      await geometry('a-first', 30, false);
      await command('a-second', 'Start FRESH');
      await command('a-second', 'Edit value');
      await click('Resolve REMOVED');
      await expect.poll(() => log(page)).toContain('snapshot ignored a-second REMOVED');
      await values('a-second', 11, 20, 3, 2, 'initial/alpha:4', true);
      await audit(4, 1, 1);
      await click('Resolve FRESH');
      await values('a-second', 11, 20, 3, 2, 'FRESH/alpha:4', false);
      await geometry('a-second', 58, false);
      await values('b-second', 11, 20, 3, 2, 'PEER/beta:5', false);
      await audit(4, 0, 0);
      expect((await log(page)).some(entry => entry.startsWith('transition selected a-second REMOVED/'))).toBe(false);
    });

    await interaction(['transition-hook-state', 'transition-hook-memo', 'transition-hook-effect',
      'transition-hook-insertion', 'transition-hook-debug'], async () => {
      const stableResources = () => log(page).then(entries => entries.filter(entry => /^transition (derive|insert|remove) /.test(entry)));
      const before = await stableResources();
      await command('a-first', 'Start FAILED');
      await expect(item('a-first', 'pending')).toHaveText('pending');
      await click('Reject FAILED');
      await expect(item('a-first', 'failure')).toHaveText('failed rejected FAILED');
      await values('a-first', 1, 2, 3, 2, 'initial/alpha:4', false);
      await geometry('a-first', 30, false);
      expect(await stableResources()).toEqual(before);
      await audit(4, 0, 0);
      await inspect('a', label(false, 'initial/alpha:4', 1, 2, 3, 2), label(false, 'FRESH/alpha:4', 11, 20, 3, 2));
      await command('a-first', 'Start RECOVER');
      await expect(item('a-first', 'pending')).toHaveText('pending');
      await click('Resolve RECOVER');
      await expect(item('a-first', 'failure')).toHaveText('none');
      await values('a-first', 1, 2, 3, 2, 'RECOVER/alpha:4', false);
      await audit(4, 0, 0);
      await inspect('a', label(false, 'RECOVER/alpha:4', 1, 2, 3, 2), label(false, 'FRESH/alpha:4', 11, 20, 3, 2));
    });

    await interaction(['transition-hook-custom', 'transition-hook-state', 'transition-hook-memo',
      'transition-hook-insertion', 'transition-hook-layout', 'transition-hook-effect', 'transition-hook-debug'], async () => {
      await command('a-first', 'Start SUPERSEDED');
      await expect(item('a-first', 'pending')).toHaveText('pending');
      await command('a-first', 'Edit value');
      await command('a-first', 'Start REPLACEMENT');
      await audit(4, 1, 2);
      await expect.poll(() => log(page)).toContain('transition cancelled a-first SUPERSEDED');
      await click('Resolve REPLACEMENT');
      await values('a-first', 2, 2, 3, 2, 'REPLACEMENT/alpha:4', false);
      await geometry('a-first', 31, false);
      await audit(4, 0, 1);
      const before = await page.locator('#app').innerHTML();
      const resources = (await log(page)).filter(entry => /^transition (derive|insert|remove|layout|unlayout|observe|unobserve|selected) /.test(entry));
      await click('Resolve SUPERSEDED');
      await expect.poll(() => log(page)).toContain('snapshot ignored a-first SUPERSEDED');
      expect(await page.locator('#app').innerHTML()).toBe(before);
      expect((await log(page)).filter(entry => /^transition (derive|insert|remove|layout|unlayout|observe|unobserve|selected) /.test(entry)))
        .toEqual(resources);
      await audit(4, 0, 0);
      await inspect('a', label(false, 'REPLACEMENT/alpha:4', 2, 2, 3, 2), label(false, 'FRESH/alpha:4', 11, 20, 3, 2));
      expect((await log(page)).some(entry => entry.startsWith('transition selected a-first SUPERSEDED/'))).toBe(false);
    });

    await click('Close all');
    await expect(sheets).toHaveCount(0);
    await audit(0, 0, 0);
    const before = await operations();
    await click('Notify status');
    expect(await operations()).toEqual(before);
    const finalLog = await log(page);
    expect(finalLog.filter(entry => entry.startsWith('snapshot start '))).toHaveLength(10);
    expect(finalLog.filter(entry => entry.startsWith('transition selected ')).map(entry => entry.split(' ')[3].split('/')[0]))
      .toEqual(['PEER', 'SECOND', 'FIRST', 'UPDATED', 'FRESH', 'RECOVER', 'REPLACEMENT']);
    expect(finalLog.filter(entry => entry.startsWith('transition failure '))).toEqual(['transition failure a-first FAILED']);
    expect(finalLog.filter(entry => entry.startsWith('transition cancelled ')))
      .toEqual(['transition cancelled a-second REMOVED', 'transition cancelled a-first SUPERSEDED']);
    expect(finalLog.filter(entry => entry.startsWith('snapshot ignored ')))
      .toEqual(['snapshot ignored a-second REMOVED', 'snapshot ignored a-first SUPERSEDED']);
  } finally {
    await firstNode.dispose();
  }
});
