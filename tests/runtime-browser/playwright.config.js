import {defineConfig} from '@playwright/test';
import {noDeadline, serverStart} from '../no-deadlines.js';
const origin = 'http://127.0.0.1:' + (process.env.RUNTIME_PORT || 4373);
export default defineConfig({
  testDir: './tests', ...noDeadline,
  use: {baseURL: origin, browserName: 'chromium', channel: 'chrome', headless: true},
  webServer: {command: 'node tests/runtime-browser/serve.js', cwd: '../..', url: origin, reuseExistingServer: false, timeout: serverStart},
  reporter: [['list']]
});
