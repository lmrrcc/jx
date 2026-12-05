import {test, expect, log, interaction} from './bench.js';
import {attachDevTools, inspectedLabels} from './devtools.js';

test('state-counter: render snapshots and queued functional updates', async ({page, open}) => {
  await open('state-counter');
  const count = page.getByRole('status');
  await expect(count).toHaveText('0');
  await page.getByRole('button', {name: 'Increment'}).click();
  await expect(count).toHaveText('1');
  await page.getByRole('button', {name: 'Add three'}).click();
  await expect(count).toHaveText('4');
  // Both calls read the same render snapshot, so only one increment is applied.
  await page.getByRole('button', {name: 'Set from snapshot twice'}).click();
  await expect(count).toHaveText('5');
});

test('state-lazy-init: the initializer supplies the first value and is not rerun on update', async ({page, open}) => {
  await open('state-lazy-init');
  await expect(page.getByRole('status')).toHaveText('7');
  // Strict Mode in development calls the initializer twice.
  expect(await log(page)).toEqual(['init', 'init']);
  await page.getByRole('button', {name: 'Increment'}).click();
  await expect(page.getByRole('status')).toHaveText('8');
  expect(await log(page)).toEqual(['init', 'init']);
});

test('callable-state: a function value is stored, not called as an updater', async ({page, open}) => {
  await open('callable-state');
  await expect(page.getByRole('status')).toHaveText('first');
  await page.getByRole('button', {name: 'Replace function'}).click();
  await expect(page.getByRole('status')).toHaveText('second');
});

test('reducer-batch: two dispatches in one event are reduced in order', async ({page, open}) => {
  await open('reducer-batch');
  await expect(page.getByRole('status')).toHaveText('');
  await page.getByRole('button', {name: 'Dispatch a then b'}).click();
  await expect(page.getByRole('status')).toHaveText('ab');
  await page.getByRole('button', {name: 'Dispatch a then b'}).click();
  await expect(page.getByRole('status')).toHaveText('abab');
});

test('effect-cleanup: setup and cleanup on mount, dependency change and unmount', async ({page, open}) => {
  await open('effect-cleanup');
  // Strict Mode in development mounts, cleans up and mounts effects again.
  await interaction('strict-effects', async () => {
    await expect.poll(() => log(page)).toEqual(['setup a', 'cleanup a', 'setup a']);
  });
  await page.getByRole('button', {name: 'Rerender only'}).click();
  await expect(page.getByTestId('renders')).toHaveText('1');
  expect(await log(page)).toEqual(['setup a', 'cleanup a', 'setup a']);
  await page.getByRole('button', {name: 'Change dependency'}).click();
  await expect(page.getByRole('status')).toHaveText('b');
  await expect.poll(() => log(page)).toEqual(['setup a', 'cleanup a', 'setup a', 'cleanup a', 'setup b']);
  await page.getByRole('button', {name: 'Toggle probe'}).click();
  await expect(page.getByRole('status')).toHaveCount(0);
  await expect.poll(() => log(page)).toEqual(['setup a', 'cleanup a', 'setup a', 'cleanup a', 'setup b', 'cleanup b']);
});

test('effect-dependencies: no dependency list runs every commit, an empty list runs once', async ({page, open}) => {
  await open('effect-dependencies');
  const mount = ['always', 'once', 'cleanup always', 'cleanup once', 'always', 'once'];
  await expect.poll(() => log(page)).toEqual(mount);
  await page.getByRole('button', {name: 'Rerender'}).click();
  await expect(page.getByRole('status')).toHaveText('1');
  await expect.poll(() => log(page)).toEqual([...mount, 'cleanup always', 'always']);
});

test('layout-effect-order: layout effects run before passive effects', async ({page, open}) => {
  await open('layout-effect-order');
  await interaction('layout-passive-order', async () => {
    await expect.poll(() => log(page)).toEqual(
      ['layout', 'effect', 'cleanup layout', 'cleanup effect', 'layout', 'effect']);
  });
});

test('batched-updates: two state updates in one event produce one commit', async ({page, open}) => {
  await open('batched-updates');
  await expect.poll(() => log(page)).toEqual(['0,0', '0,0']);
  await page.getByRole('button', {name: 'Update both'}).click();
  await expect(page.getByRole('status')).toHaveText('2');
  await expect.poll(() => log(page)).toEqual(['0,0', '0,0', '1,1']);
});

test('ref-persist: a ref keeps its value and does not schedule a render', async ({page, open}) => {
  await open('ref-persist');
  await page.getByRole('button', {name: 'Bump ref'}).click();
  await page.getByRole('button', {name: 'Bump ref'}).click();
  await expect(page.getByRole('status')).toHaveText('0');
  await page.getByRole('button', {name: 'Render'}).click();
  await expect(page.getByRole('status')).toHaveText('2');
});

test('dom-ref-focus: the element is attached before layout effects and can be read', async ({page, open}) => {
  await open('dom-ref-focus');
  const field = page.getByLabel('Field');
  await expect(field).toBeFocused();
  await field.fill('typed');
  await page.getByRole('button', {name: 'Read field'}).click();
  await expect(page.getByRole('status')).toHaveText('typed');
});

test('context-nested: default, provider, nested override and provider update', async ({page, open}) => {
  await open('context-nested');
  const theme = name => page.locator(`[data-theme-of="${name}"]`);
  await expect(theme('outside')).toHaveText('light');
  await expect(theme('inside')).toHaveText('dark');
  await expect(theme('nested')).toHaveText('fixed');
  await page.getByRole('button', {name: 'Change provider'}).click();
  await expect(theme('inside')).toHaveText('contrast');
  await expect(theme('outside')).toHaveText('light');
  await expect(theme('nested')).toHaveText('fixed');
});

test('memo-recompute: recomputed only when the dependency changes', async ({page, open}) => {
  await open('memo-recompute');
  await expect(page.getByRole('status')).toHaveText('2');
  // Strict Mode in development runs the calculation twice per computation.
  expect(await log(page)).toEqual(['compute 1', 'compute 1']);
  await page.getByRole('button', {name: 'Unrelated render'}).click();
  await expect(page.getByTestId('noise')).toHaveText('1');
  expect(await log(page)).toEqual(['compute 1', 'compute 1']);
  await page.getByRole('button', {name: 'Change dependency'}).click();
  await expect(page.getByRole('status')).toHaveText('4');
  expect(await log(page)).toEqual(['compute 1', 'compute 1', 'compute 2', 'compute 2']);
});

test('callback-identity: stable until a dependency changes', async ({page, open}) => {
  await open('callback-identity');
  await page.getByRole('button', {name: 'Unrelated render'}).click();
  await expect(page.getByRole('status')).toHaveText('1');
  await expect(page.getByTestId('stable')).toHaveText('same');
  await expect(page.getByTestId('dependent')).toHaveText('same');
  await page.getByRole('button', {name: 'Change dependency'}).click();
  await expect(page.getByTestId('dependent')).toHaveText('changed');
  await expect(page.getByTestId('stable')).toHaveText('same');
});

test('use-id: ids are unique per instance and link label to input', async ({page, open}) => {
  await open('use-id');
  const ids = await page.locator('input').evaluateAll(inputs => inputs.map(input => input.id));
  expect(ids).toHaveLength(2);
  expect(ids[0]).not.toEqual('');
  expect(ids[0]).not.toEqual(ids[1]);
  await page.getByText('Second').click();
  await expect(page.getByLabel('Second')).toBeFocused();
  await page.getByText('First').click();
  await expect(page.getByLabel('First')).toBeFocused();
});

test('external-store: follows a store React does not own and unsubscribes on unmount', async ({page, open}) => {
  await open('external-store');
  await expect(page.getByRole('status')).toHaveText('0');
  await page.getByRole('button', {name: 'Change store'}).click();
  await expect(page.getByRole('status')).toHaveText('1');
  const subscribed = await log(page);
  expect(subscribed.at(-1)).toEqual('subscribe');
  await page.getByRole('button', {name: 'Toggle reader'}).click();
  await expect(page.getByRole('status')).toHaveCount(0);
  await expect.poll(() => log(page)).toEqual([...subscribed, 'unsubscribe']);
  await page.getByRole('button', {name: 'Change store'}).click();
  await page.getByRole('button', {name: 'Toggle reader'}).click();
  await expect(page.getByRole('status')).toHaveText('2');
});

test('error-boundary: a render error shows the fallback and siblings survive', async ({page, open}) => {
  await open('error-boundary', {expectErrors: true});
  await page.getByRole('button', {name: 'Explode'}).click();
  await expect(page.getByRole('alert')).toHaveText('failed: render exploded');
  await expect(page.getByTestId('sibling')).toHaveText('sibling');
  await expect(page.getByRole('button', {name: 'Explode'})).toHaveCount(0);
});

test('layout-effect-dependencies: a layout effect reruns only when its dependency changes', async ({page, open}) => {
  await open('layout-effect-dependencies');
  const mount = ['layout 1', 'cleanup 1', 'layout 1'];
  await expect.poll(() => log(page)).toEqual(mount);
  await page.getByRole('button', {name: 'Unrelated render'}).click();
  await expect(page.getByRole('status')).toHaveText('1');
  expect(await log(page)).toEqual(mount);
  await page.getByRole('button', {name: 'Change dependency'}).click();
  await expect.poll(() => log(page)).toEqual([...mount, 'cleanup 1', 'layout 2']);
});

test('create-ref: a ref object created outside a component attaches to an element', async ({page, open}) => {
  await open('create-ref');
  await page.getByRole('button', {name: 'Focus field'}).click();
  await expect(page.getByLabel('Created')).toBeFocused();
});

test('imperative-handle: a component exposes chosen methods instead of its DOM node', async ({page, open}) => {
  await open('imperative-handle');
  await page.getByRole('button', {name: 'Fill through handle'}).click();
  await expect(page.getByLabel('Inner')).toHaveValue('filled');
  await expect(page.getByLabel('Inner')).toBeFocused();
  // The value is read back through the handle, not from the node.
  await expect(page.getByRole('status')).toHaveText('filled');
});

test('forward-ref: a ref passes through a component to its element', async ({page, open}) => {
  await open('forward-ref');
  await page.getByRole('button', {name: 'Focus field'}).click();
  await expect(page.getByLabel('Forwarded')).toBeFocused();
});

test('ref-as-prop: a function component receives ref as an ordinary prop', async ({page, open}) => {
  await open('ref-as-prop');
  await page.getByRole('button', {name: 'Focus field'}).click();
  await expect(page.getByLabel('Direct')).toBeFocused();
});

test('ref-callback: a callback ref gets the node and its cleanup runs on removal', async ({page, open}) => {
  await open('ref-callback');
  // Strict Mode in development attaches, detaches and attaches again.
  await expect.poll(() => log(page)).toEqual(['attach P', 'detach', 'attach P']);
  // A stable callback is not detached and attached again by a rerender.
  await page.getByRole('button', {name: 'Rerender'}).click();
  await expect(page.getByTestId('ticks')).toHaveText('1');
  expect(await log(page)).toEqual(['attach P', 'detach', 'attach P']);
  await page.getByRole('button', {name: 'Remove node'}).click();
  await expect.poll(() => log(page)).toEqual(['attach P', 'detach', 'attach P', 'detach']);
});

test('reducer-lazy-init: the initializer computes the first reducer state once per mount', async ({page, open}) => {
  await open('reducer-lazy-init');
  await expect(page.getByRole('status')).toHaveText('10');
  // Strict Mode in development calls the initializer twice.
  expect(await log(page)).toEqual(['init', 'init']);
  await page.getByRole('button', {name: 'Increment'}).click();
  await expect(page.getByRole('status')).toHaveText('11');
  expect(await log(page)).toEqual(['init', 'init']);
});

test('strict-nested: a nested StrictMode checks its children only', async ({page, open}) => {
  await open('strict-nested');
  // Only the nested part renders twice. React does not repeat the effects of a nested
  // StrictMode that mounts together with a parent outside Strict Mode.
  const mount = ['render plain', 'render checked', 'render checked', 'plain setup', 'checked setup'];
  await expect.poll(() => log(page)).toEqual(mount);
  await page.getByRole('button', {name: 'Show late'}).click();
  // A StrictMode subtree that mounts later also repeats its effects.
  await expect.poll(() => log(page)).toEqual([...mount, 'render plain', 'render checked', 'render checked',
    'render late', 'render late', 'late setup', 'late cleanup', 'late setup']);
});

test('insertion-effect: insertion effects run before layout and passive effects', async ({page, open}) => {
  await open('insertion-effect');
  await expect.poll(async () => (await log(page)).slice(0, 3)).toEqual(['insertion', 'layout', 'effect']);
});

test('effect-event: an effect event reads the latest values without re-running the effect', async ({page, open}) => {
  await open('effect-event');
  const mount = ['connected a light', 'disconnected a', 'connected a light'];
  await expect.poll(() => log(page)).toEqual(mount);
  await page.getByRole('button', {name: 'Change theme'}).click();
  await expect(page.getByRole('status')).toHaveText('a dark');
  expect(await log(page)).toEqual(mount);
  await page.getByRole('button', {name: 'Change room'}).click();
  await expect.poll(() => log(page)).toEqual([...mount, 'disconnected a', 'connected b dark']);
});

test('debug-value: a hook labelled with useDebugValue behaves like the plain hook', async ({page, open}) => {
  await attachDevTools(page);
  await open('debug-value');
  const configured = () => page.evaluate(() => Object.getOwnPropertyDescriptor(Error, 'stackTraceLimit'));
  const inspectValue = async value => {
    const before = await configured();
    expect(await inspectedLabels(page, '[role="status"]', '')).toEqual(['plain: ' + value, 'value: ' + value]);
    expect(await configured()).toEqual(before);
  };
  expect(await page.evaluate(() => Error.stackTraceLimit === __benchInitialStackLimit)).toBe(true);
  await expect(page.getByRole('status')).toHaveText('1');
  await inspectValue(1);
  await page.getByRole('button', {name: 'Increment', exact: true}).click();
  await expect(page.getByRole('status')).toHaveText('2');
  await inspectValue(2);

  // Preserve a host's larger bound. React itself writes stackTraceLimit while
  // creating development elements, so a read-only property is not supported by
  // the native oracle and cannot establish a JX compatibility requirement.
  await page.evaluate(() => { Error.stackTraceLimit = 512; });
  await inspectValue(2);
  await page.getByRole('button', {name: 'Increment', exact: true}).click();
  await expect(page.getByRole('status')).toHaveText('3');
  await inspectValue(3);
  expect((await configured()).value).toBe(512);
  expect((await configured()).writable).toBe(true);

  // Opting out of V8 stacks must leave ordinary rendering usable. These branches
  // make no inspection-label claim without usable stack traces.
  await page.evaluate(() => Object.defineProperty(Error, 'stackTraceLimit', {value: 0, writable: true}));
  await page.getByRole('button', {name: 'Increment', exact: true}).click();
  await expect(page.getByRole('status')).toHaveText('4');
  expect((await configured()).value).toBe(0);
  await page.evaluate(() => { Error.stackTraceLimit = __benchInitialStackLimit; });
});

test('profiler: onRender reports the mount and each update', async ({page, open}) => {
  await open('profiler');
  await expect.poll(async () => (await log(page))[0]).toEqual('bench mount');
  await page.getByRole('button', {name: 'Update'}).click();
  await expect(page.getByRole('status')).toHaveText('1');
  await expect.poll(async () => (await log(page)).at(-1)).toEqual('bench update');
});

test('transition-pending: useTransition reports pending while an async action runs', async ({page, open}) => {
  await open('transition-pending');
  await expect(page.getByRole('status')).toHaveText('idle');
  await page.getByRole('button', {name: 'Start'}).click();
  await expect(page.getByRole('status')).toHaveText('pending');
  await page.waitForTimeout(250);
  await expect(page.getByRole('status')).toHaveText('pending');
  await page.getByRole('button', {name: 'Finish'}).click();
  await expect(page.getByRole('status')).toHaveText('done');
});

test('start-transition: a standalone transition update is applied with the urgent one', async ({page, open}) => {
  await open('start-transition');
  await page.getByRole('button', {name: 'Switch tab'}).click();
  await expect(page.getByRole('status')).toHaveText('second 1');
});

test('deferred-value: the initial value renders first, then the real value', async ({page, open}) => {
  await open('deferred-value');
  await expect(page.getByRole('status')).toHaveText('ready');
  const first = await log(page);
  expect(first[0]).toEqual('initial');
  expect(first.at(-1)).toEqual('ready');
  await page.getByRole('button', {name: 'Change'}).click();
  await expect(page.getByRole('status')).toHaveText('changed');
});

test('transition-promise: an async function as action keeps the transition pending until it ends', async ({page, open}) => {
  await open('transition-promise');
  await interaction('async-transition', async () => {
    await expect(page.getByRole('status')).toHaveText('idle none');
    await page.getByRole('button', {name: 'Start'}).click();
    await expect(page.getByRole('status')).toHaveText('pending');
    // Still pending a moment later: the transition lasts until the function ends.
    await page.waitForTimeout(250);
    await expect(page.getByRole('status')).toHaveText('pending');
    await page.getByRole('button', {name: 'Finish'}).click();
    await expect(page.getByRole('status')).toHaveText('started done');
  });
});

test('async-function: an async function starts at once, suspends at await and catches a rejection', async ({page, open}) => {
  await open('async-function');
  const lines = () => page.getByRole('listitem').allTextContents();
  await page.getByRole('button', {name: 'Run'}).click();
  await expect.poll(lines).toEqual(['start', 'returned']);
  await page.getByRole('button', {name: 'Release'}).click();
  await expect.poll(lines).toEqual(['start', 'returned', 'first one']);
  await page.getByRole('button', {name: 'Fail'}).click();
  await expect.poll(lines).toEqual(['start', 'returned', 'first one', 'caught broken', 'finished']);
});

test('use-promise: use suspends on a promise, reads context, and may be conditional', async ({page, open}) => {
  await open('use-promise');
  await expect(page.getByRole('status')).toHaveText('loading');
  await page.getByRole('button', {name: 'Resolve'}).click();
  await expect(page.getByRole('status')).toHaveText('loaded bright');
});

test('optimistic: the optimistic value shows during the action, then the confirmed one', async ({page, open}) => {
  await open('optimistic');
  await expect(page.getByRole('status')).toHaveText('saved');
  await page.getByRole('button', {name: 'Send'}).click();
  await expect(page.getByRole('status')).toHaveText('sending');
  await page.getByRole('button', {name: 'Settle'}).click();
  await expect(page.getByRole('status')).toHaveText('confirmed');
});

test('action-state: a form action receives the previous state and the form data', async ({page, open}) => {
  await open('action-state');
  await expect(page.getByRole('status')).toHaveText('0');
  await page.getByRole('button', {name: 'Add'}).click();
  await expect(page.getByRole('status')).toHaveText('2');
  await page.getByLabel('Step').fill('5');
  await page.getByRole('button', {name: 'Add'}).click();
  await expect(page.getByRole('status')).toHaveText('7');
});
