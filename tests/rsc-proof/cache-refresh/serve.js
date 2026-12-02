// Native-only React/Flight oracle. This loopback fixture supplies no JX cache,
// refetch adapter or private dispatcher. No production API is implemented here.
import {createServer} from 'node:http';
import {fileURLToPath} from 'node:url';
import {Transform} from 'node:stream';
import {readFile} from 'node:fs/promises';
import webpack from 'webpack';
import {cache, cacheSignal, createElement as h, Suspense, use} from 'react';
import {renderToPipeableStream} from 'react-server-dom-webpack/server.node';

const port = Number(process.env.CACHE_REFRESH_PORT || 59194);
const origin = 'http://127.0.0.1:' + port;
const assets = new Map();
for (const mode of [process.env.NODE_ENV || 'development']) {
  // Use the actual supported webpack client runtime; an esbuild-only import of
  // client.browser lacks its required webpack chunk-loading integration.
  const output = fileURLToPath(new URL('./target/' + mode + '/', import.meta.url));
  const compiler = webpack({mode, entry: fileURLToPath(new URL('./browser.js', import.meta.url)),
    target: 'web', devtool: false, output: {path: output, filename: 'application.js'}});
  await new Promise((resolve, reject) => compiler.run((error, stats) => {
    compiler.close(closeError => error || closeError || stats.hasErrors()
      ? reject(error || closeError || new Error(stats.toString({all: false, errors: true}))) : resolve());
  }));
  assets.set(mode, await readFile(output + '/application.js'));
}
const requests = new Map();
const arrivals = new Map();
let sequence = 0;
const cached = cache(() => ({token: ++sequence}));
function Gate({entry}) { return h('output', {'data-testid': 'released-' + entry.side}, use(entry.promise)); }
function Page({entry}) {
  const first = cached(), second = cached(), signal = cacheSignal();
  entry.token = first.token; entry.same = first === second; entry.hasSignal = signal !== null;
  signal.addEventListener('abort', () => { entry.aborts++; }, {once: true});
  return h('article', {'data-testid': 'server-' + entry.side},
    h('output', {'data-testid': 'token-' + entry.side}, String(first.token)),
    h(Suspense, {fallback: h('p', {'data-testid': 'pending-' + entry.side}, 'pending')}, h(Gate, {entry})));
}
function snapshot(entry) {
  return {side: entry.side, phase: entry.phase, token: entry.token, same: entry.same,
    hasSignal: entry.hasSignal, aborts: entry.aborts, hostAborts: entry.hostAborts,
    finished: entry.finished, errors: entry.errors};
}
const server = createServer(async (req, res) => {
  try {
    if (req.headers.host !== '127.0.0.1:' + port || !req.url.startsWith('/') || req.url.length > 1024) {
      res.writeHead(400).end(); return;
    }
    const url = new URL(req.url, origin);
    if (url.pathname === '/' && req.method === 'GET') {
      const mode = url.searchParams.get('mode') || 'development';
      if (!assets.has(mode)) { res.writeHead(400).end(); return; }
      res.writeHead(200, {'Content-Type': 'text/html', 'Cache-Control': 'no-store'});
      res.end('<!doctype html><html><head><link rel="icon" href="data:,"></head><body>' +
        '<output id="public-contract"></output><div id="a"></div><div id="b"></div>' +
        '<script type="module" src="/asset?mode=' + mode + '"></script></body></html>'); return;
    }
    if (url.pathname === '/asset' && req.method === 'GET') {
      const asset = assets.get(url.searchParams.get('mode'));
      if (!asset) { res.writeHead(404).end(); return; }
      res.writeHead(200, {'Content-Type': 'text/javascript'}).end(asset); return;
    }
    const session = url.searchParams.get('session');
    if (!/^[a-f0-9-]{36}$/.test(session || '')) { res.writeHead(400).end(); return; }
    if (url.pathname === '/state' && req.method === 'GET') {
      const entries = [...requests.values()].filter(entry => entry.session === session).map(snapshot);
      res.writeHead(200, {'Content-Type': 'application/json', 'Cache-Control': 'no-store'})
        .end(JSON.stringify({arrivals: arrivals.get(session) || 0, requests: entries})); return;
    }
    // Count incoming Flight attempts before rejecting duplicate or invalid
    // request keys; the no-refetch witness must include failed attempts too.
    if (url.pathname === '/flight') {
      if (!arrivals.has(session) && arrivals.size >= 32) { res.writeHead(503).end(); return; }
      const count = arrivals.get(session) || 0;
      if (count >= 256) { res.writeHead(429).end(); return; }
      arrivals.set(session, count + 1);
    }
    const side = url.searchParams.get('side'), phase = url.searchParams.get('phase');
    if (!['a', 'b'].includes(side) || !['0', '1'].includes(phase)) { res.writeHead(400).end(); return; }
    const key = session + ':' + side + ':' + phase;
    if (url.pathname === '/release' && req.method === 'POST') {
      if (req.headers.origin !== origin) { res.writeHead(403).end(); return; }
      const entry = requests.get(key);
      if (!entry || entry.finished) { res.writeHead(409).end(); return; }
      entry.resolve('released'); res.writeHead(204).end(); return;
    }
    if (url.pathname !== '/flight' || req.method !== 'GET') { res.writeHead(404).end(); return; }
    if (requests.has(key) || requests.size >= 32) { res.writeHead(409).end(); return; }
    let resolve;
    const entry = {session, side, phase, token: null, same: false, hasSignal: false, aborts: 0, hostAborts: 0,
      errors: [], finished: false, promise: new Promise(yes => { resolve = yes; }), resolve};
    // Resolve is assigned after the Promise constructor has synchronously executed.
    entry.resolve = resolve; requests.set(key, entry);
    let bytes = 0, stopped = false;
    const output = new Transform({transform(chunk, encoding, done) {
      bytes += chunk.length; done(bytes > 65536 ? new Error('Oracle output bound') : null, chunk);
    }});
    const stream = renderToPipeableStream(h(Page, {entry}), {}, {onError(error) {
      if (entry.errors.length < 4) entry.errors.push(String(error)); return 'CACHE_ORACLE_ERROR';
    }});
    const stop = () => {
      if (stopped) return; stopped = true; clearTimeout(timer);
      if (!entry.finished) { entry.hostAborts++; stream.abort(); entry.resolve('closed'); }
      output.destroy();
    };
    const timer = setTimeout(() => { stop(); res.destroy(); }, 15000);
    output.on('error', () => { stop(); res.destroy(); });
    res.on('finish', () => { entry.finished = true; clearTimeout(timer); });
    res.on('close', stop); res.on('error', stop);
    res.writeHead(200, {'Content-Type': 'text/x-component', 'Cache-Control': 'no-store'});
    output.pipe(res); stream.pipe(output);
  } catch (error) { res.destroy(error); }
});
server.listen(port, '127.0.0.1');
