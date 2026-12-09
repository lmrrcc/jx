import {defineConfig} from '@playwright/test';
import {noDeadline, serverStart} from '../no-deadlines.js';
// A container sets JX_BROWSER_CHANNEL to the browser its image carries; the default is installed Chrome.
const channel = process.env.JX_BROWSER_CHANNEL || 'chrome';
export default defineConfig({
  testDir: './tests', ...noDeadline,
  use: {baseURL: 'http://127.0.0.1:4577', browserName: 'chromium', channel, headless: true},
  webServer: {command: 'node tests/lazy-boundary/serve.js', cwd: '../..', url: 'http://127.0.0.1:4577', reuseExistingServer: false, timeout: serverStart},
  reporter: [['list']]
});
