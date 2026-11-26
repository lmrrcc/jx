import {defineConfig} from '@playwright/test';

export default defineConfig({
  testDir: '.', testMatch: 'root-options.spec.js', timeout: 20_000, workers: 1,
  use: {browserName: 'chromium', channel: 'chrome', headless: true},
  reporter: [['list'], ['json', {outputFile: 'test-results/root-options-availability.json'}]]
});
