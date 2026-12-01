import { test, expect } from '@playwright/test';

test('generated Java React home and real typed Spring greeting run from the standalone JAR', async ({ page, request }) => {
  const errors = [];
  page.on('pageerror', error => errors.push(error.message));
  await page.goto('/');
  await expect(page.getByRole('heading', { name: 'Vite + React' })).toBeVisible();
  const counter = page.getByRole('button', { name: 'count is 0', exact: true });
  await counter.click();
  await expect(page.getByRole('button', { name: 'count is 1', exact: true })).toBeVisible();
  await page.goto('/api-demo');
  await page.getByLabel('Name', { exact: true }).fill('Ada');
  await page.getByRole('button', { name: 'Send greeting', exact: true }).click();
  await expect(page.getByRole('status')).toHaveText('Hello, Ada!');
  await page.getByLabel('Name', { exact: true }).fill('');
  await page.getByRole('button', { name: 'Send greeting', exact: true }).click();
  await expect(page.getByRole('alert')).toContainText('could not be loaded');
  await page.getByLabel('Name', { exact: true }).fill('Grace');
  await page.getByRole('button', { name: 'Retry', exact: true }).click();
  await expect(page.getByRole('status')).toHaveText('Hello, Grace!');
  await expect(page.getByRole('alert')).toHaveCount(0);
  for (const path of ['/api/missing', '/missing.js', '/application.yml', '/application.js.map']) {
    const missing = await request.get(path);
    expect(missing.status()).toBe(404);
    expect(await missing.text()).not.toContain('<div id="root">');
  }
  expect(errors).toEqual([]);
});

test('generated browser task shows loading and cancellation suppresses a late result without retry', async ({ page }) => {
  let requests = 0;
  let release;
  const delayed = new Promise(resolve => { release = resolve; });
  await page.route('**/api/greeting', async route => {
    requests++;
    const response = await route.fetch();
    await delayed;
    await route.fulfill({ response }).catch(() => {});
  });
  try {
    await page.goto('/api-demo');
    await page.getByRole('button', { name: 'Send greeting', exact: true }).click();
    await expect(page.getByRole('status')).toHaveText('Loading greeting…');
    await page.getByRole('button', { name: 'Cancel', exact: true }).click();
    release();
    await expect(page.getByRole('status')).toHaveCount(0);
    await page.waitForTimeout(250);
    await expect(page.getByRole('status')).toHaveCount(0);
    expect(requests).toBe(1);
    await expect(page.getByRole('button', { name: 'Send greeting', exact: true })).toBeEnabled();
  } finally { release(); await page.unrouteAll({ behavior: 'wait' }); }
});

test('generated client rejects a mismatched response schema without automatic retry', async ({ page }) => {
  let requests = 0;
  await page.route('**/api/greeting', async route => {
    requests++;
    const response = await route.fetch();
    const json = await response.json();
    await route.fulfill({ response, json: { ...json, schema: '0'.repeat(64) } });
  });
  await page.goto('/api-demo');
  await page.getByRole('button', { name: 'Send greeting', exact: true }).click();
  await expect(page.getByRole('alert')).toContainText('could not be loaded');
  await expect(page.getByRole('status')).toHaveCount(0);
  await page.waitForTimeout(250);
  expect(requests).toBe(1);
});
