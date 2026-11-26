import {test,expect} from '@playwright/test';

const click = (page,label) => page.evaluate(label=>globalThis.hotRetainedClick(label),label);
const clear = page => page.evaluate(()=>{globalThis.hotRetainedEvents=[];});
const events = page => page.evaluate(()=>globalThis.hotRetainedEvents || []);
for (const reference of [true,false]) {
  const name = reference?'React':'JX';
  test(name+' new retained child created while hidden skips two pulses and reconnects with the same state/node',async({page})=>{
    const errors=[];page.on('pageerror',e=>errors.push(e.message));
    await page.goto('/hot?fixture=retained-lifecycle&scenario=hidden'+(reference?'&reference=1':''));
    const child=page.getByTestId('lifecycle-child');
    await expect(child).toHaveText('0:0');
    await click(page,'0:0');await click(page,'0:1');
    await expect(child).toHaveText('0:2');
    const node=await child.elementHandle();
    await click(page,'Hide retained activity');await expect(child).toBeHidden();
    await clear(page);
    await click(page,'Replace hidden memo');
    await expect(page.getByTestId('hidden-owner-value')).toHaveText('1:0');
    await expect(child).toHaveText('1:2');
    expect((await events(page)).filter(value=>value.startsWith('child:render:'))).not.toEqual([]);
    expect((await events(page)).filter(value=>value.startsWith('child:layout:'))).toEqual([]);
    await clear(page);
    for(const pulse of [1,2]) {
      await click(page,'Pulse hidden owner');
      await expect(page.getByTestId('hidden-owner-value')).toHaveText('1:'+pulse);
    }
    expect((await events(page)).filter(value=>value.startsWith('child:'))).toEqual([]);
    await click(page,'Show retained activity');await expect(child).toBeVisible();
    await expect(child).toHaveText('1:2');
    expect(await node.evaluate(value=>value===document.querySelector('[data-testid="lifecycle-child"]'))).toBe(true);
    expect(errors).toEqual([]);
  });
  test(name+' a completed native description from an abandoned render can be mounted later without abandoned effects',async({page})=>{
    const errors=[];page.on('pageerror',e=>errors.push(e.message));
    await page.goto('/hot?fixture=retained-lifecycle&scenario=aborted'+(reference?'&reference=1':''));
    await expect(page.getByTestId('aborted-idle')).toHaveText('idle');await clear(page);
    await click(page,'Start retained transition');
    expect((await events(page)).filter(value=>value.startsWith('child:render:'))).not.toEqual([]);
    expect(await events(page)).toContain('gate:render');
    expect((await events(page)).filter(value=>value.startsWith('child:layout:'))).toEqual([]);
    await expect(page.getByTestId('aborted-idle')).toHaveText('idle');
    await expect(page.getByTestId('lifecycle-child')).toHaveCount(0);
    await click(page,'Cancel retained transition');await click(page,'Release retained gate');
    await expect(page.getByTestId('lifecycle-child')).toHaveCount(0);
    expect((await events(page)).filter(value=>value.startsWith('child:layout:'))).toEqual([]);
    await click(page,'Mount retained value');
    const child=page.getByTestId('lifecycle-child');await expect(child).toHaveText('7:0');
    await expect(page.getByTestId('released-gate')).toHaveText('released');
    expect((await events(page)).filter(value=>value.startsWith('child:layout:'))).not.toEqual([]);
    await click(page,'7:0');await expect(child).toHaveText('7:1');
    const node=await child.elementHandle();await clear(page);
    await click(page,'Pulse retained owner');await expect(page.getByTestId('retained-pulse')).toHaveText('1');
    expect((await events(page)).filter(value=>value.startsWith('child:'))).toEqual([]);
    expect(await node.evaluate(value=>value===document.querySelector('[data-testid="lifecycle-child"]'))).toBe(true);
    await expect(child).toHaveText('7:1');expect(errors).toEqual([]);
  });
}
