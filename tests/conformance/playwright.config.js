import {defineConfig} from '@playwright/test';
import {noDeadline, serverStart} from '../no-deadlines.js';

// Every spec runs against the plain React reference and against JX, in each rendering mode.
const origin = 'http://127.0.0.1:' + (process.env.BENCH_PORT || 4573);
const browser = {browserName: 'chromium', channel: 'chrome', headless: true};
export default defineConfig({
  // esbuild already emits executable Node bundles; transforming them again can
  // block both workers before their first hydration assertion.
  build: {external: [
    '**/tests/conformance/target/jx-server/server.cjs',
    '**/tests/conformance/target/reference-site/server.cjs'
  ]},
  // Each worker may own both Chrome and a Node-hosted TeaVM application.
  testDir: './specs', ...noDeadline, fullyParallel: true, workers: 2,
  projects: [
    {name: 'reference', use: {...browser, baseURL: origin + '/reference/'}},
    {name: 'jx', use: {...browser, baseURL: origin + '/jx/'}},
    // Hydrate mode: each client case is rendered in Node first and hydrated in the browser.
    {name: 'reference-hydrate', use: {...browser, baseURL: origin + '/reference/'}},
    {name: 'jx-hydrate', use: {...browser, baseURL: origin + '/jx/'}},
    // Static mode: each client case as static HTML from Node; JX must produce React's exact markup.
    {name: 'reference-static', use: {...browser, baseURL: origin + '/reference/'}},
    {name: 'jx-static', use: {...browser, baseURL: origin + '/jx/'}},
    {name: 'reference-lazy', use: {...browser, baseURL: origin + '/reference-lazy/'}},
    {name: 'jx-lazy', use: {...browser, baseURL: origin + '/jx-lazy/'}}
  ],
  webServer: {command: 'node tests/conformance/serve.js', cwd: '../..', url: origin + '/reference/', reuseExistingServer: false, timeout: serverStart},
  reporter: process.env.BENCH_SHARD
    ? [['list'], ['blob'], ['./shard-report.js']]
    : [['list'], ['./report.js']]
});
