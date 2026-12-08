import {defineConfig} from '@playwright/test';
import {noDeadline} from '../../no-deadlines.js';

export default defineConfig({
  testDir: '.', testMatch: 'root-options.spec.js', ...noDeadline, workers: 1,
  use: {browserName: 'chromium', channel: 'chrome', headless: true},
  reporter: [['list'], ['json', {outputFile: 'test-results/root-options-availability.json'}]]
});
