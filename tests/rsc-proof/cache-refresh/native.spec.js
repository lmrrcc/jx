import {test, expect} from '@playwright/test';
import {randomUUID} from 'node:crypto';

for (const mode of [process.env.NODE_ENV || 'development']) {
  test(mode + ': refresh has no public Flight invalidation transport in the pinned build', async ({page, request}) => {
    const errors = []; page.on('pageerror', error => errors.push(error.message));
    page.on('console', message => { if (message.type() === 'error') errors.push(message.text()); });
    const session = randomUUID();
    const state = async () => (await request.get('/state?session=' + session)).json();
    const release = async (side, phase) => {
      const status = await page.evaluate(async ({session, side, phase}) =>
        (await fetch('/release?' + new URLSearchParams({session, side, phase}), {method: 'POST'})).status,
      {session, side, phase});
      expect(status).toBe(204);
    };
    await page.goto('/?' + new URLSearchParams({session, mode}));
    try { await expect(page.getByTestId('pending-a')).toHaveText('pending'); }
    catch (error) { expect(errors, 'page errors before the first Flight shell').toEqual([]); throw error; }
    await expect(page.getByTestId('pending-b')).toHaveText('pending');
    for (const side of ['a', 'b']) {
      await expect(page.getByTestId('client-cache-' + side)).toHaveText('false');
      await expect(page.getByTestId('client-signal-' + side)).toHaveText('null');
    }
    expect(JSON.parse(await page.locator('#public-contract').textContent())).toEqual({version: '19.3.1',
      clientCacheReuses: false, clientSignal: null, publicReader: false, publicBoundary: false});
    const first = await state();
    expect(first.arrivals).toBe(2); expect(first.requests).toHaveLength(2);
    expect(first.requests.every(value => value.same && value.hasSignal && value.aborts === 0
      && value.hostAborts === 0 && !value.finished)).toBe(true);
    expect(first.requests[0].token).not.toBe(first.requests[1].token);
    const nodeA = await page.getByTestId('count-a').elementHandle();
    const nodeB = await page.getByTestId('token-b').elementHandle();
    await page.getByTestId('count-a').click();
    await expect(page.getByTestId('count-a')).toHaveText('1');
    // Flush the actual native hook update. No user-space refetch is installed.
    await page.evaluate(() => cacheRefreshProbe.refresh('a'));
    expect(await state()).toEqual(first);
    await expect(page.getByTestId('pending-a')).toHaveText('pending');
    expect(await page.getByTestId('count-a').evaluate((node, old) => node === old, nodeA)).toBe(true);
    await expect(page.getByTestId('identity-a')).toHaveText('true');
    await release('a', '0'); await release('b', '0');
    await expect(page.getByTestId('released-a')).toHaveText('released');
    await expect(page.getByTestId('released-b')).toHaveText('released');
    await expect.poll(async () => (await state()).requests.every(value => value.finished
      && value.aborts === 1 && value.hostAborts === 0)).toBe(true);
    const completed = await state();
    await page.evaluate(() => cacheRefreshProbe.refresh('a'));
    expect(await state()).toEqual(completed);
    // Positive control: explicitly create a new transport request. This is not
    // attributed to useCacheRefresh and cannot close R-29-03 by itself.
    await page.evaluate(() => cacheRefreshProbe.load('a'));
    await expect(page.getByTestId('pending-a')).toHaveText('pending');
    const renewed = await state(); expect(renewed.arrivals).toBe(3); expect(renewed.requests).toHaveLength(3);
    const current = renewed.requests.find(value => value.side === 'a' && value.phase === '1');
    expect(current.same && current.hasSignal).toBe(true);
    expect(current.token).not.toBe(completed.requests.find(value => value.side === 'a').token);
    expect(current.aborts).toBe(0);
    expect(await page.getByTestId('token-b').evaluate((node, old) => node === old, nodeB)).toBe(true);
    await release('a', '1'); await expect(page.getByTestId('released-a')).toHaveText('released');
    await expect(page.getByTestId('count-a')).toHaveText('1');
    await expect(page.getByTestId('identity-a')).toHaveText('true');
    await expect.poll(async () => (await state()).requests.every(value => value.finished
      && value.aborts === 1 && value.hostAborts === 0 && value.errors.length === 0)).toBe(true);
    const beforeDetach = await state();
    await page.evaluate(() => { cacheRefreshProbe.detach('a'); cacheRefreshProbe.detachedRefresh('a'); });
    await expect(page.getByTestId('a')).toHaveCount(0);
    expect(await state()).toEqual(beforeDetach);
    // Prove that the transport counter also sees an attempt rejected by the host.
    const duplicate = await request.get('/flight?' + new URLSearchParams({session, side: 'a', phase: '1'}));
    expect(duplicate.status()).toBe(409);
    const afterDuplicate = await state();
    expect(afterDuplicate.arrivals).toBe(beforeDetach.arrivals + 1);
    expect(afterDuplicate.requests).toEqual(beforeDetach.requests);
    expect(errors).toEqual([]);
    await nodeA.dispose(); await nodeB.dispose();
  });
}
