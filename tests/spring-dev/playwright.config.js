import { defineConfig } from '@playwright/test';
if (!process.env.JX_SPRING_DEV_URL || !process.env.JX_SPRING_DEV_PROJECT) throw new Error('Run through npm run test:spring-dev');
export default defineConfig({
  testDir: '.', testMatch: '*.spec.js', workers: 1, timeout: 360_000, reporter: 'list',
  use: { baseURL: process.env.JX_SPRING_DEV_URL, browserName: 'chromium', channel: 'chrome', headless: true },
});
