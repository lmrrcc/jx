import { defineConfig } from '@playwright/test';
import {noDeadline} from '../no-deadlines.js';

if (!process.env.JX_STARTER_URL) throw new Error('Run through npm run test:starter');
export default defineConfig({
  testDir: '.', testMatch: '*.spec.js', workers: 1, ...noDeadline, reporter: 'list',
  use: { baseURL: process.env.JX_STARTER_URL, browserName: 'chromium', channel: 'chrome', headless: true },
});
