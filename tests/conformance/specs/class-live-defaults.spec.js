import {test,expect,log} from './bench.js';

test('class-live-defaults: replacing native defaults preserves class identity and distinguishes unresolved from retained resolved inputs',async ({page,open}) => {
  await open('class-live-defaults');
  const ids=['normal-fresh','normal-raw','normal-resolved','pure-fresh','pure-raw','pure-resolved'];
  const click=name => page.getByRole('button',{name,exact:true}).click();
  const output=id => page.getByTestId(id).locator('output');
  const nodes=[];
  try {
    for(const id of ids) {
      await expect(output(id)).toHaveText('first|0|first|first');
      nodes.push(await page.getByTestId(id).elementHandle());
    }
    const before=(await log(page)).length;
    await click('Replace live defaults');
    await page.evaluate(() => new Promise(requestAnimationFrame));
    for(const id of ids) await expect(output(id)).toHaveText('first|0|first|first');
    expect((await log(page)).slice(before)).toEqual([]);
    for(const id of ids) {
      await click('Increment '+id);
      const value=id.endsWith('resolved') ? 'first' : 'second';
      await expect(output(id)).toHaveText(value+'|1|'+value+'|first');
    }
    await click('Pulse live parent');
    await expect(page.getByTestId('live-pulse')).toHaveText('1');
    await click('Remove live defaults');
    for(const id of ids) {
      await click('Force '+id);
      const value=id.endsWith('resolved') ? 'first' : 'undefined';
      await expect(output(id)).toHaveText(value+'|1|'+value+'|first');
    }
    await click('Use explicit null live props');
    for(const id of ['normal-fresh','pure-fresh']) await expect(output(id)).toHaveText('null|1|null|first');
    await click('Restore live defaults');
    for(const id of ids) {
      await click('Force '+id);
      const value=id.endsWith('resolved') ? 'first' : id.endsWith('fresh') ? 'null' : 'third';
      await expect(output(id)).toHaveText(value+'|1|'+value+'|first');
    }
    await click('Try locked default assignment');
    await expect(page.getByTestId('live-failure')).toHaveText('rejected:third:third');
    for(let index=0;index<ids.length;index++)
      expect(await page.getByTestId(ids[index]).evaluate((node,old) => node===old,nodes[index])).toBe(true);
  } finally {
    await Promise.all(nodes.filter(Boolean).map(node => node.dispose()));
  }
});
