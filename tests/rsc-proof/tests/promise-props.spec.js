import {expect, test} from '@playwright/test';

async function open(page, side, request) {
  const errors = [];
  page.on('pageerror', error => errors.push(error.message));
  page.on('console', entry => { if (['error', 'warning'].includes(entry.type())) errors.push(entry.text()); });
  const flight = page.waitForResponse(response => response.url().includes('/flight?'));
  await page.goto('/?mode=promise&side=' + side + '&request=' + request);
  const response = await flight;
  expect(response.status()).toBe(200);
  const token = response.headers()['x-proof-control'];
  expect(token).toMatch(/^[a-f0-9-]{36}$/);
  await expect(page.getByTestId('promise-pending')).toHaveText('Message pending');
  await expect(page.getByTestId('promise-request')).toHaveText(request);
  await expect(page.getByTestId('promise-result')).toHaveCount(0);
  return {token, errors, response};
}

async function settle(page, token, value) {
  const status = await page.evaluate(async ({token, value}) => (await fetch('/control', {
    method: 'POST', headers: {'Content-Type': 'application/json'}, body: JSON.stringify({token, value})
  })).status, {token, value});
  expect(status).toBe(204);
}

async function rerender(page, count) {
  await page.getByRole('button', {name: 'Rerender Flight props', exact: true}).click();
  await expect(page.getByTestId('flight-props-pulse')).toHaveText(String(count));
  await expect(page.getByTestId('promise-identity')).toHaveText('same');
}

test('Flight Promise retains adapter identity through pending and completed renders', async ({page}, info) => {
  const probe = await open(page, info.project.name, 'alpha');
  const requestNode = await page.getByTestId('promise-request').elementHandle();
  await rerender(page, 1);
  await page.getByRole('button', {name: 'Rerender promise', exact: true}).click();
  await expect(page.getByTestId('promise-pulse')).toHaveText('1');
  await expect(page.getByTestId('promise-pending')).toBeVisible();
  await settle(page, probe.token, 'hello <Flight>');
  await expect(page.getByTestId('promise-result')).toHaveText('hello <Flight>');
  await expect(page.getByTestId('promise-pending')).toHaveCount(0);
  await rerender(page, 2);
  await expect(page.getByTestId('promise-pulse')).toHaveText('1');
  expect(await requestNode.evaluate(node => node === document.querySelector('[data-testid="promise-request"]'))).toBe(true);
  const payload = await probe.response.text();
  if (info.project.name === 'jx') {
    expect(payload).toContain('nullable-message.v1');
    expect(payload).toContain('PROMISE');
    expect(payload).not.toContain('javaObject');
  }
  expect(await page.evaluate(() => globalThis.__rscCaught)).toEqual([]);
  expect(probe.errors).toEqual([]);
});

test('Flight Promise preserves explicit null and rejection follows the client boundary', async ({page}, info) => {
  const nullable = await open(page, info.project.name, 'nullable');
  await settle(page, nullable.token, null);
  await expect(page.getByTestId('promise-result')).toHaveText('<null>');
  await rerender(page, 1);
  expect(nullable.errors).toEqual([]);
  const rejected = await open(page, info.project.name, 'rejected');
  await settle(page, rejected.token, '!reject');
  await expect(page.getByTestId('promise-failed')).toHaveText('Message failed');
  await expect(page.getByTestId('promise-result')).toHaveCount(0);
  await rerender(page, 1);
  await expect(page.getByTestId('promise-failed')).toBeVisible();
  expect((await page.evaluate(() => globalThis.__rscCaught)).length).toBe(1);
  expect(rejected.errors).toEqual([]);
});

test('concurrent Flight requests own separate promises even with the same request label', async ({page, context}, info) => {
  const other = await context.newPage();
  try {
    const first = await open(page, info.project.name, 'same');
    const second = await open(other, info.project.name, 'same');
    expect(second.token).not.toBe(first.token);
    await settle(other, second.token, 'second');
    await expect(other.getByTestId('promise-result')).toHaveText('second');
    await expect(page.getByTestId('promise-pending')).toBeVisible();
    await settle(page, first.token, 'first');
    await expect(page.getByTestId('promise-result')).toHaveText('first');
    await rerender(other, 1);
    await expect(other.getByTestId('promise-result')).toHaveText('second');
    expect(first.errors).toEqual([]);
    expect(second.errors).toEqual([]);
  } finally { await other.close(); }
});
