import {defineConfig} from '@playwright/test';

if (!process.env.ARTIFACT_CONSUMER_URL) throw new Error('Run through VerifyArtifactConsumer.java');
export default defineConfig({
  testDir: './browser-tests',
  // Copied outside the checkout before it runs, so the policy of tests/no-deadlines.js is spelled out.
  timeout: 0, expect: {timeout: 0},
  workers: 1,
  use: {baseURL: process.env.ARTIFACT_CONSUMER_URL, browserName: 'chromium', channel: 'chrome', headless: true},
  reporter: [['list']]
});
