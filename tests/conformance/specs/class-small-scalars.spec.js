import {test, expect, log, sideOf} from './bench.js';

test('class-small-scalars: byte short and UTF-16 fields retain native values nulls queues and Pure equality', async ({page, open}, info) => {
  await open('class-small-scalars');
  const output = page.getByTestId('small-scalars');
  await expect(output).toHaveText('127:300:256:127:300:256');
  const originalNode = await output.elementHandle();
  const originalPeer = await page.evaluateHandle(() => globalThis.__nullableClassOwners.get('small'));
  try {
    const start = (await log(page)).length;
    await page.getByRole('button', {name: 'repeat props', exact: true}).click();
    await expect(page.getByTestId('pulse')).toHaveText('1');
    expect((await log(page)).slice(start)).toEqual([]);
    const run = async (operation, expected, changed = true) => {
      const offset = (await log(page)).length;
      await page.getByRole('button', {name: operation === 'same' ? 'same values' : operation, exact: true}).click();
      await expect(output).toHaveText(expected);
      const callback = 'callback:' + operation + ':' + expected;
      await expect.poll(async () => (await log(page)).slice(offset)).toContain(callback);
      const events = (await log(page)).slice(offset);
      expect(events.filter(event => event.startsWith('callback:'))).toEqual([callback]);
      expect(events.includes('render')).toBe(changed);
      expect(events.includes('commit')).toBe(changed);
      if (changed) expect(events.indexOf('commit')).toBeLessThan(events.indexOf(callback));
      const fields = await page.evaluate(() => {
        const state = globalThis.__nullableClassOwners.get('small').state;
        return {keys: Object.keys(state), types: Object.values(state).map(value => value === null ? 'null' : typeof value),
          letter: state.letter.charCodeAt(0), boxedLetter: state.boxedLetter === null ? null : state.boxedLetter.charCodeAt(0)};
      });
      expect(fields.keys).toEqual(['tiny', 'small', 'letter', 'boxedTiny', 'boxedSmall', 'boxedLetter']);
      const parts = expected.split(':');
      expect(fields.types).toEqual(['number', 'number', 'string', parts[3] === 'null' ? 'null' : 'number',
        parts[4] === 'null' ? 'null' : 'number', parts[5] === 'null' ? 'null' : 'string']);
      expect(fields.letter).toBe(Number(parts[2]));
      expect(fields.boxedLetter).toBe(parts[5] === 'null' ? null : Number(parts[5]));
    };
    await run('same', '127:300:256:127:300:256', false);
    await run('minimum', '-128:-32768:0:-128:-32768:0');
    await run('maximum', '127:32767:65535:127:32767:65535');
    await run('queued', '-127:32767:65535:127:32767:65535');
    await run('nulls', '-127:32767:65535:null:null:null');
    await run('same', '-127:32767:65535:null:null:null', false);
    await run('surrogate', '-127:32767:55296:null:null:57343');
    expect(await output.evaluate((node, previous) => node === previous, originalNode)).toBe(true);
    expect(await page.evaluate(previous => globalThis.__nullableClassOwners.get('small') === previous, originalPeer)).toBe(true);
    if (sideOf(info) === 'jx') {
      // Java byte/short/char impose a typed input boundary that JS React does not impose.
      // These assertions qualify rejection, not a native React restriction.
      await expect.poll(() => page.evaluate(() => typeof globalThis.__probeSmallScalar)).toBe('function');
      const results = await page.evaluate(() => {
        const valid = [['tiny', -128], ['tiny', 127], ['small', -32768], ['small', 32767],
          ['letter', '\0'], ['letter', '\uffff'], ['letter', '\ud800'], ['boxedTiny', null],
          ['boxedSmall', null], ['boxedLetter', null]];
        const invalid = [['tiny', -129], ['tiny', 128], ['tiny', 0.5], ['tiny', '1'], ['tiny', NaN],
          ['tiny', null], ['small', -32769], ['small', 32768], ['small', Infinity], ['small', null],
          ['boxedTiny', 256], ['boxedSmall', 65536], ['letter', ''], ['letter', 'ab'], ['letter', '😀'],
          ['letter', 65], ['letter', null], ['boxedLetter', 'ab']];
        return {valid: valid.map(([field, value]) => globalThis.__probeSmallScalar(field, value)),
          invalid: invalid.map(([field, value]) => globalThis.__probeSmallScalar(field, value))};
      });
      expect(results.valid).toHaveLength(10);
      for (const result of results.valid) expect(result).toEqual({errors: [], rendered: true});
      expect(results.invalid).toHaveLength(18);
      for (const result of results.invalid) {
        expect(result.errors).toHaveLength(1);
        expect(result.rendered).toBe(false);
      }
      await expect(output).toHaveText('-127:32767:55296:null:null:57343');
    }
  } finally {
    await originalNode.dispose();
    await originalPeer.dispose();
  }
});
