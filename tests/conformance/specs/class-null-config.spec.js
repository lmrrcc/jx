import {test, expect, log} from './bench.js';

test('class-null-config: absent element configuration produces object props and native defaults without losing class identity', async ({page, open}) => {
  await open('class-null-config');
  const ids = ['empty-normal', 'empty-pure', 'default-normal', 'default-pure'];
  const section = id => page.getByTestId('input-' + id);
  const native = () => page.evaluate(ids => ids.map(id => {
    const peer = globalThis.__classInputOwners.get(id), props = peer.props;
    return {object: props !== null && typeof props === 'object',
      label: Object.hasOwn(props, 'label') ? props.label : '<absent>',
      note: Object.hasOwn(props, 'note') ? props.note : '<absent>', count: peer.state.count};
  }), ids);
  const expectedNative = note => [
    ...Array.from({length: 2}, () => ({object: true, label: '<absent>', note: '<absent>', count: 1})),
    ...Array.from({length: 2}, () => ({object: true, label: 'fallback', note, count: 1}))
  ];
  const peers = await page.evaluateHandle(ids => ids.map(id => globalThis.__classInputOwners.get(id)), ids);
  const nodes = await Promise.all(ids.map(id => section(id).locator('article').elementHandle()));
  try {
    for (const id of ids) {
      const text = id.startsWith('empty') ? 'object:empty' : 'object:fallback|ready';
      await expect(section(id).getByTestId('input-props')).toHaveText(text);
      await expect(section(id).getByTestId('input-constructor')).toHaveText(text);
      await expect(section(id).getByTestId('input-derived')).toHaveText(text);
      expect(await log(page)).toContain(id + ':constructor:' + text);
      expect(await log(page)).toContain(id + ':derive:' + text);
      await section(id).getByRole('button', {name: 'Increment', exact: true}).click();
      await expect(section(id).getByTestId('input-count')).toHaveText('1');
    }
    expect(await native()).toEqual(expectedNative('ready'));
    for (const [button, mode, note, changedField] of [
      ['Use undefined config', 'undefined', 'ready', false],
      ['Use empty config', 'empty', 'ready', false],
      ['Use null config', 'null', 'ready', false],
      ['Use explicit null field', 'null-field', null, true],
      ['Use empty config', 'empty', 'ready', true]
    ]) {
      const offset = (await log(page)).length;
      await page.getByRole('button', {name: button, exact: true}).click();
      await expect(page.getByTestId('config-mode')).toHaveText(mode);
      const entries = (await log(page)).slice(offset);
      expect(entries.some(entry => entry.includes(':constructor:'))).toBe(false);
      for (const [index, id] of ids.entries()) {
        const text = id.startsWith('empty') ? 'object:empty' : 'object:fallback|' + (note === null ? 'null' : note);
        await expect(section(id).getByTestId('input-props')).toHaveText(text);
        await expect(section(id).getByTestId('input-derived')).toHaveText(text);
        await expect(section(id).getByTestId('input-constructor'))
          .toHaveText(id.startsWith('empty') ? 'object:empty' : 'object:fallback|ready');
        await expect(section(id).getByTestId('input-count')).toHaveText('1');
        expect(entries).toContain(id + ':derive:' + text);
        expect(entries.includes(id + ':render')).toBe(id.endsWith('normal') || changedField && id.startsWith('default'));
        expect(await section(id).locator('article').evaluate((node, original) => node === original, nodes[index])).toBe(true);
      }
      expect(await native()).toEqual(expectedNative(note));
      expect(await page.evaluate(({ids, original}) => ids.every((id, index) =>
        globalThis.__classInputOwners.get(id) === original[index]), {ids, original: peers})).toBe(true);
    }
  } finally {
    for (const node of nodes) await node.dispose();
    await peers.dispose();
  }
});
