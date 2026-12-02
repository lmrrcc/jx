import {test, expect, log} from './bench.js';

async function observeNative(page) {
  await page.evaluate(() => {
    const start = document.startViewTransition.bind(document);
    globalThis.__nativeTransitions = [];
    document.startViewTransition = options => {
      const transition = start(options);
      globalThis.__nativeTransitions.push(transition);
      return transition;
    };
  });
}
async function skipNative(page) {
  await page.evaluate(async () => {
    const transition = globalThis.__nativeTransitions.at(-1);
    transition.skipTransition();
    await transition.finished;
  });
}

test('view-transition-lifecycle: callbacks observe native typed classes, refs and owned animation settlement', async ({page, open}) => {
  await open('view-transition-lifecycle');
  await observeNative(page);
  expect(await log(page)).toEqual([]);
  await page.getByRole('button', {name: 'Inspect transition ref'}).click();
  expect(await log(page)).toEqual(['attached:true']);
  const status = await page.getByRole('status').elementHandle();
  await page.getByRole('button', {name: 'Update transition', exact: true}).click();
  await expect(page.getByRole('status')).toHaveText('value 1');
  await expect.poll(() => log(page)).toContain('update:forward,accent:lifecycle:ref=true:z=7:opacity=0.75');
  await expect.poll(() => log(page)).toContain('update:ready=true');
  expect(await log(page)).toContain('update:listed=true');
  expect(await log(page)).toContain('parts:21:22:23');
  expect(await log(page)).toContain('update:paused=paused');
  expect(await page.evaluate(() => {
    const animation = document.getAnimations().find(animation => animation.id === 'update-owned');
    const effect = animation.effect;
    return {timing: effect.getTiming(), composite: effect.composite,
      frames: effect.getKeyframes().map(({offset, easing, composite, opacity, transform}) => ({offset, easing, composite, opacity, transform}))};
  })).toEqual({
    timing: {duration: 60000, delay: 7, endDelay: -3, iterations: 2, iterationStart: 0.25, direction: 'alternate', fill: 'both', easing: 'ease-in'},
    composite: 'add', frames: [
      {offset: 0, easing: 'linear', composite: 'replace', opacity: '0.2', transform: 'translateX(0px)'},
      {offset: 1, easing: 'linear', composite: 'replace', opacity: '0.9', transform: 'translateX(1px)'}]
  });
  expect(await page.getByRole('status').evaluate((node, previous) => node === previous, status)).toBe(true);
  await page.getByRole('button', {name: 'Finish owned animation'}).click();
  await expect.poll(() => log(page)).toContain('update:finished=true');
  await page.getByRole('button', {name: 'Reverse owned animation'}).click();
  await expect.poll(() => log(page)).toContain('reversed:running');
  await skipNative(page);
  await expect.poll(() => log(page)).toContain('update:cleanup');
  await expect.poll(() => log(page)).toContain('reverse-cancelled=true');
  await page.getByRole('button', {name: 'Fallback update', exact: true}).click();
  await expect(page.getByRole('status')).toHaveText('value 2');
  await expect.poll(() => log(page)).toContain('update::lifecycle:ref=true:z=9:opacity=1');
  await skipNative(page);
  await expect.poll(async () => (await log(page)).filter(entry => entry === 'update:cleanup').length).toBe(2);
  await page.getByRole('button', {name: 'Exit transition', exact: true}).click();
  await expect(page.getByRole('status')).toHaveCount(0);
  await expect.poll(() => log(page)).toContain('exit::lifecycle:ref=false:z=9:opacity=1');
  await expect.poll(() => log(page)).toContain('exit:ready=true');
  await page.getByRole('button', {name: 'Cancel owned animation'}).click();
  await expect.poll(() => log(page)).toContain('exit:cancelled=true');
  await skipNative(page);
  await expect.poll(() => log(page)).toContain('exit:cleanup');
  await page.getByRole('button', {name: 'Inspect transition ref'}).click();
  expect((await log(page)).at(-1)).toBe('attached:false');
  await page.getByRole('button', {name: 'Enter transition', exact: true}).click();
  await expect.poll(() => log(page)).toContain('enter:forward,accent:lifecycle:ref=true:z=7:opacity=0.75');
  await expect.poll(() => log(page)).toContain('enter:ready=true');
  expect(await log(page)).toContain('enter:listed=true');
  await skipNative(page);
  await expect.poll(() => log(page)).toContain('enter:cleanup');
  await expect.poll(() => log(page)).toContain('enter:cancelled=true');
  const events = await log(page);
  expect(events.filter(entry => entry.endsWith(':cleanup'))).toEqual(['update:cleanup', 'update:cleanup', 'exit:cleanup', 'enter:cleanup']);
  await page.evaluate(() => { document.startViewTransition = undefined; });
  await page.getByRole('button', {name: 'Update transition', exact: true}).click();
  await expect(page.getByRole('status')).toHaveText('value 3');
  expect(await log(page)).toEqual(events);
  await status.dispose();
});

test('view-transition-shared: object identity names pair keyed boundaries and none overrides a matching type', async ({page, open}) => {
  await open('view-transition-shared');
  await observeNative(page);
  const oldNode = await page.getByRole('status').elementHandle();
  await page.getByRole('button', {name: 'Move shared card'}).click();
  await expect(page.getByRole('status')).toHaveText('right');
  // Pinned React preserves object identity but its public pseudo helper uses the raw
  // object's string, while the DOM receives an escaped/generated CSS name. Record that
  // native limitation; inspect actual public Animation effects to prove the class mapping.
  await expect.poll(() => log(page)).toEqual(['share:left:token=true:types=move:z=auto:parts=true']);
  await expect.poll(() => page.evaluate(() => document.getAnimations().some(animation => {
    const effect = animation.effect;
    return effect?.pseudoElement?.startsWith('::view-transition-group(')
      && getComputedStyle(effect.target, effect.pseudoElement).getPropertyValue('z-index') === '11';
  }))).toBe(true);
  expect(await page.getByRole('status').evaluate((node, previous) => node === previous, oldNode)).toBe(false);
  await skipNative(page);
  await expect.poll(() => log(page)).toEqual(['share:left:token=true:types=move:z=auto:parts=true', 'share-cleanup:left']);
  await page.getByRole('button', {name: 'Suppress shared animation'}).click();
  await page.getByRole('button', {name: 'Move shared card'}).click();
  await expect(page.getByRole('status')).toHaveText('left');
  await skipNative(page);
  expect(await log(page)).toEqual(['share:left:token=true:types=move:z=auto:parts=true', 'share-cleanup:left']);
  await oldNode.dispose();
});

test('view-transition-errors: original callback and cleanup errors reach the browser rejection handler once', async ({page, open}) => {
  await open('view-transition-errors');
  await observeNative(page);
  await page.getByRole('button', {name: 'Throw in callback'}).click();
  await expect(page.getByRole('status')).toHaveText('1');
  await expect.poll(() => log(page)).toEqual(['error-callback:1', 'original-error:transition-marker']);
  await skipNative(page);
  await page.getByRole('button', {name: 'Throw in cleanup'}).click();
  await expect(page.getByRole('status')).toHaveText('2');
  await expect.poll(() => log(page)).toEqual(['error-callback:1', 'original-error:transition-marker', 'error-callback:2']);
  await skipNative(page);
  await expect.poll(() => log(page)).toEqual(['error-callback:1', 'original-error:transition-marker', 'error-callback:2', 'error-cleanup', 'original-error:transition-marker']);
});
