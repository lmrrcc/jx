import { defineConfig } from '@playwright/test';

if (!process.env.JX_STARTER_URL) throw new Error('Run through npm run test:starter');
export default defineConfig({
  testDir: '.', testMatch: '*.spec.js', workers: 1, timeout: 30_000, reporter: 'list',
  use: { baseURL: process.env.JX_STARTER_URL, browserName: 'chromium', channel: 'chrome', headless: true },
});
