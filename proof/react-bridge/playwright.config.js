import { defineConfig } from '@playwright/test';
import {noDeadline, serverStart} from '../../tests/no-deadlines.js';
export default defineConfig({
  testDir: './tests',
  ...noDeadline,
  use: { baseURL: 'http://127.0.0.1:4273', browserName: 'chromium', channel: 'chrome', headless: true },
  webServer: { command: 'node proof/react-bridge/serve.js', cwd: '../..', env: { JX_PROOF_PORT: '4273' }, url: 'http://127.0.0.1:4273', reuseExistingServer: false, timeout: serverStart },
  reporter: [['list']]
});
