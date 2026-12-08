import {test, expect, interaction} from './bench.js';

test('use-context-selection: conditional reads preserve explicit null, distinct descriptors and later hook slots', async ({page, open}) => {
  const reports = await open('use-context-selection');
  const click = name => page.getByRole('button', {name, exact: true}).click();
  const view = async (name, values, state) => {
    await expect(page.getByTestId(name + '-reads')).toHaveText(values);
    await expect(page.getByTestId(name + '-state')).toHaveText(state);
  };
  await interaction(['use-context-descriptors', 'use-context-conditional', 'use-conditional-slots'], async () => {
    await view('a', 'alpha|alpha|same', '0|0'); await view('b', 'beta|beta|same', '0|0');
    const first = await page.getByTestId('conditional-a').elementHandle();
    const peer = await page.getByTestId('conditional-b').elementHandle();
    try {
      await click('Increment a'); await click('Toggle a'); await click('Increment a');
      await view('a', 'alpha|<skipped>|<skipped>', '2|6');
      await click('Explicit null'); await view('a', '<null>|<skipped>|<skipped>', '2|6');
      await click('Replace independent'); await view('b', 'beta|beta|other', '0|0');
      await click('Toggle a'); await view('a', '<null>|<null>|other', '2|6');
      await click('Increment b'); await click('Toggle b'); await click('Increment b');
      await click('Match defaults'); await view('a', 'same|same|other', '2|6');
      await view('b', 'beta|<skipped>|<skipped>', '2|6');
      await click('Toggle a'); await click('Replace alpha'); await click('Increment a');
      await view('a', 'alpha-new|<skipped>|<skipped>', '3|9');
      await click('Toggle a'); await click('Toggle b');
      await view('a', 'alpha-new|alpha-new|other', '3|9');
      await view('b', 'beta|beta|other', '2|6');
      expect(await first.evaluate(node => node === document.querySelector('[data-testid="conditional-a"]'))).toBe(true);
      expect(await peer.evaluate(node => node === document.querySelector('[data-testid="conditional-b"]'))).toBe(true);
    } finally { await first.dispose(); await peer.dispose(); }
  });
  expect(reports).toEqual([]);
});
