import { defineConfig } from '@playwright/test';
import {noDeadline, serverStart} from '../../tests/no-deadlines.js';

const port = Number(process.env.TODO_PORT ?? 4581);
if (!Number.isInteger(port) || port < 1024 || port > 65535) throw new Error('Invalid TODO_PORT');
const origin = `http://127.0.0.1:${port}`;

export default defineConfig({
  testDir: 'tests', ...noDeadline, workers: 1, reporter: 'list',
  use: { baseURL: origin, browserName: 'chromium', channel: 'chrome', headless: true },
  webServer: {
    command: `java -jar examples/todo-api/target/todo-api-0.1.0-SNAPSHOT.jar --server.port=${port} --jx.demo.password-hash={noop}test-only-password --spring.profiles.active=contract-proof --spring.datasource.url=jdbc:h2:mem:jx-browser-test --spring.main.banner-mode=off --logging.level.root=WARN`,
    cwd: '../..', url: `${origin}/api/session`, reuseExistingServer: false, timeout: serverStart,
  },
});
