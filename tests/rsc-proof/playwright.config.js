import {defineConfig} from '@playwright/test';
import {noDeadline, serverStart} from '../no-deadlines.js';
const origin = 'http://127.0.0.1:' + (process.env.RSC_PORT || 4873);
export default defineConfig({
  testDir: './tests', ...noDeadline, workers: 2,
  projects: ['reference', 'jx'].map(name => ({name, use: {baseURL: origin, browserName: 'chromium', channel: 'chrome', headless: true}})),
  webServer: {command: 'node --conditions=react-server tests/rsc-proof/serve.js', cwd: '../..', url: origin, reuseExistingServer: false, timeout: serverStart},
  reporter: [['list']]
});
