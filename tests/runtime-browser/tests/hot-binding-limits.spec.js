import {test,expect} from '@playwright/test';

const click=(page,label)=>page.evaluate(label=>globalThis.hotRetainedClick(label),label);
const clear=page=>page.evaluate(()=>{globalThis.hotLimitEvents=[];});
const events=page=>page.evaluate(()=>globalThis.hotLimitEvents || []);
const capacityMessage='(JavaScript) Error: Hot View binding exceeds 4096 positions for one retained View/root';

test('failed oversized hot binding plans leave the warm owner usable and a smaller retry can publish new positions',async({page})=>{
  const errors=[];
  page.on('pageerror',error=>errors.push(error.message));
  page.on('console',message=>{if(message.type()==='error') errors.push(message.text());});
  await page.goto('/hot?fixture=binding-limits');
  const warm=page.getByTestId('warm-counter').getByTestId('limit-counter');
  await expect(warm).toHaveText('Count 0');
  await click(page,'Count 0');await click(page,'Count 1');
  const node=await warm.elementHandle();
  await expect(warm).toHaveText('Count 2');await clear(page);
  for(let attempt=1;attempt<=2;attempt++) {
    await click(page,'Exceed binding capacity');
    await expect(page.getByTestId('binding-limit-error')).toHaveText(capacityMessage);
    await expect(page.getByTestId('limit-counter')).toHaveCount(1);
    expect(await events(page)).toEqual([]);
    expect(await node.evaluate(value=>value===document.querySelector('[data-testid="warm-counter"] button'))).toBe(true);
    await click(page,'Pulse limit owner');
    await expect(page.getByTestId('limit-pulse')).toHaveText(String(attempt));
    expect(await events(page)).toEqual([]);
  }
  expect(await page.evaluate(()=>globalThis.hotLimitCaught)).toEqual([
    capacityMessage,capacityMessage
  ]);
  await click(page,'Count 2');await expect(warm).toHaveText('Count 3');await clear(page);
  await click(page,'Retry small binding');
  await expect(page.getByTestId('binding-limit-error')).toHaveCount(0);
  await expect(page.getByTestId('small-retry').getByTestId('limit-counter')).toHaveText(['Count 0','Count 0']);
  await expect(warm).toHaveText('Count 3');
  expect(await node.evaluate(value=>value===document.querySelector('[data-testid="warm-counter"] button'))).toBe(true);
  await click(page,'Count 0');
  await expect(page.getByTestId('small-retry').getByTestId('limit-counter')).toHaveText(['Count 1','Count 0']);
  await expect(warm).toHaveText('Count 3');
  expect(errors).toEqual([]);
});

test('closing and remounting the same root id drops bindings while the same static View starts fresh',async({page})=>{
  const errors=[];page.on('pageerror',error=>errors.push(error.message));
  await page.goto('/hot?fixture=binding-limits');
  const counter=page.getByTestId('limit-counter');
  await expect(counter).toHaveText('Count 0');
  await click(page,'Count 0');await click(page,'Count 1');
  const oldNode=await counter.elementHandle();
  await expect(counter).toHaveText('Count 2');
  await page.evaluate(()=>{globalThis.oldLimitRoot=globalThis.__JX_HOT__.roots.get('root');});
  await page.evaluate(()=>globalThis.hotBindingLifecycle('close'));
  await expect(counter).toHaveCount(0);
  expect(await oldNode.evaluate(value=>value.isConnected)).toBe(false);
  expect(await page.evaluate(()=>({closed:globalThis.oldLimitRoot.closed,
    released:globalThis.oldLimitRoot.bindings===null,roots:globalThis.__JX_HOT__.roots.size})))
    .toEqual({closed:true,released:true,roots:0});
  await page.evaluate(()=>globalThis.hotBindingLifecycle('mount'));
  await expect(counter).toHaveText('Count 0');
  expect(await oldNode.evaluate(value=>value===document.querySelector('[data-testid="limit-counter"]'))).toBe(false);
  expect(await page.evaluate(()=>{
    const root=globalThis.__JX_HOT__.roots.get('root');
    globalThis.newLimitRoot=root;
    return root!==globalThis.oldLimitRoot && !root.closed && root.bindings instanceof WeakMap;
  })).toBe(true);
  await page.evaluate(()=>globalThis.hotBindingLifecycle('close-again'));
  expect(await page.evaluate(()=>globalThis.__JX_HOT__.roots.get('root')===globalThis.newLimitRoot)).toBe(true);
  await click(page,'Count 0');await expect(counter).toHaveText('Count 1');await clear(page);
  await click(page,'Pulse limit owner');await expect(page.getByTestId('limit-pulse')).toHaveText('1');
  expect(await events(page)).toEqual([]);
  expect(errors).toEqual([]);
});
