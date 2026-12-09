import { defineConfig } from '@playwright/test';
import {noDeadline} from '../no-deadlines.js';

export default defineConfig({
  testDir: '.', testMatch: 'hot.spec.js', workers: 1, ...noDeadline,
  outputDir: './test-results',
  use: { browserName: 'chromium', channel: 'chrome', headless: true },
  reporter: [['list']]
});
