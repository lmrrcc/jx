import {defineConfig} from '@playwright/test';
import {noDeadline} from '../../tests/no-deadlines.js';
export default defineConfig({
  testDir: './browser-tests', ...noDeadline, workers: 1,
  reporter: [['list']]
});
