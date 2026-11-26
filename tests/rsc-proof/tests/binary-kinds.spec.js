import {expect,test} from '@playwright/test';

const kinds=[['INT8_ARRAY',1],['UINT8_CLAMPED_ARRAY',1],['INT16_ARRAY',2],['UINT16_ARRAY',2],
  ['INT32_ARRAY',4],['UINT32_ARRAY',4],['FLOAT32_ARRAY',4],['FLOAT64_ARRAY',8],
  ['BIGINT64_ARRAY',8],['BIGUINT64_ARRAY',8],['DATA_VIEW',0]];
test('Flight retains every declared binary kind, raw bits and aliases across Java and native React',async({page},info)=>{
  const errors=[];
  page.on('pageerror',error=>errors.push(error.message));
  page.on('console',message=>{if(['error','warning'].includes(message.type()))errors.push(message.text());});
  await page.goto('/?mode=binary-kinds&side='+info.project.name);
  await expect(page.getByRole('heading',{name:'Typed Flight binary kinds',exact:true})).toBeVisible();
  for(const [kind,width] of kinds){
    const bytes=Array.from({length:width===0?5:width*2},(_,index)=>(index*37+128)&255);
    await expect(page.getByTestId('binary-bytes-'+kind)).toHaveText(bytes.join(','));
    await expect(page.getByTestId('binary-alias-'+kind)).toHaveText(bytes.join(','));
    await expect(page.getByTestId('binary-identity-'+kind)).toHaveText('alias:stable');
  }
  await page.getByRole('button',{name:'Mutate all binary spans',exact:true}).click();
  await expect(page.getByTestId('binary-kinds-pulse')).toHaveText('1');
  await page.getByRole('button',{name:'Rerender Flight props',exact:true}).click();
  await expect(page.getByTestId('flight-props-pulse')).toHaveText('1');
  for(const [kind,width] of kinds){
    const bytes=Array.from({length:width===0?5:width*2},(_,index)=>index===0?42:(index*37+128)&255);
    await expect(page.getByTestId('binary-bytes-'+kind)).toHaveText(bytes.join(','));
    await expect(page.getByTestId('binary-alias-'+kind)).toHaveText(bytes.join(','));
    await expect(page.getByTestId('binary-identity-'+kind)).toHaveText('alias:stable');
  }
  expect(errors).toEqual([]);
});
