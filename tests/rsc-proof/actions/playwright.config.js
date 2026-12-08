import {defineConfig} from '@playwright/test';
import {noDeadline, serverStart} from '../../no-deadlines.js';
// Public client.node must decode with the same production protocol variant as
// the host and browser bundles (development error rows contain extra metadata).
const mode = process.env.ACTIONS_MODE || 'production';
if (!['production', 'development'].includes(mode)) throw new Error('Invalid actions runtime mode');
process.env.NODE_ENV = mode;
const port = process.env.ACTIONS_PORT || '59185';
export const origin = 'http://127.0.0.1:' + port;
export const fixtureKey = 'jx-server-functions-local-proof-key-2026';
export default defineConfig({
  testDir: './tests', ...noDeadline, workers: 1, fullyParallel: false,
  projects: ['reference', 'jx'].map(name => ({name, use: {baseURL: origin, browserName: 'chromium', channel: 'chrome', headless: true}})),
  webServer: {command: 'node --conditions=react-server --enable-source-maps tests/rsc-proof/target/actions-server/server.cjs', cwd: '../../..',
    env: {ACTIONS_PORT: port, ACTIONS_TEST_KEY: fixtureKey, NODE_ENV: mode}, url: origin + '/health', reuseExistingServer: false, timeout: serverStart},
  reporter: [['list']]
});
