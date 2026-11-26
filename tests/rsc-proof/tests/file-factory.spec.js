import {expect,test} from '@playwright/test';

for (const empty of [false,true]) test('Java-only File factory copies bytes and preserves native normalization: ' + empty, async ({page},info) => {
  const errors=[];
  page.on('pageerror',error=>errors.push(error.message));
  page.on('console',message=>{if(['error','warning'].includes(message.type()))errors.push(message.text());});
  await page.goto('/?mode=file&side='+info.project.name+'&request=alpha');
  await expect(page.getByTestId('file-name')).toHaveText('report<&>.bin');
  await page.getByRole('button',{name:empty?'Create empty file':'Create file from bytes',exact:true}).click();
  await expect(page.getByTestId('file-name')).toHaveText(empty?'':'\ufffdreport.bin');
  await expect(page.getByTestId('file-type')).toHaveText(empty?'':'text/plain');
  await expect(page.getByTestId('file-size')).toHaveText(empty?'0':'4');
  await expect(page.getByTestId('file-modified')).toHaveText(empty?'-9007199254740991':'-123');
  await expect(page.getByTestId('file-identity')).toHaveText('changed');
  await page.getByRole('button',{name:'Read file bytes',exact:true}).click();
  await expect(page.getByTestId('file-result')).toHaveText(empty
    ? ';fresh=true;again=;limited=false'
    : '0,255,128,65;fresh=true;again=0,255,128,65;limited=true');
  await page.getByRole('button',{name:'Rerender Flight props',exact:true}).click();
  await expect(page.getByTestId('file-modified')).toHaveText(empty?'-9007199254740991':'-123');
  expect(errors).toEqual([]);
});
