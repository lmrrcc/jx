import { createRequire } from 'node:module';
import { createInterface } from 'node:readline';
import path from 'node:path';
const [npmRoot, metadata, owned] = process.argv.slice(2);
const { context } = createRequire(path.join(npmRoot, 'package.json'))('esbuild');
const build = await context({
  entryPoints: [path.join(owned, 'entry.mjs')], bundle: true, platform: 'browser', format: 'iife',
  globalName: '__JX_BUNDLE__', footer: { js: 'globalThis.__JX_BUNDLE__ = __JX_BUNDLE__;' },
  sourcemap: true, outfile: path.join(metadata, 'bundle/application.js'), logLevel: 'silent',
  alias: { react: path.join(metadata, 'react.cjs'), 'react-dom/client': path.join(metadata, 'react-dom-client.cjs'),
    'react-dom': path.join(metadata, 'react-dom.cjs') }
});
try {
  for await (const line of createInterface({ input: process.stdin, crlfDelay: Infinity })) {
    if (line.length > 2048) throw new Error('Oversized bundler request');
    const { revision, configuration } = JSON.parse(line);
    if (!/^[a-f0-9]{64}$/.test(revision) || !/^[a-f0-9]{64}$/.test(configuration)) throw new Error('Invalid revision');
    const started = performance.now();
    let diagnostics = [];
    try { await build.rebuild(); }
    catch (error) { diagnostics = (error.errors || [{ text: String(error) }]).slice(0, 100).map(e => e.text.slice(0, 2000)); }
    process.stdout.write(JSON.stringify({ revision, configuration, success: !diagnostics.length, diagnostics,
      javaMs: 0, teaVmMs: 0, bundleMs: Math.round(performance.now() - started) }) + '\n');
  }
} finally { await build.dispose(); }
