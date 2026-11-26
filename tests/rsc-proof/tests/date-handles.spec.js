import {expect, test} from '@playwright/test';

for (const kind of ['epoch','invalid']) test('native Date handles preserve receiving identity and mutable invalid state: ' + kind, async ({page},info) => {
  const errors = [];
  page.on('pageerror', error => errors.push(error.message));
  page.on('console', message => { if (['error','warning'].includes(message.type())) errors.push(message.text()); });
  await page.goto('/?mode=dates&side=' + info.project.name + '&request=alpha&dates=' + kind);
  await expect.poll(async () => ({visible:await page.getByRole('heading',{name:'Native Date identity'}).isVisible(),errors}))
    .toEqual({visible:true,errors:[]});
  await expect(page.getByTestId('dates-first')).toHaveText(kind === 'epoch' ? '0' : 'invalid');
  await expect(page.getByTestId('dates-second')).toHaveText('0');
  await expect(page.getByTestId('dates-distinct')).toHaveText('distinct');
  const node = await page.getByTestId('dates-first').elementHandle();
  await page.getByRole('button',{name:'Rerender Flight props',exact:true}).click();
  await expect(page.getByTestId('flight-props-pulse')).toHaveText('1');
  await expect(page.getByTestId('dates-stable')).toHaveText('same');
  await page.getByRole('button',{name:'Set first date',exact:true}).click();
  await expect(page.getByTestId('dates-first')).toHaveText('1');
  await expect(page.getByTestId('dates-second')).toHaveText('0');
  await page.getByRole('button',{name:'Invalidate first date',exact:true}).click();
  await expect(page.getByTestId('dates-first')).toHaveText('invalid');
  await page.getByRole('button',{name:'Rerender Flight props',exact:true}).click();
  await expect(page.getByTestId('flight-props-pulse')).toHaveText('2');
  await expect(page.getByTestId('dates-first')).toHaveText('invalid');
  await expect(page.getByTestId('dates-stable')).toHaveText('same');
  await page.getByRole('button',{name:'Restore first date',exact:true}).click();
  await expect(page.getByTestId('dates-first')).toHaveText('-1');
  await page.getByRole('button',{name:'Reject finer date precision',exact:true}).click();
  await expect(page.getByTestId('dates-checked')).toHaveText('rejected');
  await expect(page.getByTestId('dates-first')).toHaveText('-1');
  await page.getByRole('button',{name:'Rerender dates',exact:true}).click();
  await expect(page.getByTestId('dates-pulse')).toHaveText('4');
  await expect(page.getByTestId('dates-distinct')).toHaveText('distinct');
  await expect(page.getByTestId('dates-stable')).toHaveText('same');
  expect(await node.evaluate(element => element === document.querySelector('[data-testid="dates-first"]'))).toBe(true);
  expect(await page.evaluate(() => globalThis.__rscCaught)).toEqual([]);
  expect(errors).toEqual([]);
});
