import {test, expect, log, interaction} from './bench.js';

test('combined-reducer-form: controlled fields share immutable submission snapshots and current context validation', async ({page, open}) => {
  await open('combined-reducer-form');
  const clear = () => page.evaluate(() => { globalThis.__benchLog = []; });
  const customer = page.getByRole('textbox', {name: 'Customer', exact: true});
  const alerts = page.getByRole('checkbox', {name: 'Alerts'});
  const notes = page.getByRole('textbox', {name: 'Notes'});
  const color = page.getByRole('combobox', {name: 'Color'});
  const quote = page.getByTestId('form-quote');
  const receipt = page.getByTestId('form-receipt');
  const submissions = page.getByTestId('form-submissions');
  const place = () => page.getByRole('button', {name: 'Place order'}).click();
  const changedQuote = async (before, after) => {
    await expect(quote).toHaveText(after);
    await expect.poll(() => log(page)).toEqual(['quote cleanup ' + before, 'quote setup ' + after]);
  };
  await expect.poll(() => log(page)).toContain('quote setup Ada|no|small|red');
  await clear();

  await interaction(['form-reducer-text', 'form-memo-text'], async () => {
    await customer.fill('Bea');
    await expect(customer).toHaveValue('Bea');
    await changedQuote('Ada|no|small|red', 'Bea|no|small|red');
  });
  await clear();
  await interaction(['form-reducer-check', 'form-memo-check'], async () => {
    await alerts.check();
    await expect(alerts).toBeChecked();
    await changedQuote('Bea|no|small|red', 'Bea|yes|small|red');
  });
  await clear();
  await interaction(['form-reducer-choices', 'form-memo-choices', 'form-memo-effect'], async () => {
    await page.getByRole('radio', {name: 'Large', exact: true}).check();
    await expect(page.getByRole('radio', {name: 'Small', exact: true})).not.toBeChecked();
    await changedQuote('Bea|yes|small|red', 'Bea|yes|large|red');
    await clear();
    await color.selectOption('blue');
    await expect(color).toHaveValue('blue');
    await changedQuote('Bea|yes|large|red', 'Bea|yes|large|blue');
    await clear();
    await notes.fill('deliver tomorrow');
    await expect(notes).toHaveValue('deliver tomorrow');
    await expect(quote).toHaveText('Bea|yes|large|blue');
    expect(await log(page)).toEqual([]);
  });

  const originalForm = await page.getByRole('form', {name: 'Reducer order'}).elementHandle();
  const originalName = await customer.elementHandle();
  const location = page.url();
  await interaction(['form-submit-reducer', 'form-submit-text', 'form-submit-check',
    'form-submit-choices', 'form-submit-prevent'], async () => {
    await place();
    await expect(submissions).toHaveText('1');
    await expect(receipt).toHaveText('normal|Bea|yes|large|blue|deliver tomorrow');
    await expect(customer).toHaveValue('Bea');
    await expect(alerts).toBeChecked();
    await expect(notes).toHaveValue('deliver tomorrow');
    expect(page.url()).toBe(location);
    expect(await originalForm.evaluate(node => node === document.querySelector('form') && node.isConnected)).toBe(true);
    expect(await log(page)).toEqual([]);
  });

  await interaction(['form-context-reducer', 'form-context-text'], async () => {
    await page.getByRole('button', {name: 'Change policy'}).click();
    await expect(page.getByTestId('form-policy')).toHaveText('strict');
    await expect(page.getByTestId('form-valid')).toHaveText('name too short');
    await expect(customer).toHaveValue('Bea');
    await expect(quote).toHaveText('Bea|yes|large|blue');
    expect(await log(page)).toEqual([]);
    await place();
    await expect(customer).toBeFocused();
    await expect(submissions).toHaveText('1');
    await expect(receipt).toHaveText('normal|Bea|yes|large|blue|deliver tomorrow');
    await customer.fill('Beatrice');
    await expect(page.getByTestId('form-valid')).toHaveText('ready');
    await expect(receipt).toHaveText('normal|Bea|yes|large|blue|deliver tomorrow');
    await place();
    await expect(submissions).toHaveText('2');
    await expect(receipt).toHaveText('strict|Beatrice|yes|large|blue|deliver tomorrow');
    expect(await originalName.evaluate(node => node.isConnected)).toBe(true);
  });

  // Reset is a single reducer action. It changes every controlled field while
  // keeping the already submitted immutable receipt intact.
  await interaction(['form-submit-reducer', 'form-reducer-text', 'form-reducer-check', 'form-reducer-choices'], async () => {
    await page.getByRole('button', {name: 'Reset fields'}).click();
    await expect(customer).toHaveValue('Ada');
    await expect(alerts).not.toBeChecked();
    await expect(page.getByRole('radio', {name: 'Small', exact: true})).toBeChecked();
    await expect(color).toHaveValue('red');
    await expect(notes).toHaveValue('initial');
    await expect(receipt).toHaveText('strict|Beatrice|yes|large|blue|deliver tomorrow');
    await expect.poll(() => log(page)).toContain('quote setup Ada|no|small|red');
  });
  await clear();
  await interaction(['form-conditional-reducer', 'form-conditional-effect'], async () => {
    await page.getByRole('button', {name: 'Toggle form'}).click();
    await expect(page.getByRole('form', {name: 'Reducer order'})).toHaveCount(0);
    expect(await originalForm.evaluate(node => node.isConnected)).toBe(false);
    await expect.poll(() => log(page)).toEqual(['quote cleanup Ada|no|small|red']);
    await clear();
    await page.getByRole('button', {name: 'Toggle form'}).click();
    await expect(submissions).toHaveText('0');
    await expect(receipt).toHaveText('none');
    await expect(customer).toHaveValue('Ada');
    await expect(page.getByTestId('form-policy')).toHaveText('strict');
    await expect(page.getByTestId('form-valid')).toHaveText('name too short');
    await expect.poll(() => log(page)).toContain('quote setup Ada|no|small|red');
  });
  await originalForm.dispose();
  await originalName.dispose();
});
