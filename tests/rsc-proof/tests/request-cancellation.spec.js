import {expect, test} from '@playwright/test';

async function start(page, side) {
  const errors = [];
  page.on('pageerror', error => errors.push(error.message));
  page.on('console', message => { if (['error', 'warning'].includes(message.type())) errors.push(message.text()); });
  const response = page.waitForResponse(value => value.url().includes('/flight?'));
  await page.goto('/?mode=stream&side=' + side + '&request=same');
  const flight = await response;
  expect(flight.status()).toBe(200);
  const token = flight.headers()['x-proof-control'];
  expect(token).toMatch(/^[a-f0-9-]{36}$/);
  await expect(page.getByTestId('promise-pending')).toBeVisible();
  return {token, errors};
}
async function snapshot(request, token) {
  const response = await request.get('/stream-state?token=' + token);
  expect(response.status()).toBe(200);
  return response.json();
}
async function settle(page, token, value) {
  return page.evaluate(async data => (await fetch('/control', {
    method: 'POST', headers: {'Content-Type': 'application/json'}, body: JSON.stringify(data)
  })).status, {token, value});
}

test('browser abort releases its Java read while another Flight request remains live', async ({page, context, request}, info) => {
  const other = await context.newPage();
  try {
    const a = await start(page, info.project.name), b = await start(other, info.project.name);
    const retained = await other.getByTestId('promise-request').elementHandle();
    await page.getByRole('button', {name: 'Cancel Flight request'}).click();
    await expect.poll(async () => (await snapshot(request, a.token)).cancelled).toBe(true);
    await expect.poll(async () => (await snapshot(request, a.token)).ignored).toBe(1);
    const cancelled = await snapshot(request, a.token);
    expect(cancelled).toMatchObject({active: false, completed: false, cancelled: true,
      released: 1, attached: 1, detached: 1, signalAborts: 1, controlActive: false, releasedByProducer: 1});
    expect((await snapshot(request, b.token)).active).toBe(true);
    expect(await settle(other, b.token, 'surviving request')).toBe(204);
    await expect(other.getByTestId('promise-result')).toHaveText('surviving request');
    await expect.poll(async () => (await snapshot(request, b.token)).controlActive).toBe(false);
    expect(await snapshot(request, b.token)).toMatchObject({active: false, completed: true,
      cancelled: false, released: 1, detached: 1, releasedByProducer: 1});
    await other.getByRole('button', {name: 'Rerender promise', exact: true}).click();
    await expect(other.getByTestId('promise-pulse')).toHaveText('1');
    expect(await retained.evaluate(node => node === document.querySelector('[data-testid="promise-request"]'))).toBe(true);
    await expect(page.getByTestId('promise-failed')).toBeVisible();
    await expect(page.getByTestId('promise-result')).toHaveCount(0);
    expect(a.errors).toEqual([]);
    expect(b.errors).toEqual([]);
  } finally { await other.close(); }
});

test('navigation away closes the pending request and a fresh mount owns a new producer', async ({page, request}, info) => {
  const old = await start(page, info.project.name);
  await page.goto('about:blank');
  await expect.poll(async () => (await snapshot(request, old.token)).cancelled).toBe(true);
  const fresh = await start(page, info.project.name);
  expect(fresh.token).not.toBe(old.token);
  expect(await settle(page, fresh.token, 'fresh value')).toBe(204);
  await expect(page.getByTestId('promise-result')).toHaveText('fresh value');
  await expect.poll(async () => (await snapshot(request, old.token)).ignored).toBe(1);
  expect((await snapshot(request, old.token)).releasedByProducer).toBe(1);
  expect(fresh.errors).toEqual([]);
});
