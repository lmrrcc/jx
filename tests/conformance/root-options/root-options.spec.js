import {test, expect} from '@playwright/test';
import {build} from 'esbuild';
import {readFile} from 'node:fs/promises';
import {createRequire} from 'node:module';
import {fileURLToPath} from 'node:url';

const require = createRequire(import.meta.url);
const variants = [
  {name: 'development', environment: 'development', entry: 'react-dom/client'},
  {name: 'production', environment: 'production', entry: 'react-dom/client'},
  {name: 'profiling', environment: 'production', entry: 'react-dom/profiling'}
];
const bundles = new Map();
let versions;

test.beforeAll(async () => {
  const react = JSON.parse(await readFile(require.resolve('react/package.json'), 'utf8'));
  const dom = JSON.parse(await readFile(require.resolve('react-dom/package.json'), 'utf8'));
  versions = {react: react.version, reactDom: dom.version};
  // An upgrade requires reviewing this pin-specific availability expectation.
  expect(versions).toEqual({react: '19.3.1', reactDom: '19.3.1'});
  for (const variant of variants) {
    if (variant.name === 'profiling' && !Object.hasOwn(dom.exports ?? {}, './profiling')) continue;
    const publicEntry = require.resolve(variant.entry);
    const result = await build({
      entryPoints: [fileURLToPath(new URL('./entry.js', import.meta.url))],
      bundle: true, platform: 'browser', format: 'iife', write: false, metafile: true,
      alias: {'root-client': variant.entry},
      define: {'process.env.NODE_ENV': JSON.stringify(variant.environment), '__ROOT_CLIENT_ENTRY__': JSON.stringify(variant.entry)},
      logLevel: 'silent'
    });
    bundles.set(variant.name, {script: result.outputFiles[0].text, publicEntry,
      inputs: Object.keys(result.metafile.inputs).sort()});
  }
});

for (const variant of variants) for (const mode of ['createRoot', 'hydrateRoot']) {
  test(`${variant.name} ${mode}: record public option reads through a committed root`, async ({page}, info) => {
    const bundle = bundles.get(variant.name);
    test.skip(!bundle, 'The installed package does not export the public profiling entry point; no profiling evidence');
    const errors = [];
    page.on('pageerror', error => errors.push('pageerror: ' + error.message));
    page.on('console', message => { if (message.type() === 'error') errors.push('console: ' + message.text()); });
    await page.setContent('<!doctype html><html><head><meta charset="utf-8"></head><body><div id="app"></div></body></html>');
    await page.addScriptTag({content: bundle.script});
    await page.evaluate(api => globalThis.__rootOptionProbe.start(api), mode);
    let mounted;
    let completed;
    try {
      await expect(page.getByLabel('Known prefix')).toHaveValue('ready');
      await expect.poll(() => page.evaluate(() => globalThis.__rootOptionProbe.snapshot().mounts)).toBe(1);
      mounted = await page.evaluate(() => globalThis.__rootOptionProbe.snapshot());
      expect(mounted.reactVersion).toBe(versions.react);
      expect(mounted.domVersion).toBe(versions.reactDom);
      expect(mounted.rootEntry).toBe(variant.entry);
      expect(mounted.environment).toBe(variant.environment);
      expect(mounted.renderedId).toContain(mounted.identifierPrefix);
      expect(mounted.hydratedOriginal).toBe(mode === 'hydrateRoot' ? true : null);
      expect(mounted.optionReads).toContain('identifierPrefix');
      expect(mounted.optionReads).toContain('onCaughtError');
      if (mode === 'hydrateRoot') expect(mounted.optionReads).toContain('formState');

      await page.getByRole('button', {name: 'Transition update', exact: true}).click();
      await expect(page.getByTestId('count')).toHaveText('1');
      await page.getByRole('button', {name: 'Trigger caught error', exact: true}).click();
      await expect(page.getByTestId('caught')).toHaveText('caught');
      await expect.poll(() => page.evaluate(() => globalThis.__rootOptionProbe.snapshot().caught)).toEqual([
        {message: 'public root option control', stack: true}
      ]);
      completed = await page.evaluate(() => globalThis.__rootOptionProbe.snapshot());
      expect(completed.suppliedOptions).toContain('onDefaultTransitionIndicator');
      expect(completed.optionReads).not.toContain('onDefaultTransitionIndicator');
      expect(completed.indicatorCalls).toBe(0);
      expect(completed.indicatorCleanups).toBe(0);
      expect(completed.uncaught).toEqual([]);
      expect(completed.recoverable).toEqual([]);
      expect(errors).toEqual([]);
    } finally {
      const unmounted = await page.evaluate(() => globalThis.__rootOptionProbe.unmount());
      await info.attach('public-root-option-observations', {
        body: JSON.stringify({versions, variant, publicEntry: bundle.publicEntry, bundleInputs: bundle.inputs,
          mounted, completed, unmounted, errors}, null, 2), contentType: 'application/json'
      });
      expect(unmounted.childCount).toBe(0);
      expect(unmounted.mounts).toBe(1);
      expect(unmounted.cleanups).toBe(1);
      expect(errors).toEqual([]);
    }
  });
}
