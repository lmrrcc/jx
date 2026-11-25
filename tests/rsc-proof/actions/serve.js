// Loopback proof adapter, not a production authentication or Spring integration.
// React/webpack own Flight serialization and references; this host owns HTTP,
// admission, request identity, cancellation and the build-owned action allowlist.
import {createServer} from 'node:http';
import {randomBytes, timingSafeEqual} from 'node:crypto';
import {readFile, stat} from 'node:fs/promises';
import {resolve} from 'node:path';
import {pathToFileURL} from 'node:url';
import {Transform} from 'node:stream';
import {createElement} from 'react';
import {decodeReply, registerClientReference, renderToPipeableStream} from 'react-server-dom-webpack/server.node';
import * as java from './jx-actions.js';
import * as reference from './reference-actions.js';
import {runRequest} from './context.js';

const here = resolve(process.env.ACTIONS_ROOT || 'tests/rsc-proof/actions');
const site = resolve(here, '../target/actions-site');
const port = Number(process.env.ACTIONS_PORT || 59185);
const origin = 'http://127.0.0.1:' + port;
const testKey = process.env.ACTIONS_TEST_KEY;
if (!/^[a-zA-Z0-9-]{32,80}$/.test(testKey || '')) throw new Error('Explicit fixture test key required');
const sides = new Map([['jx', java], ['reference', reference]]);
const allowed = new Map([
  ['notes.preview.v1', {name: 'preview', schema: 'note-preview-input.v1/note-preview-output.v1', arity: 1}],
  ['notes.save.v1', {name: 'save', schema: 'note-state.v1', arity: 2}]
]);
// No caller supplies a module/export. Native POST/decodeAction module manifests
// are a separate slice; this decoder deliberately has no reference exports.
const sessions = new Map(), gates = new Map(), nextGates = new Map(), recentErrors = new Map();
let active = 0;
const token = () => randomBytes(24).toString('hex');
const same = (a, b) => typeof a === 'string' && typeof b === 'string' && /^[a-zA-Z0-9-]+$/.test(a) && a.length === b.length && timingSafeEqual(Buffer.from(a), Buffer.from(b));
const json = (response, status, value) => response.writeHead(status, {'Content-Type': 'application/json', 'Cache-Control': 'no-store'}).end(JSON.stringify(value));
class Rejection extends Error { constructor(status) { super('Request rejected'); this.status = status; } }
async function body(request, limit) {
  if (Number(request.headers['content-length'] || 0) > limit) throw new Rejection(413);
  const chunks = []; let size = 0;
  for await (const chunk of request) {
    size += chunk.length;
    if (size > limit) throw new Rejection(413);
    chunks.push(chunk);
  }
  return Buffer.concat(chunks, size);
}
function session(request) {
  const match = /(?:^|;\s*)jx_session=([a-f0-9]{48})(?:;|$)/.exec(request.headers.cookie || '');
  const value = match && sessions.get(match[1]);
  if (!value || value.expires <= Date.now()) throw new Rejection(401);
  return value;
}
function authenticatedPost(request, value) {
  if (request.headers.origin !== origin || !same(request.headers['x-jx-csrf'], value.csrf)) throw new Rejection(403);
}
function checkedManifest(value, expected) {
  if (!value || typeof value !== 'object' || Array.isArray(value) || Object.keys(value).length !== 2) throw new Error('Invalid action client manifest');
  for (const name of expected) {
    const entry = value[name];
    if (!Object.hasOwn(value, name) || !entry || entry.name !== '*' || typeof entry.id !== 'string' ||
        !['./jx-client.js', './reference-client.js'].includes(entry.id) || !Array.isArray(entry.chunks) ||
        entry.chunks.length < 2 || entry.chunks.length > 16 || entry.chunks.length % 2) throw new Error('Invalid action client reference');
    for (let i = 0; i < entry.chunks.length; i += 2) {
      if (typeof entry.chunks[i] !== 'string' || !/^[a-zA-Z0-9_-]{1,100}$/.test(entry.chunks[i]) ||
          typeof entry.chunks[i + 1] !== 'string' || !/^[a-zA-Z0-9_.-]{1,150}\.js$/.test(entry.chunks[i + 1])) throw new Error('Invalid action client chunk');
    }
  }
  return value;
}
function argumentsFor(action, args) {
  if (!Array.isArray(args) || args.length !== action.arity || typeof args[0] !== 'string' || args[0].length > 65536) throw new Rejection(400);
  if (action.arity === 2) {
    if (!(args[1] instanceof FormData)) throw new Rejection(400);
    const entries = [...args[1]];
    if (entries.length !== 2 || entries.some(([name, value]) => !['note', 'title'].includes(name) || typeof value !== 'string' || value.length > 128) ||
        args[1].getAll('note').length !== 1 || args[1].getAll('title').length !== 1) throw new Rejection(400);
  }
  return args;
}
async function start() {
  const names = [...sides.keys()].map(side => pathToFileURL(resolve(here, side + '-client.js')).href);
  const manifestFile = resolve(site, 'react-client-manifest.json');
  if ((await stat(manifestFile)).size > 65536) throw new Error('Client manifest too large');
  const manifest = checkedManifest(JSON.parse(await readFile(manifestFile, 'utf8')), names);
  const clients = new Map([...sides.keys()].map((side, i) => [side, registerClientReference(() => { throw new Error('Client component invoked on server'); }, names[i], 'NotesForm')]));
  const http = createServer(async (request, response) => {
    let dispose = () => {};
    try {
      if (request.headers.host !== '127.0.0.1:' + port || !request.url.startsWith('/') || request.url.length > 2048) throw new Rejection(400);
      const url = new URL(request.url, origin);
      if (request.method === 'GET' && url.pathname === '/health') { json(response, 200, {ready: true}); return; }
      if (url.pathname.startsWith('/__test/')) {
        if (request.method !== 'POST' || !same(request.headers['x-fixture-key'], testKey)) throw new Rejection(404);
        const input = JSON.parse((await body(request, 512)).toString('utf8'));
        if (url.pathname === '/__test/session') {
          if (!['alice', 'bob'].includes(input.subject)) throw new Rejection(400);
          for (const [key, value] of sessions) if (value.expires <= Date.now()) sessions.delete(key);
          if (sessions.size >= 64) throw new Rejection(503);
          const id = token(), csrf = token();
          sessions.set(id, {id, csrf, subject: input.subject, tenant: input.subject === 'alice' ? 'alpha' : 'beta', expires: Date.now() + 600_000});
          response.setHeader('Set-Cookie', 'jx_session=' + id + '; HttpOnly; SameSite=Strict; Path=/; Max-Age=600');
          json(response, 200, {csrf}); return;
        }
        const value = session(request);
        if (url.pathname === '/__test/reset') {
          if (active !== 0) throw new Rejection(409);
          for (const gate of gates.values()) { clearTimeout(gate.timer); gate.reject(new Error('Fixture reset')); }
          gates.clear(); nextGates.clear(); recentErrors.clear(); java.reset(); reference.reset();
          json(response, 200, {reset: true}); return;
        }
        if (url.pathname === '/__test/gate') {
          if (!sides.has(input.side) || gates.size >= 8 || nextGates.has(value.id + ':' + input.side)) throw new Rejection(400);
          const id = token(); let release, reject;
          const ready = new Promise((resolve, fail) => { release = resolve; reject = fail; });
          ready.catch(() => {}); // Owned gate may be aborted before the handler subscribes.
          const gate = {id, owner: value.id, ready, release, reject, active: false};
          gate.timer = setTimeout(() => {
            gate.reject(new Error('Gate expired')); gates.delete(id);
            if (nextGates.get(value.id + ':' + input.side) === gate) nextGates.delete(value.id + ':' + input.side);
          }, 10000);
          gates.set(id, gate); nextGates.set(value.id + ':' + input.side, gate);
          json(response, 200, {id}); return;
        }
        if (url.pathname === '/__test/release') {
          const gate = gates.get(input.id);
          if (!gate || gate.owner !== value.id) throw new Rejection(404);
          gate.release(); json(response, 200, {released: true}); return;
        }
        if (url.pathname === '/__test/status') {
          json(response, 200, {active, gates: [...gates.values()].filter(g => g.owner === value.id).map(g => ({id: g.id, active: g.active})),
            writes: {jx: java.writes(), reference: reference.writes()}}); return;
        }
        throw new Rejection(404);
      }
      if (request.method === 'GET' && url.pathname.startsWith('/assets/')) {
        const name = url.pathname.slice(8);
        if (!/^[a-zA-Z0-9_.-]+\.(js|map)$/.test(name)) throw new Rejection(404);
        const asset = resolve(site, name);
        if ((await stat(asset)).size > 16 * 1024 * 1024) throw new Rejection(413);
        response.writeHead(200, {'Content-Type': name.endsWith('.js') ? 'text/javascript' : 'application/json'}).end(await readFile(asset)); return;
      }
      const value = session(request), side = url.searchParams.get('side'), api = sides.get(side);
      if (!api) throw new Rejection(400);
      if (request.method === 'GET' && url.pathname === '/') {
        response.writeHead(200, {'Content-Type': 'text/html; charset=utf-8', 'Cache-Control': 'no-store', 'X-Content-Type-Options': 'nosniff'});
        response.end('<!doctype html><html lang="en"><head><meta charset="utf-8"><meta name="csrf" content="' + value.csrf + '"><link rel="icon" href="data:,"><title>Typed Server Functions</title></head><body><div id="app"></div><script src="/assets/application.js"></script></body></html>'); return;
      }
      if (!(request.method === 'GET' && url.pathname === '/flight' || request.method === 'POST' && url.pathname === '/action')) throw new Rejection(404);
      if (active >= 8) throw new Rejection(503);
      active++;
      let stream, bytes = 0, closed = false, gate, rejectEnded;
      const ended = new Promise((resolve, reject) => { rejectEnded = reject; });
      ended.catch(() => {});
      const output = new Transform({transform(chunk, encoding, complete) {
        bytes += chunk.length;
        complete(bytes > 1024 * 1024 ? new Error('Flight output limit') : null, chunk);
      }});
      const deadline = setTimeout(() => response.destroy(), 10000);
      dispose = () => {
        if (closed) return;
        closed = true; active--; clearTimeout(deadline); rejectEnded(new Rejection(408));
        if (gate) { clearTimeout(gate.timer); gate.reject(new Error('Request ended')); gates.delete(gate.id); }
        stream?.abort(); output.destroy();
      };
      response.once('close', dispose); response.once('error', dispose);
      output.once('error', () => response.destroy());
      let result;
      if (request.method === 'GET') {
        const props = {preview: api.preview, save: api.save, note: value.subject + '-note'};
        result = side === 'jx' ? java.render(clients.get(side), api.preview, api.save, props.note) : createElement(clients.get(side), props);
      } else {
        authenticatedPost(request, value);
        const id = request.headers['x-jx-action'], contract = allowed.get(id), operation = request.headers['x-jx-operation'];
        if (!contract || request.headers['x-jx-build'] !== 'notes-proof-v1' || request.headers['x-jx-schema'] !== contract.schema ||
            !/^[a-zA-Z0-9-]{1,80}$/.test(operation || '')) throw new Rejection(400);
        const input = await body(request, 512 * 1024);
        const type = request.headers['content-type'] || '';
        let encoded;
        if (type.startsWith('text/plain')) encoded = new TextDecoder('utf-8', {fatal: true}).decode(input);
        else if (type.startsWith('multipart/form-data;')) {
          encoded = await new Request(origin, {method: 'POST', headers: {'Content-Type': type}, body: input}).formData();
          let count = 0;
          for (const [name, field] of encoded) if (++count > 16 || name.length > 128 || typeof field !== 'string' || field.length > 65536) throw new Rejection(400);
        } else throw new Rejection(415);
        // This slice accepts only strings and text FormData. Empty resolver denies
        // nested server references, including React's module#export fallback.
        const args = argumentsFor(contract, await Promise.race([decodeReply(encoded, Object.create(null), {arraySizeLimit: 256}), ended]));
        if (closed) throw new Rejection(408);
        gate = nextGates.get(value.id + ':' + side);
        if (gate) { nextGates.delete(value.id + ':' + side); gate.active = true; }
        const context = {subject: value.subject, tenant: value.tenant, action: id, operation, ready: gate?.ready || Promise.resolve()};
        result = runRequest(context, () => api[contract.name](...args));
      }
      const correlation = token();
      stream = renderToPipeableStream(result, manifest, {onError(error) {
        if (recentErrors.size === 8) recentErrors.delete(recentErrors.keys().next().value);
        recentErrors.set(correlation, error); // Bounded server-owned cause, never serialized by the host.
        return 'ACTION_FAILED_' + correlation;
      }});
      response.writeHead(200, {'Content-Type': 'text/x-component', 'Cache-Control': 'no-store', 'X-Content-Type-Options': 'nosniff'});
      output.pipe(response); stream.pipe(output);
    } catch (error) {
      dispose();
      if (!response.headersSent) json(response, error instanceof Rejection ? error.status : 400, {error: 'REQUEST_REJECTED'});
      else response.destroy();
    }
  });
  http.headersTimeout = 5000; http.requestTimeout = 10000; http.maxHeadersCount = 32;
  http.listen(port, '127.0.0.1');
  process.once('SIGTERM', () => { for (const gate of gates.values()) { clearTimeout(gate.timer); gate.reject(new Error('Host stopped')); } http.close(); });
}
start().catch(error => { console.error(error); process.exitCode = 1; });
