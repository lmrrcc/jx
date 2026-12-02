import {test, expect, log} from './bench.js';

test('event-dispatch: React event phases cancellation and propagation remain native across dispatches', async ({page, open}) => {
  await open('event-dispatch');
  const row = (label, target, {trusted = false, bubbles = true, cancelable = true,
    prevented = false, stopped = false} = {}) => [label, target,
    label.startsWith('parent') ? 'dispatch-parent' : target,
    label.includes('capture') ? 1 : 3, bubbles, cancelable, trusted,
    prevented, prevented, stopped].join(':');
  const clear = () => page.evaluate(() => { globalThis.__benchLog = []; });
  const dispatch = (id, options = {}) => page.locator('#' + id).evaluate((node, init) => {
    const event = new MouseEvent('click', {bubbles: true, cancelable: true, ...init});
    const accepted = node.dispatchEvent(event);
    return {accepted, prevented: event.defaultPrevented};
  }, options);
  const phases = ['parent-capture', 'child-capture', 'child-bubble', 'parent-bubble'];

  // Chrome's real pointer action produces a trusted event; script dispatch does not.
  await page.getByRole('button', {name: 'Plain dispatch', exact: true}).click();
  expect(await log(page)).toEqual(phases.map(phase => row(phase, 'plain', {trusted: true})));
  await clear();
  expect(await dispatch('plain')).toEqual({accepted: true, prevented: false});
  expect(await log(page)).toEqual(phases.map(phase => row(phase, 'plain')));

  await clear();
  expect(await dispatch('stop')).toEqual({accepted: true, prevented: false});
  expect(await log(page)).toEqual([
    ...phases.slice(0, 3).map(phase => row(phase, 'stop')),
    row('child-bubble-stopped', 'stop', {stopped: true})
  ]);
  await clear();
  expect(await dispatch('stop-capture')).toEqual({accepted: true, prevented: false});
  expect(await log(page)).toEqual([
    row('parent-capture', 'stop-capture'), row('child-capture', 'stop-capture'),
    row('child-capture-stopped', 'stop-capture', {stopped: true})
  ]);

  for (const cancelable of [true, false]) {
    await clear();
    expect(await dispatch('prevent', {cancelable})).toEqual({accepted: !cancelable, prevented: cancelable});
    expect(await log(page)).toEqual([
      ...phases.slice(0, 3).map(phase => row(phase, 'prevent', {cancelable})),
      row('child-bubble-prevented', 'prevent', {cancelable, prevented: true}),
      row('parent-bubble', 'prevent', {cancelable, prevented: true})
    ]);
    // React creates separate dispatch objects for capture and bubble. Only a
    // cancelable native event carries prevention from capture into bubble.
    await clear();
    expect(await dispatch('prevent-capture', {cancelable})).toEqual({accepted: !cancelable, prevented: cancelable});
    expect(await log(page)).toEqual([
      row('parent-capture', 'prevent-capture', {cancelable}),
      row('child-capture', 'prevent-capture', {cancelable}),
      row('child-capture-prevented', 'prevent-capture', {cancelable, prevented: true}),
      row('child-bubble', 'prevent-capture', {cancelable, prevented: cancelable}),
      row('parent-bubble', 'prevent-capture', {cancelable, prevented: cancelable})
    ]);
  }

  await clear();
  expect(await dispatch('plain', {bubbles: false})).toEqual({accepted: true, prevented: false});
  expect(await log(page)).toEqual(phases.slice(0, 2).map(phase => row(phase, 'plain', {bubbles: false})));
  await clear();
  expect(await dispatch('plain')).toEqual({accepted: true, prevented: false});
  expect(await log(page)).toEqual(phases.map(phase => row(phase, 'plain')));
});
