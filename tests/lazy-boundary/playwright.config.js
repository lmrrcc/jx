import {defineConfig} from '@playwright/test';
import {noDeadline, serverStart} from '../no-deadlines.js';
export default defineConfig({
  testDir: './tests', ...noDeadline,
  use: {baseURL: 'http://127.0.0.1:4577', browserName: 'chromium', channel: 'chrome', headless: true},
  webServer: {command: 'node tests/lazy-boundary/serve.js', cwd: '../..', url: 'http://127.0.0.1:4577', reuseExistingServer: false, timeout: serverStart},
  reporter: [['list']]
});
