import {test, expect, log, interaction} from './bench.js';

test('combined-deferred-search: urgent input retains committed results while deferred requests resolve, reject or outlive their owner', async ({page, open}) => {
  const reports = await open('combined-deferred-search', {expectErrors: true});
  const click = name => page.getByRole('button', {name, exact: true}).click();
  const query = page.getByRole('textbox', {name: 'Search query', exact: true});
  const notes = page.getByRole('textbox', {name: 'Result notes', exact: true});
  const value = page.getByTestId('search-value');
  const freshness = page.getByTestId('search-freshness');
  const trace = async () => (await log(page)).filter(entry => entry.startsWith('search '));
  const clear = () => page.evaluate(() => { globalThis.__benchLog = []; });
  const queryNode = await query.elementHandle();
  const notesNode = await notes.elementHandle();
  const notesId = await notes.getAttribute('id');
  const queryId = await query.getAttribute('id');
  expect(notesId).not.toBe(queryId);
  try {
    await interaction(['deferred-controlled-input', 'deferred-local-state', 'deferred-context',
      'deferred-provider', 'deferred-selection-memo', 'deferred-suspense', 'deferred-promise',
      'deferred-layout', 'deferred-passive', 'deferred-dom-ref', 'deferred-generated-id'], async () => {
      await expect(value).toHaveText('light:ready');
      await click('Increment result');
      await notes.fill('kept');
      await expect(page.getByTestId('search-count')).toHaveText('1');
      await clear();
      await query.fill('slow');
      await expect(query).toHaveValue('slow');
      await expect(freshness).toHaveText('stale');
      await expect(value).toHaveText('light:ready');
      await expect(page.getByTestId('search-fallback')).toHaveCount(0);
      await click('Increment result');
      await expect(page.getByTestId('search-count')).toHaveText('2');
      await click('Dark search policy');
      await expect(value).toHaveText('light:ready');
      await query.fill('fast');
      await expect(query).toHaveValue('fast');
      await expect(freshness).toHaveText('stale');
      await expect(value).toHaveText('light:ready');
      await expect(notes).toHaveValue('kept');
      expect(await trace()).toEqual([]);
      expect(reports).toEqual([]);

      await click('Resolve fast');
      await expect(page.getByTestId('search-completion')).toHaveText('resolved fast');
      await expect(freshness).toHaveText('ready');
      await expect(value).toHaveText('dark:fast');
      await expect(page.getByTestId('search-count')).toHaveText('2');
      await expect(notes).toHaveValue('kept');
      await expect(notes).toHaveAttribute('id', notesId);
      expect(await notesNode.evaluate(node => node === document.querySelector('[data-testid="search-results"] input'))).toBe(true);
      await expect.poll(trace).toEqual(['search unlayout light:ready', 'search layout dark:fast kept',
        'search cleanup light:ready', 'search effect dark:fast']);
      await clear();
      await click('Resolve slow');
      await expect(page.getByTestId('search-completion')).toHaveText('resolved slow');
      await expect(value).toHaveText('dark:fast');
      await expect(query).toHaveValue('fast');
      await expect(freshness).toHaveText('ready');
      expect(await trace()).toEqual([]);
      expect(reports).toEqual([]);
    });

    await interaction(['deferred-error-boundary', 'deferred-key-owner',
      'deferred-conditional-owner', 'deferred-strict-owner'], async () => {
      await query.fill('broken');
      await expect(freshness).toHaveText('stale');
      await expect(value).toHaveText('dark:fast');
      await click('Reject broken');
      await expect(page.getByTestId('search-completion')).toHaveText('rejected broken');
      await expect(page.getByRole('alert')).toHaveText('failed: search failed broken');
      await expect(page.getByTestId('search-results')).toHaveCount(0);
      await expect(query).toHaveValue('broken');
      await expect(page.getByTestId('search-sibling')).toHaveText('search controls survive');
      await expect.poll(trace).toEqual(['search unlayout dark:fast', 'search cleanup dark:fast']);
      expect(await notesNode.evaluate(node => node.isConnected)).toBe(false);
      await expect.poll(() => reports.length).toBeGreaterThan(0);
      expect(reports.every(report => report.startsWith('console: ') && report.includes('search failed broken'))).toBe(true);
      const expectedReports = [...reports];

      await click('Reset results');
      await expect(page.getByRole('alert')).toHaveCount(0);
      await expect(query).toHaveValue('ready');
      await expect(value).toHaveText('dark:ready');
      await expect(freshness).toHaveText('ready');
      await expect(page.getByTestId('search-count')).toHaveText('0');
      await expect(notes).toHaveValue('draft');
      await expect(notes).not.toHaveAttribute('id', notesId);
      const resetId = await notes.getAttribute('id');
      await clear();
      await query.fill('abandoned');
      await expect(freshness).toHaveText('stale');
      await expect(value).toHaveText('dark:ready');
      await click('Hide results');
      await expect(page.getByTestId('search-owner')).toHaveCount(0);
      await expect.poll(trace).toEqual(['search unlayout dark:ready', 'search cleanup dark:ready']);
      await click('Reset results');
      await expect(value).toHaveText('dark:ready');
      await expect(notes).not.toHaveAttribute('id', resetId);
      await expect(page.getByTestId('search-count')).toHaveText('0');
      await expect(notes).toHaveValue('draft');
      // StrictMode replays the new owner's effects, with one final live setup.
      await expect.poll(trace).toEqual(['search unlayout dark:ready', 'search cleanup dark:ready',
        'search layout dark:ready draft', 'search effect dark:ready',
        'search unlayout dark:ready', 'search cleanup dark:ready',
        'search layout dark:ready draft', 'search effect dark:ready']);
      await clear();
      await click('Resolve abandoned');
      await expect(page.getByTestId('search-completion')).toHaveText('resolved abandoned');
      await expect(value).toHaveText('dark:ready');
      await expect(query).toHaveValue('ready');
      await expect(freshness).toHaveText('ready');
      expect(await trace()).toEqual([]);
      await expect(query).toHaveAttribute('id', queryId);
      expect(await queryNode.evaluate(node => node === document.querySelector('main > input'))).toBe(true);
      expect(reports).toEqual(expectedReports);
    });
  } finally {
    await queryNode.dispose();
    await notesNode.dispose();
  }
});
