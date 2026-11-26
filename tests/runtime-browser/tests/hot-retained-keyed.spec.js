import {test,expect} from '@playwright/test';

const click = (page,label) => page.evaluate(label=>globalThis.hotRetainedClick(label),label);
const clear = page => page.evaluate(()=>{globalThis.hotKeyedEvents=[];});
const events = page => page.evaluate(()=>globalThis.hotKeyedEvents || []);

for (const reference of [true,false]) {
  test(`${reference?'React':'JX'} retained keyed siblings skip renders when their positions change`,async({page})=>{
    const errors=[];
    page.on('pageerror',error=>errors.push(error.message));
    page.on('console',message=>{if(message.type()==='error') errors.push(message.text());});
    await page.goto('/hot?fixture=retained-keyed'+(reference?'&reference=1':''));
    const children=page.locator('[data-testid^="keyed-child-"]');
    await expect(children).toHaveText(['a:0','b:0']);
    await click(page,'a:0');await click(page,'b:0');await click(page,'b:1');
    await expect(children).toHaveText(['a:1','b:2']);
    const first=await page.getByTestId('keyed-child-a').elementHandle();
    const second=await page.getByTestId('keyed-child-b').elementHandle();
    await clear(page);
    await click(page,'Pulse keyed owner');
    await expect(page.getByTestId('keyed-owner-pulse')).toHaveText('1');
    expect(await events(page)).toEqual([]);
    for(const expected of [['b:2','a:1'],['a:1','b:2']]) {
      await click(page,'Reverse keyed siblings');
      await expect(children).toHaveText(expected);
      expect(await events(page)).toEqual([]);
      expect(await first.evaluate(value=>value===document.querySelector('[data-testid="keyed-child-a"]'))).toBe(true);
      expect(await second.evaluate(value=>value===document.querySelector('[data-testid="keyed-child-b"]'))).toBe(true);
    }
    expect(errors).toEqual([]);
  });
}
