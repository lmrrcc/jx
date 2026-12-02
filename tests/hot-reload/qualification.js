import { test, expect } from '@playwright/test';
import { readFile, writeFile, mkdir, mkdtemp, cp, unlink } from 'node:fs/promises';
import { execFile } from 'node:child_process';
import { createServer } from 'node:http';
import { promisify } from 'node:util';
import path from 'node:path';
import os from 'node:os';

const execute = promisify(execFile);
const warmup = 5;
const measured = 30;

export async function browserMemory(page) {
  const session = await page.context().newCDPSession(page);
  try {
    await session.send('Performance.enable');
    await session.send('HeapProfiler.collectGarbage');
    const { metrics } = await session.send('Performance.getMetrics');
    const values = Object.fromEntries(metrics.map(metric => [metric.name, metric.value]));
    return { heapUsedBytes: values.JSHeapUsedSize, nodes: values.Nodes,
      scripts: await page.evaluate(() => document.scripts.length) };
  } finally { await session.detach(); }
}

function distribution(samples) {
  const values = samples.filter(sample => !sample.warmup).map(sample => sample.elapsedMs).sort((a, b) => a - b);
  return { count: values.length, p50: values[Math.ceil(values.length * .50) - 1], p95: values[Math.ceil(values.length * .95) - 1], max: values.at(-1) };
}

async function measurement(page, file, value, eventName, warmup) {
  const before = await page.evaluate(name => globalThis.qualificationEvents[name]?.count || 0, eventName);
  const started = performance.now();
  const committed = page.evaluate(({ name, before }) => new Promise(resolve => {
    const event = globalThis.qualificationEvents[name];
    if (event?.count > before) return resolve(event.detail);
    window.addEventListener(name, event => resolve(event.detail), { once: true });
  }), { name: eventName, before });
  await writeFile(file, value);
  const detail = await committed;
  return { warmup, elapsedMs: performance.now() - started, version: detail.version, resources: detail.resources,
    browserRestoreMs: detail.restoreMs, browserVisibleMs: detail.visibleMs };
}

/** End-to-end browser measurements, separate from conformance assertions and cold startup. */
export function qualifyHotReload({ development, root, port }) {
  for (const scenario of ['counter', 'todo', 'components100']) {
    test('qualification: ' + scenario + ' Java and CSS updates retain state with a persistent worker', async ({ page, browser }) => {
      test.setTimeout(600_000);
      await page.addInitScript(() => {
        globalThis.qualificationInitialPaint = false;
        window.addEventListener('jx:hot-update', () => { globalThis.qualificationInitialPaint = true; }, { once: true });
      });
      expect(Number.parseInt(process.versions.node, 10), 'Qualification requires Node.js 22 or newer').toBeGreaterThanOrEqual(22);
      const example = scenario === 'todo' ? 'todo-app' : 'counter-app';
      const prepare = scenario === 'components100' ? project => execute('java', ['tools/HotReloadFixture.java', project], { cwd: root }) : undefined;
      await development(example, port, async ({ project, url, serverReadyMs }) => {
        let reads = 0;
        if (scenario === 'todo') {
          await page.route(url + '/api/session', route => route.fulfill({ json: { username: 'qualification', csrfToken: 'test-only' } }));
          await page.route(url + '/api/todos', route => {
            reads++;
            return route.fulfill({ json: [{ id: 'retained', title: 'Retained task', completed: false, version: 0 }] });
          });
        }
        const opened = performance.now();
        await page.goto(url + (scenario === 'todo' ? '/todos?filter=active' : '/'));
        await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
        await page.waitForFunction(() => globalThis.qualificationInitialPaint);
        const coldVisibleMs = serverReadyMs + performance.now() - opened;
        const state = scenario === 'todo' ? page.getByRole('textbox', { name: 'What needs doing?' })
          : page.getByRole('button', { name: scenario === 'counter' ? 'Increment First counter' : 'Counter 50', exact: true });
        if (scenario === 'todo') {
          await expect(page.getByText('Retained task')).toBeVisible();
          await state.fill('Unsaved qualification draft');
          await state.evaluate(element => element.setSelectionRange(3, 8));
        } else { await state.click(); await state.click(); }
        const initialReads = reads;
        await page.evaluate(() => {
          globalThis.qualificationEvents = {};
          for (const name of ['jx:hot-update', 'jx:resource-update']) window.addEventListener(name, event => {
            const previous = globalThis.qualificationEvents[name];
            globalThis.qualificationEvents[name] = { count: (previous?.count || 0) + 1, detail: event.detail };
          });
        });
        const checkState = async () => {
          await expect(state).toBeFocused();
          if (scenario === 'todo') {
            await expect(state).toHaveValue('Unsaved qualification draft');
            expect(await state.evaluate(element => [element.selectionStart, element.selectionEnd])).toEqual([3, 8]);
            expect(reads).toBe(initialReads);
            expect(page.url()).toBe(url + '/todos?filter=active');
          } else if (scenario === 'counter') {
            await expect(page.getByRole('region', { name: 'First counter' }).getByRole('status')).toHaveText('2');
          } else {
            await expect(state).toHaveText('Counter 50: 2');
            await expect(page.getByRole('button')).toHaveCount(100);
            await expect(page.getByRole('button', { name: 'Counter 99', exact: true })).toHaveText('Counter 99: 0');
          }
        };
        const source = path.join(project, 'src/main/jx/jx/example', scenario === 'todo' ? 'todo/Page.jx' : 'counter/App.jx');
        const original = await readFile(source, 'utf8');
        const timings = { java: [], css: [] };
        for (let index = 0; index < warmup + measured; index++) {
          const label = 'Measured revision ' + index;
          const content = scenario === 'todo' ? original.replace('One thing at a time.', label)
            : scenario === 'counter' ? original.replace('Two counters. One Java application.</h1>', '{"' + label + '"}</h1>')
            : original.replace('Revision 0', label);
          expect(content).not.toBe(original);
          timings.java.push(await measurement(page, source, content, 'jx:hot-update', index < warmup));
          await expect(page.getByRole('heading', { level: 1 })).toHaveText(label);
          await checkState();
        }
        const css = path.join(project, 'src/main/web', scenario === 'todo' ? 'styles.css' : 'style.css');
        const stylesheet = await readFile(css, 'utf8');
        const node = await state.elementHandle();
        const version = (await (await fetch(url + '/__jx_dev/version')).json()).version;
        for (let index = 0; index < warmup + measured; index++) {
          timings.css.push(await measurement(page, css, stylesheet + '\nh1 { color: rgb(' + index + ', 45, 67); }\n', 'jx:resource-update', index < warmup));
          await expect(page.getByRole('heading', { level: 1 })).toHaveCSS('color', 'rgb(' + index + ', 45, 67)');
          expect(await state.evaluate((current, previous) => current === previous, node)).toBe(true);
          await checkState();
        }
        await node.dispose();
        expect((await (await fetch(url + '/__jx_dev/version')).json()).version).toBe(version);
        const log = await readFile(path.join(project, 'development.log'), 'utf8');
        expect((log.match(/Building JX browser assets with/g) || []).length).toBe(1);
        expect(log).not.toContain('fallback');
        const stages = [...log.matchAll(/JX fast timing revision=([a-f0-9]+) javaMs=(\d+) teaVmMs=(\d+) bundleMs=(\d+) version=(\d+) scanMs=(\d+) quietMs=(\d+) publishMs=(\d+)/g)]
          .map(([, revision, javaMs, teaVmMs, bundleMs, version, scanMs, quietMs, publishMs]) => ({ revision,
            javaMs: +javaMs, teaVmMs: +teaVmMs, bundleMs: +bundleMs, version: +version, scanMs: +scanMs, quietMs: +quietMs, publishMs: +publishMs }));
        expect(stages.length).toBe(warmup + measured);
        expect(stages.map(stage => stage.version)).toEqual(timings.java.map(sample => sample.version));
        const compiler = [...log.matchAll(/JX TeaVM stages: prepareMs=(\d+) dependencyMs=(\d+) compileMs=(\d+) mapMs=(\d+) commitMs=(\d+) heapUsedBytes=(\d+) heapMaxBytes=(\d+)/g)]
          .map(([, prepareMs, dependencyMs, compileMs, mapMs, commitMs, heapUsedBytes, heapMaxBytes]) =>
            ({ prepareMs: +prepareMs, dependencyMs: +dependencyMs, compileMs: +compileMs, mapMs: +mapMs, commitMs: +commitMs,
              heapUsedBytes: +heapUsedBytes, heapMaxBytes: +heapMaxBytes }));
        expect(compiler.length).toBe(warmup + measured + 1);
        expect(Math.max(...compiler.map(sample => sample.heapMaxBytes))).toBeLessThanOrEqual(768 * 1024 * 1024);
        const jdk = await execute('java', ['-version'], { cwd: root });
        const java = distribution(timings.java), cssSummary = distribution(timings.css);
        const javaBudget = scenario === 'counter' ? 1000 : 2000;
        const report = { scenario, machine: { system: os.type(), release: os.release(), arch: os.arch(), cpus: os.cpus().length,
          model: os.cpus()[0]?.model, load: os.loadavg(), java: jdk.stderr.trim(), node: process.version, browser: browser.version() }, coldVisibleMs,
          warmup, java: { ...java, targetP95Ms: javaBudget, targetMet: java.p95 <= javaBudget },
          css: { ...cssSummary, targetP95Ms: 200, targetMet: cssSummary.p95 <= 200 }, timings, stages, compiler };
        const file = test.info().outputPath('qualification-timings.json');
        await writeFile(file, JSON.stringify(report, null, 2));
        await test.info().attach('qualification-timings.json', { path: file, contentType: 'application/json' });
        await test.info().attach('development.log', { path: path.join(project, 'development.log'), contentType: 'text/plain' });
      }, { mode: 'fast', prepare });
    });
  }

  test('qualification: event stream rotation reconnects promptly and keeps resource updates responsive', async ({ page }) => {
    await page.addInitScript(() => {
      globalThis.qualificationSse = { errorAt: 0, gaps: [], events: [] };
      const NativeEventSource = globalThis.EventSource;
      globalThis.EventSource = class extends NativeEventSource {
        constructor(...arguments_) {
          super(...arguments_);
          this.addEventListener('error', () => {
            globalThis.qualificationSse.events.push({ type: 'error', at: performance.now(), state: this.readyState });
            globalThis.qualificationSse.errorAt ||= performance.now();
          });
          this.addEventListener('open', () => {
            const state = globalThis.qualificationSse;
            state.events.push({ type: 'open', at: performance.now() });
            if (state.errorAt) { state.gaps.push(performance.now() - state.errorAt); state.errorAt = 0; }
          });
        }
      };
    });
    await development('counter-app', port, async ({ project, url }) => {
      await page.goto(url);
      const button = page.getByRole('button', { name: 'Increment First counter', exact: true });
      await button.click();
      try {
        await expect.poll(() => page.evaluate(() => globalThis.qualificationSse.gaps.length), { timeout: 45_000, intervals: [100] }).toBeGreaterThan(0);
      } finally {
        await test.info().attach('event-stream-history.json', {
          body: JSON.stringify(await page.evaluate(() => globalThis.qualificationSse)), contentType: 'application/json'
        });
      }
      const gaps = await page.evaluate(() => globalThis.qualificationSse.gaps);
      expect(gaps[0], 'Routine SSE rotation must not leave a multi-second polling-only gap').toBeLessThan(1000);
      const css = path.join(project, 'src/main/web/style.css');
      await writeFile(css, await readFile(css, 'utf8') + '\nh1 { color: rgb(12, 34, 56); }\n');
      await expect(page.getByRole('heading', { level: 1 })).toHaveCSS('color', 'rgb(12, 34, 56)');
      await expect(button).toBeFocused();
      await expect(page.getByRole('region', { name: 'First counter' }).getByRole('status')).toHaveText('1');
      await page.evaluate(() => window.dispatchEvent(new PageTransitionEvent('pagehide', { persisted: true })));
      await writeFile(css, await readFile(css, 'utf8') + '\nh1 { color: rgb(65, 43, 21); }\n');
      await page.evaluate(() => window.dispatchEvent(new PageTransitionEvent('pageshow', { persisted: true })));
      await expect(page.getByRole('heading', { level: 1 })).toHaveCSS('color', 'rgb(65, 43, 21)');
      await expect(page.getByRole('region', { name: 'First counter' }).getByRole('status')).toHaveText('1');
      const file = test.info().outputPath('reconnect-timings.json');
      await writeFile(file, JSON.stringify({ gaps }, null, 2));
      await test.info().attach('reconnect-timings.json', { path: file, contentType: 'application/json' });
    }, { mode: 'fast' });
  });

  test('qualification: fast edits agree with clean Maven builds for constants, generics, renames, deletion and errors', async ({ page, context }) => {
    test.setTimeout(600_000);
    await development('counter-app', port, async ({ project, url }) => {
      await page.goto(url);
      const increment = page.getByRole('button', { name: 'Increment First counter', exact: true });
      await increment.click(); await increment.click();
      const app = path.join(project, 'src/main/jx/jx/example/counter/App.jx');
      const original = await readFile(app, 'utf8');
      const java = path.join(project, 'src/main/java/jx/example/counter');
      const clean = await mkdtemp(path.join(root, '.cache/hot-reload/clean-'));
      await cp(path.join(project, 'pom.xml'), path.join(clean, 'pom.xml'));
      await mkdir(path.join(clean, 'src/main/jx/jx/example/counter'), { recursive: true });
      await cp(path.join(project, 'src'), path.join(clean, 'src'), { recursive: true });
      const site = path.join(clean, 'target/site');
      const server = createServer(async (request, response) => {
        try {
          const pathname = decodeURIComponent(new URL(request.url, 'http://localhost').pathname);
          const file = path.resolve(site, '.' + (pathname === '/' ? '/index.html' : pathname));
          if (!file.startsWith(site + path.sep)) { response.writeHead(403).end(); return; }
          const type = { '.html': 'text/html', '.js': 'text/javascript', '.mjs': 'text/javascript', '.css': 'text/css', '.svg': 'image/svg+xml' }[path.extname(file)] || 'application/octet-stream';
          const bytes = await readFile(file);
          response.writeHead(200, { 'Content-Type': type, 'Cache-Control': 'no-store' }); response.end(bytes);
        } catch { response.writeHead(404).end(); }
      });
      await new Promise((resolve, reject) => { server.once('error', reject); server.listen(0, '127.0.0.1', resolve); });
      const cleanUrl = 'http://127.0.0.1:' + server.address().port;
      let helper = 'Box';
      const source = (name, value, bound = '') => 'package jx.example.counter; public final class ' + name
        + ' { public static final int VALUE = ' + value + '; public static <T' + bound + '> T same(T value) { return value; } }';
      const cleanApp = path.join(clean, path.relative(project, app));
      const cases = [
        { name: 'constant', value: 3 },
        { name: 'constant-and-generic-bound', value: 7, bound: ' extends CharSequence' },
        { name: 'rename', value: 9, rename: true },
        { name: 'delete', fail: true, remove: true, diagnostic: 'Renamed' },
        { name: 'mapped-error', fail: true, invalid: true, diagnostic: 'missingSymbol' },
        { name: 'recovery', value: 11 }
      ];
      try {
        for (const candidate of cases) {
          if (candidate.rename) {
            await unlink(path.join(java, helper + '.java'));
            await unlink(path.join(clean, path.relative(project, java), helper + '.java'));
            helper = 'Renamed';
          }
          if (candidate.remove) {
            await unlink(path.join(java, helper + '.java'));
            await unlink(path.join(clean, path.relative(project, java), helper + '.java'));
          } else {
            const content = source(helper, candidate.value || 9, candidate.bound || '');
            await writeFile(path.join(java, helper + '.java'), content);
            await writeFile(path.join(clean, path.relative(project, java), helper + '.java'), content);
          }
          const expression = candidate.invalid ? 'missingSymbol' : helper + '.same("Value " + ' + helper + '.VALUE)';
          const content = original.replace('Two counters. One Java application.</h1>', '{' + expression + '}</h1>');
          await writeFile(app, content); await writeFile(cleanApp, content);
          if (candidate.fail) await expect(page.locator('#__jx_dev_notice')).toContainText('JX build failed');
          else await expect(page.getByRole('heading', { level: 1 })).toHaveText('Value ' + candidate.value);
          await expect(page.getByRole('region', { name: 'First counter' }).getByRole('status')).toHaveText('2');
          let result;
          try {
            const output = await execute(path.join(root, 'mvnw'), ['-B', '-ntp', '-Dmaven.repo.local=' + path.join(root, '.cache/maven-repository'),
              '-f', path.join(clean, 'pom.xml'), 'clean', 'package'], { cwd: root, timeout: 180_000, maxBuffer: 4 * 1024 * 1024 });
            result = { success: true, text: output.stdout + output.stderr };
          } catch (failure) {
            if (failure.killed || !Number.isInteger(failure.code)) throw failure;
            result = { success: false, text: failure.stdout + failure.stderr };
          }
          const file = test.info().outputPath('clean-' + candidate.name + '.log');
          await writeFile(file, result.text);
          await test.info().attach('clean-' + candidate.name, { path: file, contentType: 'text/plain' });
          expect(result.success, result.text).toBe(!candidate.fail);
          if (candidate.fail) {
            expect(result.text).toContain(candidate.diagnostic);
            expect(result.text).toContain('App.jx');
            await expect.poll(() => readFile(path.join(project, 'development.log'), 'utf8')).toContain(candidate.diagnostic);
          } else {
            const fresh = await context.newPage();
            try {
              await fresh.goto(cleanUrl);
              await expect(fresh.getByRole('heading', { level: 1 })).toHaveText(await page.getByRole('heading', { level: 1 }).textContent());
              const button = fresh.getByRole('button', { name: 'Increment First counter', exact: true });
              await button.click(); await button.click();
              await expect(fresh.getByRole('region', { name: 'First counter' }).getByRole('status')).toHaveText('2');
            } finally { await fresh.close(); }
          }
        }
      } finally {
        server.closeAllConnections();
        await new Promise(resolve => server.close(resolve));
      }
    }, { mode: 'fast' });
  });
}
