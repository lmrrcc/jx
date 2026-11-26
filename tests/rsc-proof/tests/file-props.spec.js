import {expect, test} from '@playwright/test';

for (const kind of ['binary', 'empty']) test('typed Flight File preserves explicit metadata and bounded owned bytes: ' + kind, async ({page}, info) => {
  const errors = [];
  page.on('pageerror', error => errors.push(error.message));
  page.on('console', message => { if (['error', 'warning'].includes(message.type())) errors.push(message.text()); });
  await page.goto('/?mode=file&side=' + info.project.name + '&request=alpha&file=' + kind);
  await expect.poll(async () => ({visible: await page.getByRole('heading', {name:'Typed Flight file'}).isVisible(), errors}))
    .toEqual({visible:true,errors:[]});
  const retained = await page.getByTestId('file-label').elementHandle();
  await expect(page.getByTestId('file-name')).toHaveText(kind === 'binary' ? 'report<&>.bin' : '');
  await expect(page.getByTestId('file-type')).toHaveText('application/octet-stream');
  await expect(page.getByTestId('file-size')).toHaveText(kind === 'binary' ? '4' : '0');
  await expect(page.getByTestId('file-modified')).toHaveText('123');
  await expect(page.getByTestId('file-result')).toHaveText('unread');
  await page.getByRole('button', {name: 'Rerender Flight props', exact: true}).click();
  await expect(page.getByTestId('flight-props-pulse')).toHaveText('1');
  await expect(page.getByTestId('file-identity')).toHaveText('same');
  await page.getByRole('button', {name: 'Read file bytes', exact: true}).click();
  await expect(page.getByTestId('file-result')).toHaveText(kind === 'binary'
    ? '0,255,128,65;fresh=true;again=0,255,128,65;limited=true' : ';fresh=true;again=;limited=false');
  await page.getByRole('button', {name: 'Rerender file', exact: true}).click();
  await expect(page.getByTestId('file-pulse')).toHaveText('1');
  await page.getByRole('button', {name: 'Rerender Flight props', exact: true}).click();
  await expect(page.getByTestId('file-identity')).toHaveText('same');
  expect(await retained.evaluate(node => node === document.querySelector('[data-testid="file-label"]'))).toBe(true);
  expect(await page.evaluate(() => globalThis.__rscCaught)).toEqual([]);
  expect(errors).toEqual([]);
});
