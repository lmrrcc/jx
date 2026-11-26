import {expect, test} from '@playwright/test';

for (const [kind, millis] of Object.entries({epoch:'0', before:'-1', max:'8640000000000000', min:'-8640000000000000'})) {
  test('typed Flight Date preserves exact milliseconds and immutable Java identity: ' + kind, async ({page}, info) => {
    const errors = [];
    page.on('pageerror', error => errors.push(error.message));
    page.on('console', message => { if (['error', 'warning'].includes(message.type())) errors.push(message.text()); });
    await page.goto('/?mode=date&side=' + info.project.name + '&request=alpha&date=' + kind);
    await expect.poll(async () => ({visible: await page.getByRole('heading', {name:'Typed Flight date'}).isVisible(), errors}))
      .toEqual({visible:true, errors:[]});
    await expect(page.getByTestId('date-label')).toHaveText('alpha');
    await expect(page.getByTestId('date-millis')).toHaveText(millis);
    const retained = await page.getByTestId('date-label').elementHandle();
    await page.getByRole('button', {name:'Rerender Flight props', exact:true}).click();
    await expect(page.getByTestId('flight-props-pulse')).toHaveText('1');
    await expect(page.getByTestId('date-identity')).toHaveText('same');
    await page.getByRole('button', {name:'Rerender date', exact:true}).click();
    await expect(page.getByTestId('date-pulse')).toHaveText('1');
    await expect(page.getByTestId('date-millis')).toHaveText(millis);
    await page.getByRole('button', {name:'Rerender Flight props', exact:true}).click();
    await expect(page.getByTestId('flight-props-pulse')).toHaveText('2');
    await expect(page.getByTestId('date-identity')).toHaveText('same');
    expect(await retained.evaluate(node => node === document.querySelector('[data-testid="date-label"]'))).toBe(true);
    expect(await page.evaluate(() => globalThis.__rscCaught)).toEqual([]);
    expect(errors).toEqual([]);
  });
}
