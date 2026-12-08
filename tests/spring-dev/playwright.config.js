import { defineConfig } from '@playwright/test';
import {noDeadline} from '../no-deadlines.js';
if (!process.env.JX_SPRING_DEV_URL || !process.env.JX_SPRING_DEV_PROJECT) throw new Error('Run through npm run test:spring-dev');
export default defineConfig({
  testDir: '.', testMatch: '*.spec.js', workers: 1, ...noDeadline, reporter: 'list',
  use: { baseURL: process.env.JX_SPRING_DEV_URL, browserName: 'chromium', channel: 'chrome', headless: true },
});
