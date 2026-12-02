import {test, expect} from './bench.js';

test('drag-effects: real browser drag constrains allowed operations and cancellation', async ({page, open}) => {
  await open('drag-effects');
  // Observation only: the browser creates the actual trusted DragEvents and store.
  // Four phases per attempt keep the trace bounded despite repeated dragover events.
  await page.evaluate(() => {
    globalThis.__dragTrusted = {};
    for (const type of ['dragstart', 'dragover', 'drop', 'dragend']) {
      document.addEventListener(type, event => { globalThis.__dragTrusted[type] = event.isTrusted; });
    }
    document.addEventListener('dragstart', () => {
      globalThis.__dragSetterCalls = {dropEffect: 0, effectAllowed: 0};
      globalThis.__countDragStart = true;
    }, true);
    document.addEventListener('dragstart', () => { globalThis.__countDragStart = false; });
    for (const name of ['dropEffect', 'effectAllowed']) {
      const descriptor = Object.getOwnPropertyDescriptor(DataTransfer.prototype, name);
      Object.defineProperty(DataTransfer.prototype, name, {...descriptor, set(value) {
        if (globalThis.__countDragStart) globalThis.__dragSetterCalls[name]++;
        descriptor.set.call(this, value);
      }});
    }
  });
  const source = page.getByTestId('drag-source'), target = page.getByTestId('drag-target');
  const start = page.getByTestId('drag-start'), over = page.getByTestId('drag-over');
  const drop = page.getByTestId('drag-drop'), end = page.getByTestId('drag-end');
  const prefix = 'initial=uninitialized/none;allowed=none,copy,copyLink,copyMove,link,linkMove,move,all,uninitialized;drop=none,copy,link,move;';
  await page.getByRole('button', {name: 'Inspect unrelated event', exact: true}).click();
  await expect(page.getByTestId('drag-unrelated')).toHaveText('type=click;get=absent/absent;set=true/true');
  const clipboard = await target.evaluate(node => {
    const transfer = new DataTransfer();
    transfer.effectAllowed = 'link'; transfer.dropEffect = 'copy';
    const before = [transfer.effectAllowed, transfer.dropEffect];
    node.dispatchEvent(new ClipboardEvent('paste', {clipboardData: transfer, bubbles: true}));
    return {before, after: [transfer.effectAllowed, transfer.dropEffect]};
  });
  expect(clipboard.after).toEqual(clipboard.before);
  await expect(page.getByTestId('drag-unrelated')).toHaveText('type=paste;get=absent/absent;set=true/true');

  await source.dragTo(target);
  await expect(start).toHaveText(prefix + 'selected=copyMove;prevented=false');
  await expect(over).toHaveText('allowed=copyMove->copyMove;drop=move;data=;prevented=true');
  await expect(drop).toHaveText('allowed=copyMove->copyMove;drop=move;data=drag payload;prevented=true');
  await expect(end).toHaveText('allowed=copyMove;drop=move');
  expect(await page.evaluate(() => globalThis.__dragTrusted)).toEqual({dragstart: true, dragover: true, drop: true, dragend: true});
  expect(await page.evaluate(() => globalThis.__dragSetterCalls)).toEqual({dropEffect: 5, effectAllowed: 10});

  for (const [label, selected, prevented] of [
    ['Copy only, request move', 'copy', true],
    ['Do not accept target', 'copyMove', false]
  ]) {
    await page.getByRole('button', {name: label, exact: true}).click();
    await page.evaluate(() => { globalThis.__dragTrusted = {}; });
    await source.dragTo(target);
    await expect(start).toHaveText(prefix + 'selected=' + selected + ';prevented=false');
    await expect(over).toHaveText('allowed=' + selected + '->' + selected + ';drop=move;data=;prevented=' + prevented);
    await expect(drop).toHaveText('not dropped');
    await expect(end).toHaveText('allowed=' + selected + ';drop=none');
    expect(await page.evaluate(() => globalThis.__dragTrusted)).toEqual({dragstart: true, dragover: true, dragend: true});
    expect(await page.evaluate(() => globalThis.__dragSetterCalls)).toEqual({dropEffect: 5, effectAllowed: 10});
  }

  await page.getByRole('button', {name: 'Cancel drag start', exact: true}).click();
  await page.evaluate(() => { globalThis.__dragTrusted = {}; });
  await source.dragTo(target);
  await expect(start).toHaveText(prefix + 'selected=copyMove;prevented=true');
  await expect(over).toHaveText('not visited');
  await expect(drop).toHaveText('not dropped');
  await expect(end).toHaveText('not ended');
  expect(await page.evaluate(() => globalThis.__dragTrusted)).toEqual({dragstart: true});
  expect(await page.evaluate(() => globalThis.__dragSetterCalls)).toEqual({dropEffect: 5, effectAllowed: 10});
});
