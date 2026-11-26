import {expect,test} from '@playwright/test';

test('Flight binary aliases, mutations and Java copies stay inside the declared span',async({page},info)=>{
  const errors=[];
  page.on('pageerror',error=>errors.push(error.message));
  page.on('console',message=>{if(['error','warning'].includes(message.type()))errors.push(message.text());});
  await page.goto('/?mode=binary&side='+info.project.name);
  await expect(page.getByRole('heading',{name:'Typed Flight binary'})).toBeVisible();
  for(const name of ['first','alias','other','local'])await expect(page.getByTestId('binary-'+name)).toHaveText('255,128,65');
  await expect(page.getByTestId('binary-buffer')).toHaveText('0,255,128,65,90,7');
  await expect(page.getByTestId('binary-kinds')).toHaveText('UINT8_ARRAY:ARRAY_BUFFER');
  await expect(page.getByTestId('binary-identity')).toHaveText('alias:distinct:stable');
  await page.getByRole('button',{name:'Copy binary bytes',exact:true}).click();
  await expect(page.getByTestId('binary-copy')).toHaveText('fresh:0,128,65:255,128,65');
  await expect(page.getByTestId('binary-first')).toHaveText('255,128,65');
  await page.getByRole('button',{name:'Mutate binary span',exact:true}).click();
  await expect(page.getByTestId('binary-first')).toHaveText('255,42,65');
  await expect(page.getByTestId('binary-alias')).toHaveText('255,42,65');
  for(const name of ['other','local'])await expect(page.getByTestId('binary-'+name)).toHaveText('255,128,65');
  await expect(page.getByTestId('binary-buffer')).toHaveText('0,255,128,65,90,7');
  await page.getByRole('button',{name:'Rerender Flight props',exact:true}).click();
  await expect(page.getByTestId('flight-props-pulse')).toHaveText('1');
  await expect(page.getByTestId('binary-identity')).toHaveText('alias:distinct:stable');
  await expect(page.getByTestId('binary-memo')).toHaveText('same');
  await expect(page.getByTestId('binary-first')).toHaveText('255,42,65');
  expect(errors).toEqual([]);
});
