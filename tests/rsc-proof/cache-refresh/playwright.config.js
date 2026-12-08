import {defineConfig} from '@playwright/test';
import {noDeadline, serverStart} from '../../no-deadlines.js';
const port = process.env.CACHE_REFRESH_PORT || 59194;
export default defineConfig({
  testDir: '.', testMatch: 'native.spec.js', ...noDeadline, workers: 1,
  use: {baseURL: 'http://127.0.0.1:' + port, browserName: 'chromium', channel: 'chrome', headless: true},
  webServer: {command: 'node --conditions=react-server tests/rsc-proof/cache-refresh/serve.js',
    cwd: '../../..', url: 'http://127.0.0.1:' + port, reuseExistingServer: false, timeout: serverStart},
  reporter: [['list']],
});
