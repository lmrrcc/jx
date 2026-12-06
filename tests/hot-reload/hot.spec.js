import { test, expect } from '@playwright/test';
import { cp, mkdir, mkdtemp, readFile, writeFile, unlink, rename, open } from 'node:fs/promises';
import { spawn } from 'node:child_process';
import { once } from 'node:events';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { compiledHotRuntimeVersion } from '../../jx-maven-plugin/src/main/resources/jx-hot-protocol.js';
import { qualifyHotReload, browserMemory } from './qualification.js';
import { qualifyEditorPreview } from './editor-preview.js';

const root = fileURLToPath(new URL('../..', import.meta.url));
const counterPort = Number(process.env.HOT_COUNTER_PORT || 4673);
const todoPort = Number(process.env.HOT_TODO_PORT || 4773);

async function development(example, port, run, { sourceRuntime = false, mode = 'auto', prepare, fixtureRoot = 'examples' } = {}) {
  await mkdir(path.join(root, '.cache/hot-reload'), { recursive: true });
  const project = await mkdtemp(path.join(root, '.cache/hot-reload', example + '-'));
  await cp(path.join(root, fixtureRoot, example, 'src'), path.join(project, 'src'), { recursive: true });
  let pom = (await readFile(path.join(root, fixtureRoot, example, 'pom.xml'), 'utf8'))
    .replace('<relativePath>../../pom.xml</relativePath>', '<relativePath>../../../pom.xml</relativePath>');
  if (sourceRuntime) {
    // Compile the actual runtime in this owned copy, so protocol drift never changes a shared JAR.
    await cp(path.join(root, 'jx-react/src/main/java'), path.join(project, 'src/main/java'), { recursive: true });
    const runtimeDependency = '<dependency><groupId>dev.jx</groupId><artifactId>jx-react</artifactId><version>${project.version}</version></dependency>';
    if (!pom.includes(runtimeDependency)) throw new Error('Runtime fixture dependency no longer matches the example POM');
    pom = pom.replace(runtimeDependency, '<dependency><groupId>dev.jx</groupId><artifactId>jx-core</artifactId><version>${project.version}</version></dependency>\n'
      + '<dependency><groupId>org.teavm</groupId><artifactId>teavm-jso</artifactId><version>${teavm.version}</version></dependency>\n'
      + '<dependency><groupId>org.teavm</groupId><artifactId>teavm-jso-apis</artifactId><version>${teavm.version}</version></dependency>');
  }
  await writeFile(path.join(project, 'pom.xml'), pom);
  if (prepare) await prepare(project);
  // A development session must not overwrite assets served by a separate production/backend process.
  await mkdir(path.join(project, 'target/site'), { recursive: true });
  await writeFile(path.join(project, 'target/site/application.js'), 'production artifact sentinel');
  const logPath = path.join(project, 'development.log');
  // Both channels share the same owned file descriptor: the worker's compiler
  // receipt must precede the parent's timing receipt without pipe-drain races.
  const log = await open(logPath, 'w');
  const startup = performance.now();
  let server;
  const url = 'http://127.0.0.1:' + port;
  try {
    server = spawn(path.join(root, 'mvnw'), ['-B', '-ntp', '-Dmaven.repo.local=' + path.join(root, '.cache/maven-repository'),
      '-f', path.join(project, 'pom.xml'), 'dev.jx:jx-maven-plugin:0.1.0-SNAPSHOT:dev', '-Djx.port=' + port, '-Djx.devMode=' + mode],
      { cwd: root, stdio: ['ignore', log.fd, log.fd] });
    await expect.poll(async () => {
      if (server.exitCode != null) throw new Error('Maven dev exited: ' + await readFile(logPath, 'utf8'));
      try { return (await (await fetch(url + '/__jx_dev/version')).json()).state; } catch { return 'starting'; }
    }, { timeout: 180_000, intervals: [500] }).toBe('ready');
    if (mode === 'fast') await expect.poll(() => readFile(logPath, 'utf8'), { timeout: 180_000 }).toContain('JX fast development ready');
    expect(await readFile(path.join(project, 'target/site/application.js'), 'utf8')).toBe('production artifact sentinel');
    await run({ project, url, serverReadyMs: performance.now() - startup });
  } catch (failure) {
    await test.info().attach('development.log', { path: logPath, contentType: 'text/plain' });
    throw failure;
  } finally {
    if (server && server.exitCode == null) {
      const closed = once(server, 'exit'); server.kill('SIGTERM');
      let timeout;
      try { await Promise.race([closed, new Promise(resolve => { timeout = setTimeout(() => { server.kill('SIGKILL'); resolve(); }, 10_000); })]); }
      finally { clearTimeout(timeout); }
    }
    await log.close();
  }
}

async function edit(file, transform) {
  await writeFile(file, transform(await readFile(file, 'utf8')));
}

test('classic React starter renders from JX and retains its count across source and CSS saves', async ({ page }) => {
  await development('react-starter', counterPort, async ({ project, url }) => {
    await page.goto(url);
    await expect(page.getByRole('heading', { name: 'Vite + React' })).toBeVisible();
    await expect(page.getByText('Edit src/App.jsx and save to test HMR')).toBeVisible();
    for (const name of ['Vite logo', 'React logo']) {
      await expect(page.getByRole('img', { name })).toBeVisible();
      expect(await page.getByRole('img', { name }).evaluate(img => img.complete && img.naturalWidth > 0)).toBe(true);
    }
    await page.getByRole('button', { name: 'count is 0' }).click();
    await page.getByRole('button', { name: 'count is 1' }).click();
    const app = path.join(project, 'src/main/jx/jx/example/starter/App.jx');
    await edit(app, text => text.replace('Vite + React</h1>', 'Vite + React updated</h1>'));
    await expect(page.getByRole('heading', { name: 'Vite + React updated' })).toBeVisible();
    const button = page.getByRole('button', { name: 'count is 2' });
    await expect(button).toBeVisible();
    await expect(button).toBeFocused();
    const original = await button.elementHandle();
    await edit(path.join(project, 'src/main/web/App.css'), text => text + '\nh1 { color: rgb(123, 45, 67); }\n');
    await expect(page.getByRole('heading')).toHaveCSS('color', 'rgb(123, 45, 67)');
    expect(await button.evaluate((current, old) => current === old, original)).toBe(true);
    await original.dispose();
    await page.emulateMedia({ colorScheme: 'light', reducedMotion: 'reduce' });
    await expect(page.locator('html')).toHaveCSS('background-color', 'rgb(255, 255, 255)');
    await expect(page.getByRole('img', { name: 'React logo' })).toHaveCSS('animation-name', 'none');
    await page.emulateMedia({ colorScheme: 'dark', reducedMotion: 'no-preference' });
    await expect(page.locator('html')).toHaveCSS('background-color', 'rgb(36, 36, 36)');
    await expect(page.getByRole('img', { name: 'React logo' })).toHaveCSS('animation-name', 'logo-spin');
  });
});

test('persistent worker applies 100 Java generations without Maven and recovers from errors and deletion', async ({ page }) => {
  // A soak test, with latency reported separately rather than hidden in a functional timeout.
  test.setTimeout(600_000);
  await development('react-starter', counterPort, async ({ project, url }) => {
    await page.goto(url);
    await page.getByRole('button', { name: 'count is 0' }).click();
    const app = path.join(project, 'src/main/jx/jx/example/starter/App.jx');
    const original = await readFile(app, 'utf8');
    const timings = [];
    await page.evaluate(() => { globalThis.hotCount = 0; window.addEventListener('jx:hot-update', () => globalThis.hotCount++); });
    let memoryBefore;
    for (let index = 0; index < 105; index++) {
      if (index === 5) memoryBefore = await browserMemory(page);
      const before = await page.evaluate(() => globalThis.hotCount);
      const started = performance.now();
      const committed = page.evaluate(count => new Promise(resolve => {
        if (globalThis.hotCount > count) return resolve();
        window.addEventListener('jx:hot-update', resolve, { once: true });
      }), before);
      // Java expressions deliberately exercise javac/TeaVM, independently of the text-only path.
      await writeFile(app, original.replace('Vite + React</h1>', '{"Revision ' + index + '"}</h1>'));
      await committed;
      timings.push({ warmup: index < 5, elapsedMs: performance.now() - started });
      await expect(page.getByRole('heading', { name: 'Revision ' + index, exact: true })).toBeVisible();
      await expect(page.getByRole('button', { name: 'count is 1' })).toBeVisible();
    }
    const memoryAfter = await browserMemory(page);
    expect(memoryAfter.scripts).toBeLessThanOrEqual(memoryBefore.scripts + 1);
    expect(memoryAfter.nodes).toBeLessThanOrEqual(memoryBefore.nodes + 50);
    expect(memoryAfter.heapUsedBytes - memoryBefore.heapUsedBytes).toBeLessThan(32 * 1024 * 1024);
    const cacheLog = await readFile(path.join(project, 'development.log'), 'utf8');
    const recompiled = [...cacheLog.matchAll(/recompiledMethods=(\d+)/g)].map(match => Number(match[1]));
    expect(recompiled.length).toBe(106);
    expect(recompiled[0]).toBeGreaterThan(100);
    expect(Math.max(...recompiled.slice(1))).toBeLessThan(recompiled[0] / 10);
    await writeFile(app, original.replace('Hooks.useState(0)', 'Hooks.useState(missingSymbol)'));
    await expect(page.locator('#__jx_dev_notice')).toContainText('JX build failed');
    await page.getByRole('button', { name: 'count is 1' }).click();
    await writeFile(app, original);
    await expect(page.getByRole('heading', { name: 'Vite + React' })).toBeVisible();
    await expect(page.getByRole('button', { name: 'count is 2' })).toBeVisible();
    // Rejected javac output lives only in the staging directory. Recovery must
    // retain the last successful TeaVM cache, including after an interrupted save.
    const recoveredCache = await readFile(path.join(project, 'development.log'), 'utf8');
    const recoveredMethods = [...recoveredCache.matchAll(/recompiledMethods=(\d+)/g)].map(match => Number(match[1]));
    expect(recoveredMethods.at(-1)).toBeLessThan(recompiled[0] / 10);
    // A source deletion must not resolve against an old class file from the previous build.
    await unlink(app);
    await expect(page.locator('#__jx_dev_notice')).toContainText('JX build failed');
    await writeFile(app, original.replace('Vite + React</h1>', 'Recovered deletion</h1>'));
    await expect(page.getByRole('heading', { name: 'Recovered deletion' })).toBeVisible();
    await expect(page.getByRole('button', { name: 'count is 2' })).toBeVisible();
    const helper = path.join(project, 'src/main/java/jx/example/starter/Label.java');
    const helperSource = 'package jx.example.starter; public final class Label { public static final int VALUE = 3; public static <T> T same(T value) { return value; } }';
    await writeFile(helper, helperSource);
    await writeFile(app, original.replace('Vite + React</h1>', '{Label.same("Constant " + Label.VALUE)}</h1>'));
    await expect(page.getByRole('heading', { name: 'Constant 3' })).toBeVisible();
    await writeFile(helper, helperSource.replace('VALUE = 3', 'VALUE = 7'));
    await expect(page.getByRole('heading', { name: 'Constant 7' })).toBeVisible();
    await writeFile(path.join(project, 'src/main/java/jx/example/starter/Renamed.java'), helperSource.replace('class Label', 'class Renamed'));
    await unlink(helper);
    await writeFile(app, original.replace('Vite + React</h1>', '{Renamed.same("Renamed " + Renamed.VALUE)}</h1>'));
    await expect(page.getByRole('heading', { name: 'Renamed 3' })).toBeVisible();
    await expect(page.getByRole('button', { name: 'count is 2' })).toBeVisible();
    const log = await readFile(path.join(project, 'development.log'), 'utf8');
    expect((log.match(/Building JX browser assets with/g) || []).length).toBe(1);
    expect(log).not.toContain('fallback');
    expect(log).toMatch(/App\.jx.*missingSymbol/s);
    const samples = timings.filter(t => !t.warmup).map(t => t.elapsedMs).sort((a, b) => a - b);
    const file = test.info().outputPath('java-timings.json');
    await writeFile(file, JSON.stringify({ p50: samples[49], p95: samples[94], max: samples[99], memoryBefore, memoryAfter, timings }, null, 2));
    await test.info().attach('java-timings.json', { path: file, contentType: 'application/json' });
  }, { mode: 'fast' });
});

test('100 text-only edits update through React without compilation, remounting or lost reconnect state', async ({ page, context }) => {
  await development('react-starter', counterPort, async ({ project, url }) => {
    await page.addInitScript(() => {
      globalThis.initialHotCommit = false;
      window.addEventListener('jx:hot-update', () => { globalThis.initialHotCommit = true; }, { once: true });
    });
    await page.goto(url);
    await page.waitForFunction(() => globalThis.initialHotCommit);
    const app = path.join(project, 'src/main/jx/jx/example/starter/App.jx');
    const original = await readFile(app, 'utf8');
    const button = page.getByRole('button', { name: 'count is 0' });
    // A text-only sample must publish one complete text revision. Truncate/write
    // exposes an empty program to a concurrent watcher; that structural change is
    // covered below, outside the zero-compilation timing interval.
    const save = async text => {
      const staged = path.join(project, 'target/jx/qualification-save.jx');
      await writeFile(staged, text); await rename(staged, app);
    };
    await button.click();
    const heading = await page.getByRole('heading').elementHandle();
    const initial = await (await fetch(url + '/__jx_dev/version')).json();
    const logBefore = await readFile(path.join(project, 'development.log'), 'utf8');
    await page.evaluate(() => {
      globalThis.textUpdates = 0; globalThis.rebuilds = 0;
      window.addEventListener('jx:text-update', event => { globalThis.textUpdates++; globalThis.lastTextUpdate = event.detail; });
      window.addEventListener('jx:hot-update', () => globalThis.rebuilds++);
      for (const name of ['capture', 'dispose']) globalThis.__JX_HOT__[name] = () => { throw new Error('Text edit must not ' + name); };
    });
    const timings = [];
    for (let index = 0; index < 105; index++) {
      const before = await page.evaluate(() => globalThis.textUpdates);
      const started = performance.now();
      const committed = page.evaluate(count => new Promise(resolve => {
        if (globalThis.textUpdates > count) return resolve(globalThis.lastTextUpdate);
        window.addEventListener('jx:text-update', event => resolve(event.detail), { once: true });
      }), before);
      await save(original.replace('Vite + React</h1>', 'Text revision ' + index + '</h1>'));
      const update = await committed;
      timings.push({ warmup: index < 5, elapsedMs: performance.now() - started, browserVisibleMs: update.visibleMs });
      await expect(page.getByRole('heading', { name: 'Text revision ' + index, exact: true })).toBeVisible();
    }
    expect(await heading.evaluate(node => node === document.querySelector('h1'))).toBe(true);
    await expect(page.getByRole('button', { name: 'count is 1' })).toBeFocused();
    expect(await page.evaluate(() => globalThis.rebuilds)).toBe(0);
    const current = await (await fetch(url + '/__jx_dev/version')).json();
    expect(current.version).toBe(initial.version);
    expect(current.resources).toBe(initial.resources);
    const logAfter = await readFile(path.join(project, 'development.log'), 'utf8');
    expect(logAfter.slice(logBefore.length)).not.toMatch(/JX fast timing|recompiledMethods|Building JX browser/);
    // Reopening a page must receive the latest data even though the compiled fallback is older.
    const second = await context.newPage();
    await second.goto(url);
    await expect(second.getByRole('heading', { name: 'Text revision 104' })).toBeVisible();
    await save(original.replace('Vite + React</h1>', '&lt;img src=x onerror=alert(1)&gt;</h1>'));
    await expect(page.getByRole('heading')).toHaveText('<img src=x onerror=alert(1)>');
    await expect(second.getByRole('heading')).toHaveText('<img src=x onerror=alert(1)>');
    await expect(page.locator('h1 img')).toHaveCount(0);
    // Updates arriving while a prior paint acknowledgement is pending must be coalesced.
    for (let index = 0; index < 5; index++) await save(original.replace('Vite + React</h1>', 'Burst ' + index + '</h1>'));
    await expect(page.getByRole('heading', { name: 'Burst 4' })).toBeVisible();
    await expect(second.getByRole('heading', { name: 'Burst 4' })).toBeVisible();
    // Deliberately hold a truncated file until the watcher diagnoses it. The
    // last good application must remain interactive and recover after completion.
    await writeFile(app, '');
    await expect(page.locator('#__jx_dev_notice')).toContainText('JX build failed');
    await expect(page.getByRole('heading', { name: 'Burst 4' })).toBeVisible();
    await save(original.replace('Vite + React</h1>', 'Recovered truncation</h1>'));
    await expect(page.getByRole('heading', { name: 'Recovered truncation' })).toBeVisible();
    await expect(page.locator('#__jx_dev_notice')).toHaveCount(0);
    await writeFile(app, original.replace('Vite + React</h1>', 'Broken</h2>'));
    await expect(page.locator('#__jx_dev_notice')).toContainText('JX build failed');
    const failedStatus = await (await fetch(url + '/__jx_dev/version')).json();
    await expect(page.getByRole('heading', { name: 'Recovered truncation' })).toBeVisible();
    await writeFile(app, original.replace('Vite + React</h1>', 'Recovered text</h1>'));
    await expect(page.getByRole('heading', { name: 'Recovered text' })).toBeVisible();
    await expect(page.locator('#__jx_dev_notice')).toHaveCount(0);
    expect((await (await fetch(url + '/__jx_dev/version')).json()).version).toBe(initial.version);
    // An old polling response arriving after recovery cannot restore its stale error notice.
    await page.route('**/__jx_dev/version', route => route.fulfill({ json: failedStatus }));
    await page.waitForResponse(response => response.url().endsWith('/__jx_dev/version'));
    await page.evaluate(() => new Promise(resolve => requestAnimationFrame(() => requestAnimationFrame(resolve))));
    await expect(page.locator('#__jx_dev_notice')).toHaveCount(0);
    await page.unroute('**/__jx_dev/version');
    await second.close();
    await heading.dispose();
    // Reload restores real capture/dispose, then a Java change must still use the full compiler.
    await page.reload();
    await page.getByRole('button', { name: 'count is 0' }).click();
    await writeFile(app, original.replace('previous -> previous + 1', 'previous -> previous + 2').replace('Vite + React</h1>', 'Logic changed</h1>'));
    await expect(page.getByRole('heading', { name: 'Logic changed' })).toBeVisible();
    await page.getByRole('button', { name: 'count is 1' }).click();
    await expect(page.getByRole('button', { name: 'count is 3' })).toBeVisible();
    expect((await (await fetch(url + '/__jx_dev/version')).json()).version).toBeGreaterThan(initial.version);
    const samples = timings.filter(t => !t.warmup).map(t => t.elapsedMs).sort((a, b) => a - b);
    const file = test.info().outputPath('text-timings.json');
    await writeFile(file, JSON.stringify({ p50: samples[49], p95: samples[94], max: samples[99], timings }, null, 2));
    await test.info().attach('text-timings.json', { path: file, contentType: 'application/json' });
  }, { mode: 'fast' });
});

for (const mode of ['maven', 'fast']) test(`generated class registry and neutral entry preserve authored state and reject before startup (${mode})`, async ({ page }) => {
  await development('checkpoint-authoring', counterPort, async ({ project, url }) => {
    const errors = []; page.on('pageerror', error => errors.push(error.message));
    await page.addInitScript(() => {
      globalThis.authoredHotErrors = [];
      window.addEventListener('jx:hot-error', event => globalThis.authoredHotErrors.push(event.detail));
    });
    await page.goto(url);
    const output = page.locator('output');
    await expect(output).toHaveText('0');
    await page.getByRole('button', { name: 'Increment', exact: true }).click();
    await expect(output).toHaveText('1');
    await page.evaluate(() => { globalThis.authoredDifferentInitial = true; });
    const source = path.join(project, 'src/main/jx/jx/fixture/authored/Counter.jx');
    await edit(source, text => text.replace('Authored checkpoint', 'Generated checkpoint')
      .replace('new Model(Probe.initial())', 'new Model(Probe.initial() + 0)'));
    await expect(page.getByRole('heading')).toHaveText('Generated checkpoint');
    await expect(output).toHaveText('1');
    const baseline = await page.evaluate(() => ({main: authoredMains, init: authoredInitializers, constructors: authoredConstructors}));
    expect(baseline.main).toBe(2);
    expect(baseline.init).toBe(2);
    const valid = await readFile(source, 'utf8');
    const old = await output.elementHandle();
    for (const invalid of [
      valid.replace('return new Model(Integer.parseInt(payload));', 'throw new IllegalArgumentException("authored decoder rejected");'),
      valid.replace('return new Model(Integer.parseInt(payload));', 'return null;')
    ]) {
      await writeFile(source, invalid);
      await expect(page.locator('#__jx_dev_notice')).toContainText('JX hot update failed');
      // Wait for this particular generation's rejection; the notice alone can be left from the preceding failure.
      await expect.poll(() => page.evaluate(() => globalThis.authoredHotErrors.length)).toBe(invalid.includes('throw new') ? 1 : 2);
      expect(await output.evaluate((current, previous) => current === previous, old)).toBe(true);
      expect(await page.evaluate(() => ({main: authoredMains, init: authoredInitializers, constructors: authoredConstructors}))).toEqual(baseline);
      await page.getByRole('button', { name: 'Increment', exact: true }).click();
    }
    await expect(output).toHaveText('3');
    await writeFile(source, valid.replace('Generated checkpoint', 'Recovered checkpoint').replace('previous.count() + 1', 'previous.count() + 2'));
    await expect(page.getByRole('heading')).toHaveText('Recovered checkpoint');
    await expect(output).toHaveText('3');
    await expect(page.locator('#__jx_dev_notice')).toHaveCount(0);
    await page.getByRole('button', { name: 'Increment', exact: true }).click();
    await expect(output).toHaveText('5');
    expect(await page.evaluate(() => ({main: authoredMains, init: authoredInitializers}))).toEqual({main: 3, init: 3});
    await old.dispose();
    const rejections = await page.evaluate(() => globalThis.authoredHotErrors);
    expect(rejections).toHaveLength(2);
    expect(rejections[0]).toContain('authored decoder rejected');
    expect(errors).toEqual([]);
  }, { fixtureRoot: 'tests', mode });
});

test('runtime attestation accepts one version marker without invoking exports or getters', () => {
  function compiled() {}
  compiled.protocol6 = () => { throw new Error('entry initializer must not run'); };
  compiled.teavmMetadata = {};
  expect(compiledHotRuntimeVersion(compiled)).toBe(6);
  compiled.protocol1 = () => {};
  expect(() => compiledHotRuntimeVersion(compiled)).toThrow('Invalid compiled JX hot runtime attestation');
  expect(() => compiledHotRuntimeVersion(function missing() {})).toThrow('Invalid compiled JX hot runtime attestation');
  function accessor() {}
  Object.defineProperty(accessor, 'protocol6', {get() { throw new Error('getter must not run'); }});
  expect(() => compiledHotRuntimeVersion(accessor)).toThrow('Invalid compiled JX hot runtime attestation');
});

test('100 resource updates retain DOM, focus and hooks without Maven and recover from deletion', async ({ page }) => {
  await development('counter-app', counterPort, async ({ project, url, serverReadyMs }) => {
    await page.goto(url);
    const first = page.getByRole('region', { name: 'First counter' });
    const button = first.getByRole('button', { name: 'Increment First counter', exact: true });
    await button.click();
    const original = await first.elementHandle();
    await page.evaluate(() => {
      globalThis.resourceEvents = [];
      globalThis.protocolCalls = [];
      window.addEventListener('jx:resource-update', e => globalThis.resourceEvents.push(e.detail));
      const hot = globalThis.__JX_HOT__;
      for (const key of ['capture', 'dispose', 'restore']) {
        const method = hot[key];
        hot[key] = (...args) => { globalThis.protocolCalls.push(key); return method(...args); };
      }
    });
    const log = path.join(project, 'development.log');
    const builds = text => (text.match(/Building JX browser assets with/g) || []).length;
    const before = builds(await readFile(log, 'utf8'));
    const css = path.join(project, 'src/main/web/style.css');
    const originalCss = await readFile(css, 'utf8');
    const measurements = [];
    for (let index = 0; index < 105; index++) {
      const started = performance.now();
      const next = page.evaluate(count => new Promise(resolve => {
        if (globalThis.resourceEvents.length > count) return resolve(globalThis.resourceEvents.at(-1));
        window.addEventListener('jx:resource-update', event => resolve(event.detail), { once: true });
      }), index);
      await writeFile(css, originalCss + '\n.counter { border-top-width: ' + (index + 1) + 'px; }\n');
      const event = await next;
      const elapsedMs = performance.now() - started;
      await expect(first).toHaveCSS('border-top-width', (index + 1) + 'px');
      measurements.push({ warmup: index < 5, elapsedMs, ...event });
    }
    await expect(first.getByRole('status')).toHaveText('1');
    await expect(button).toBeFocused();
    expect(await first.evaluate((current, old) => current === old, original)).toBe(true);
    expect(await page.evaluate(() => globalThis.protocolCalls)).toEqual([]);
    expect(builds(await readFile(log, 'utf8'))).toBe(before);
    const valid = await readFile(css, 'utf8');
    await unlink(css);
    await expect(page.locator('#__jx_dev_notice')).toContainText('JX build failed');
    await expect(first).toHaveCSS('border-top-width', '105px');
    await writeFile(css, valid + '\n.counter { border-top-width: 9px; }\n');
    await expect(first).toHaveCSS('border-top-width', '9px');
    await expect(page.locator('#__jx_dev_notice')).toHaveCount(0);
    expect(builds(await readFile(log, 'utf8'))).toBe(before);
    const durations = measurements.filter(m => !m.warmup).map(m => m.elapsedMs).sort((a, b) => a - b);
    const report = JSON.stringify({
      clock: 'Playwright process monotonic edit-start to browser event receipt; browser visibleMs is a separate duration',
      platform: process.platform, architecture: process.arch,
      node: process.version, chrome: page.context().browser().version(), serverReadyMs,
      p50: durations[49], p95: durations[94], max: durations[99], measurements
    }, null, 2);
    const reportPath = test.info().outputPath('resource-timings.json');
    await writeFile(reportPath, report);
    await test.info().attach('resource-timings.json', { path: reportPath, contentType: 'application/json' });

    await mkdir(path.join(project, 'src/main/web/theme'));
    await writeFile(path.join(project, 'src/main/web/theme/palette.css'), '.counter.counter { border-bottom-width: 13px; background-image: url(./dot.svg); }');
    await writeFile(path.join(project, 'src/main/web/theme/dot.svg'), '<svg xmlns="http://www.w3.org/2000/svg" width="1" height="1"><path fill="red" d="M0 0h1v1H0z"/></svg>');
    await writeFile(css, '@import "./theme/palette.css";\n' + valid);
    await expect(first).toHaveCSS('border-bottom-width', '13px');
    await expect(first).toHaveCSS('background-image', /\/__jx_dev\/resources\/\d+\/theme\/dot.svg/);
    expect(builds(await readFile(log, 'utf8'))).toBe(before);
    await page.evaluate(() => { globalThis.shellSentinel = 'old document'; });
    await edit(path.join(project, 'src/main/web/index.html'), text => text.replace('JX · Java browser counters', 'Updated HTML shell'));
    await expect(page).toHaveTitle('Updated HTML shell');
    expect(await page.evaluate(() => globalThis.shellSentinel)).toBeUndefined();
    await expect(first.getByRole('status')).toHaveText('0');
    expect(builds(await readFile(log, 'utf8'))).toBe(before);
    await original.dispose();
  });
});

test('a save during Maven compilation discards the superseded generation', async ({ page }) => {
  await development('counter-app', counterPort, async ({ project, url }) => {
    await page.goto(url);
    const first = page.getByRole('region', { name: 'First counter' });
    await first.getByRole('button', { name: 'Increment First counter', exact: true }).click();
    await page.evaluate(() => {
      globalThis.headings = [];
      window.addEventListener('jx:hot-update', () => globalThis.headings.push(document.querySelector('h1')?.textContent));
    });
    const app = path.join(project, 'src/main/jx/jx/example/counter/App.jx');
    await edit(app, text => text.replace('Two counters. One Java application.', 'Superseded revision.'));
    await expect.poll(async () => (await (await fetch(url + '/__jx_dev/version')).json()).state,
      { intervals: [20] }).toBe('building');
    await edit(app, text => text.replace('Superseded revision.', 'Newest revision.'));
    await expect(page.getByRole('heading', { name: 'Newest revision.' })).toBeVisible();
    await expect(first.getByRole('status')).toHaveText('1');
    expect(await page.evaluate(() => globalThis.headings)).not.toContain('Superseded revision.');
    expect(await readFile(path.join(project, 'development.log'), 'utf8')).toContain('Discarded superseded JX build revision');
  }, { mode: 'maven' });
});

test('real .jx saves preserve counter state, apply new code/CSS, survive errors and reset changed hooks', async ({ page }) => {
  await development('counter-app', counterPort, async ({ project, url }) => {
    const errors = []; page.on('pageerror', error => errors.push(error.message));
    await page.addInitScript(() => {
      globalThis.rootListenerRegistrations = 0;
      const add = EventTarget.prototype.addEventListener;
      EventTarget.prototype.addEventListener = function(...args) {
        if (this === document || this.id === 'root') globalThis.rootListenerRegistrations++;
        return add.apply(this, args);
      };
    });
    await page.goto(url);
    await page.evaluate(() => { globalThis.documentSentinel = 'same browser document'; });
    const first = page.getByRole('region', { name: 'First counter' });
    const second = page.getByRole('region', { name: 'Second counter' });
    await first.getByRole('button', { name: 'Add three to First counter' }).click();
    await second.getByRole('button', { name: 'Increment Second counter', exact: true }).click();
    await expect(first.getByRole('status')).toHaveText('3');
    const listeners = await page.evaluate(() => {
      globalThis.vendorSentinel = globalThis.__JX_VENDOR__.React;
      return globalThis.rootListenerRegistrations;
    });
    const counter = path.join(project, 'src/main/jx/jx/example/counter/Counter.jx');
    const app = path.join(project, 'src/main/jx/jx/example/counter/App.jx');
    await edit(counter, text => text.replace('previous -> previous + 1', 'previous -> previous + 2'));
    await edit(app, text => text.replace('Two counters. One Java application.', 'Updated Java application.'));
    await edit(path.join(project, 'src/main/web/style.css'), text => text + '\n.counter { border-top-width: 7px; }\n');
    // Input remains live while Maven builds; the checkpoint must include this later click too.
    await first.getByRole('button', { name: 'Increment First counter', exact: true }).click();
    await expect(page.getByRole('heading', { name: 'Updated Java application.' })).toBeVisible();
    await expect(first.getByRole('status')).toHaveText('4');
    await expect(second.getByRole('status')).toHaveText('11');
    await expect(first).toHaveCSS('border-top-width', '7px');
    await first.getByRole('button', { name: 'Increment First counter', exact: true }).click();
    await expect(first.getByRole('status')).toHaveText('6');

    const valid = await readFile(counter, 'utf8');
    await writeFile(counter, valid.replace('Hooks.useState(props.initial())', 'Hooks.useState(unknownSymbol)'));
    await expect(page.locator('#__jx_dev_notice')).toContainText('JX build failed');
    await first.getByRole('button', { name: 'Increment First counter', exact: true }).click();
    await expect(first.getByRole('status')).toHaveText('8');
    await writeFile(counter, valid.replace('Increment {props.label()}', 'Increase {props.label()}'));
    await expect(first.getByRole('button', { name: 'Increase First counter', exact: true })).toBeVisible();
    await expect(first.getByRole('status')).toHaveText('8');
    await expect(second.getByRole('status')).toHaveText('11');
    await expect(page.locator('#__jx_dev_notice')).toHaveCount(0);

    const recovered = await readFile(counter, 'utf8');
    await writeFile(counter, recovered.replace('return (', 'if (props.initial() >= 0) throw new IllegalStateException("intentional hot fixture");\n        return ('));
    await expect(page.locator('#__jx_dev_notice')).toContainText('JX hot update failed');
    await writeFile(counter, recovered.replace('Increase {props.label()}', 'Recovered {props.label()}'));
    await expect(first.getByRole('button', { name: 'Recovered First counter', exact: true })).toBeVisible();
    await expect(first.getByRole('status')).toHaveText('8');
    await expect(second.getByRole('status')).toHaveText('11');

    await edit(counter, text => text.replace('State<Integer> count =', 'State<String> added = Hooks.useState("new hook");\n        State<Integer> count ='));
    await expect(first.getByRole('status')).toHaveText('0');
    await expect(second.getByRole('status')).toHaveText('10');
    expect(await page.evaluate(() => globalThis.documentSentinel)).toBe('same browser document');
    expect(await page.evaluate(() => globalThis.__JX_VENDOR__.React === globalThis.vendorSentinel)).toBe(true);
    expect(await page.evaluate(() => globalThis.rootListenerRegistrations)).toBe(listeners);
    expect(errors.length).toBeGreaterThan(0);
    expect(errors.filter(message => !message.includes('intentional hot fixture'))).toEqual([]);
  });
});

test('compiled runtime drift and a missing attestation reject replacement before teardown', async ({ page }) => {
  await development('counter-app', counterPort, async ({ project, url }) => {
    const errors = []; page.on('pageerror', error => errors.push(error.message));
    await page.goto(url);
    const first = page.getByRole('region', { name: 'First counter' });
    await first.getByRole('button', { name: 'Increment First counter', exact: true }).click();
    await expect(first.getByRole('status')).toHaveText('1');
    const originalNode = await first.getByRole('status').elementHandle();
    await page.evaluate(() => {
      globalThis.hotProtocolCalls = [];
      const hot = globalThis.__JX_HOT__;
      for (const name of ['capture', 'dispose']) {
        const operation = hot[name];
        hot[name] = (...args) => { globalThis.hotProtocolCalls.push(name); return operation(...args); };
      }
    });
    const runtime = path.join(project, 'src/main/java/jx/react/HotRuntime.java');
    const validRuntime = await readFile(runtime, 'utf8');
    expect(validRuntime).toContain('VERSION = 6');
    // Maven/javac/TeaVM rebuild the real JX runtime with its preceding protocol identifier.
    await writeFile(runtime, validRuntime.replace('VERSION = 6', 'VERSION = 5'));
    await expect(page.locator('#__jx_dev_notice')).toContainText('JX hot update failed');
    expect(await page.evaluate(() => globalThis.hotProtocolCalls)).toEqual([]);
    expect(errors).toEqual([expect.stringContaining('active 6, candidate 5')]);
    expect(await first.getByRole('status').evaluate((current, old) => current === old, originalNode)).toBe(true);
    await originalNode.dispose();
    await first.getByRole('button', { name: 'Increment First counter', exact: true }).click();
    await expect(first.getByRole('status')).toHaveText('2');
    // A subsequent resource revision must not erase a rejected Java generation's diagnostic.
    await edit(path.join(project, 'src/main/web/style.css'), text => text + '\n.counter { border-top-width: 9px; }\n');
    await expect(first).toHaveCSS('border-top-width', '9px');
    await expect(page.locator('#__jx_dev_notice')).toContainText('JX hot update failed');
    await writeFile(runtime, validRuntime);
    const app = path.join(project, 'src/main/jx/jx/example/counter/App.jx');
    await edit(app, text => text.replace('Two counters. One Java application.', 'Attested Java application.'));
    await expect(page.getByRole('heading', { name: 'Attested Java application.' })).toBeVisible();
    await expect(first.getByRole('status')).toHaveText('2');
    await expect(page.locator('#__jx_dev_notice')).toHaveCount(0);
    await page.evaluate(() => { globalThis.hotProtocolCalls = []; });
    const node = await first.getByRole('status').elementHandle();
    const published = path.join(project, 'target/jx/dev-site/application.js');
    const previousBundle = await readFile(published, 'utf8');
    const entry = path.join(project, 'src/main/java/jx/example/counter/Main.java');
    const valid = await readFile(entry, 'utf8');
    // Compile a real main-only TeaVM module, as produced before runtime attestation existed.
    await writeFile(entry, 'package jx.example.counter;\npublic final class Main { public static void main(String[] args) {} }\n');
    await expect(page.locator('#__jx_dev_notice')).toContainText('JX build failed');
    expect(await readFile(path.join(project, 'development.log'), 'utf8')).toMatch(/No matching export.*JxHotRuntime/s);
    expect(await readFile(published, 'utf8')).toBe(previousBundle);
    expect(await page.evaluate(() => globalThis.hotProtocolCalls)).toEqual([]);
    expect(await first.getByRole('status').evaluate((current, old) => current === old, node)).toBe(true);
    await node.dispose();
    await first.getByRole('button', { name: 'Increment First counter', exact: true }).click();
    await expect(first.getByRole('status')).toHaveText('3');

    await writeFile(entry, valid);
    await edit(app, text => text.replace('Attested Java application.', 'Recovered Java application.'));
    await expect(page.getByRole('heading', { name: 'Recovered Java application.' })).toBeVisible();
    await expect(page.locator('#__jx_dev_notice')).toHaveCount(0);
    await expect(first.getByRole('status')).toHaveText('3');
    await first.getByRole('button', { name: 'Increment First counter', exact: true }).click();
    await expect(first.getByRole('status')).toHaveText('4');
    expect(errors).toEqual([expect.stringContaining('active 6, candidate 5')]);
  }, { sourceRuntime: true });
});

test('real Todo .jx save keeps unsaved form/focus, URL and typed Elm model without replaying HTTP', async ({ page }) => {
  await development('todo-app', todoPort, async ({ project, url }) => {
    const errors = []; page.on('pageerror', error => errors.push(error.message));
    let reads = 0;
    await page.route(url + '/api/session', route => route.fulfill({ json: { username: 'demo', csrfToken: 'hot-fixture-token' } }));
    const todos = [{ id: 'hot-fixture', title: 'Preserved Java record', completed: false, version: 0 }];
    await page.route(url + '/api/todos', async route => {
      if (route.request().method() === 'GET') { reads++; await route.fulfill({ json: todos }); }
      else {
        const created = { id: 'new-fixture', title: route.request().postDataJSON().title, completed: false, version: 0 };
        todos.push(created); await route.fulfill({ status: 201, json: created });
      }
    });
    await page.goto(url + '/todos?filter=active');
    await expect(page.getByText('Preserved Java record')).toBeVisible();
    const input = page.getByRole('textbox', { name: 'What needs doing?' });
    await input.fill('Created before update');
    await page.getByRole('button', { name: 'Add task', exact: true }).click();
    await expect(page.getByText('Created before update')).toBeVisible();
    await expect(input).toHaveValue('');
    await input.fill('Unsaved draft – Java');
    await input.evaluate(element => element.setSelectionRange(3, 8));
    const before = reads;
    await page.evaluate(() => { globalThis.documentSentinel = 'same Todo document'; });
    await edit(path.join(project, 'src/main/jx/jx/example/todo/Page.jx'), text => text.replace('One thing at a time.', 'Java hot update complete.'));
    await expect(page.getByRole('heading', { name: 'Java hot update complete.' })).toBeVisible();
    await expect(page.getByText('Preserved Java record')).toBeVisible();
    await expect(page.getByText('Created before update')).toBeVisible();
    await expect(input).toHaveValue('Unsaved draft – Java');
    await expect(input).toBeFocused();
    expect(await input.evaluate(element => [element.selectionStart, element.selectionEnd])).toEqual([3, 8]);
    expect(page.url()).toBe(url + '/todos?filter=active');
    expect(reads).toBe(before);
    expect(await page.evaluate(() => globalThis.documentSentinel)).toBe('same Todo document');
    await page.getByRole('button', { name: 'Add task', exact: true }).click();
    await expect(page.getByText('Unsaved draft – Java', { exact: true })).toBeVisible();
    expect(errors).toEqual([]);
  }, { mode: 'fast' });
});

qualifyHotReload({ development, root, port: counterPort });
qualifyEditorPreview({ development, port: counterPort });
