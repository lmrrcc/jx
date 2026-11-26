// Loopback-only framework proof host. Applications and shared props on the JX
// side are Java. This process owns the real React server dispatcher and Flight IO.
import {createServer} from 'node:http';
import {readFile, stat} from 'node:fs/promises';
import {resolve, dirname} from 'node:path';
import {fileURLToPath, pathToFileURL} from 'node:url';
import {Transform} from 'node:stream';
import {randomUUID} from 'node:crypto';
import {createElement} from 'react';
import {renderToPipeableStream, registerClientReference} from 'react-server-dom-webpack/server.node';
import {server as java} from './target/server.cjs';
import {validateManifest} from './manifest.js';
import {createRequest} from './request-reference.js';
import {handleTemporary} from './temporary-host.js';

const here = dirname(fileURLToPath(import.meta.url));
const site = resolve(here, 'target/site');
const port = Number(process.env.RSC_PORT || 59182);
const origin = 'http://127.0.0.1:' + port;
const modules = ['client/target/jx/references/client/counter-client.mjs', 'reference-client.js']
  .map(file => pathToFileURL(resolve(here, file)).href);
const manifestPath = resolve(site, 'react-client-manifest.json');
if ((await stat(manifestPath)).size > 65536) throw new Error('Oversized proof client manifest');
const manifest = validateManifest(JSON.parse(await readFile(manifestPath, 'utf8')), modules);
const references = Object.fromEntries(['jx', 'reference'].map((side, index) => {
  const module = modules[index];
  return [side, registerClientReference(() => { throw new Error('Client reference invoked on server'); }, module, 'Counter')];
}));
const deferred = Object.fromEntries(['jx', 'reference'].map((side, index) => [side,
  registerClientReference(() => { throw new Error('Client reference invoked on server'); }, modules[index], 'DeferredMessage')]));
const files = Object.fromEntries(['jx', 'reference'].map((side, index) => [side,
  registerClientReference(() => { throw new Error('Client reference invoked on server'); }, modules[index], 'FileViewer')]));
const dates = Object.fromEntries(['jx', 'reference'].map((side, index) => [side,
  registerClientReference(() => { throw new Error('Client reference invoked on server'); }, modules[index], 'DateViewer')]));
const dateMillis = Object.freeze({epoch: 0, before: -1, max: 8640000000000000, min: -8640000000000000});
const dateHandles = Object.fromEntries(['jx', 'reference'].map((side, index) => [side,
  registerClientReference(() => { throw new Error('Client reference invoked on server'); }, modules[index], 'DateHandles')]));
const integers = Object.fromEntries(['jx', 'reference'].map((side, index) => [side,
  registerClientReference(() => { throw new Error('Client reference invoked on server'); }, modules[index], 'BigIntegerViewer')]));
const integerValues=Object.freeze({zero:0n,above53:9007199254740993n,longmin:-9223372036854775808n,
  longmax:9223372036854775807n,max:(1n<<4096n)-1n,min:-(1n<<4096n)+1n});
const binaries=Object.fromEntries(['jx','reference'].map((side,index)=>[side,
  registerClientReference(()=>{throw new Error('Client reference invoked on server');},modules[index],'BinaryViewer')]));
const binaryKinds=Object.fromEntries(['jx','reference'].map((side,index)=>[side,
  registerClientReference(()=>{throw new Error('Client reference invoked on server');},modules[index],'BinaryKindsViewer')]));
function nativeBinaryKinds(label){
  const constructors=[Int8Array,Uint8ClampedArray,Int16Array,Uint16Array,Int32Array,Uint32Array,
    Float32Array,Float64Array,BigInt64Array,BigUint64Array,DataView];
  const values=constructors.map(construct=>{
    const length=construct===DataView?5:construct.BYTES_PER_ELEMENT*2;
    const input=Uint8Array.from({length},(_,index)=>(index*37+128)&255);
    // Use non-zero native offsets; only the span crosses Flight.
    const backing=new Uint8Array(length+16);backing.fill(99);backing.set(input,8);
    const result=construct===DataView?new DataView(backing.buffer,8,length):new construct(backing.buffer,8,length/construct.BYTES_PER_ELEMENT);
    input[0]=0;
    return result;
  });
  return {label,values,aliases:values};
}
function nativeBinaryProps(label) {
  const buffer=new Uint8Array([0,255,128,65,90,7]).buffer;
  const first=new Uint8Array(buffer,1,3),other=new Uint8Array(first);
  return {label,first,alias:first,other,buffer};
}
// Test-owned gates are request-local and expire with the bounded Flight stream.
// They exercise real native Promise transport; they are not an application API.
const controls = new Map();
const audits = new Map();
function ReferencePage({request}) {
  return createElement('main', null, createElement('h1', null, 'Java Server Component'),
    createElement('p', {role: 'status'}, request), createElement(references.reference, {initial: 5, label: request}));
}
let active = 0;
const http = createServer(async (request, response) => {
  try {
    if (request.headers.host !== '127.0.0.1:' + port ||
        !request.url.startsWith('/') || request.url.length > 2048) {
      response.writeHead(400).end('Invalid request'); return;
    }
    const url = new URL(request.url, origin);
    if (await handleTemporary(request,response,url,origin)) return;
    if (request.method === 'GET' && url.pathname === '/stream-state') {
      const token = url.searchParams.get('token');
      const audit = audits.get(token);
      if (!audit) { response.writeHead(404).end(); return; }
      response.writeHead(200, {'Content-Type': 'application/json', 'Cache-Control': 'no-store'});
      response.end(JSON.stringify({...audit.snapshot(), controlActive: controls.has(token), releasedByProducer: audit.releases()}));
      return;
    }
    if (request.method === 'POST' && url.pathname === '/control') {
      if (request.headers.origin !== origin || request.headers['content-type'] !== 'application/json') {
        response.writeHead(403).end(); return;
      }
      let body = '';
      for await (const chunk of request) {
        body += chunk.toString('utf8');
        if (body.length > 1024) { response.writeHead(413).end(); return; }
      }
      let input;
      try { input = JSON.parse(body); } catch { response.writeHead(400).end(); return; }
      if (!input || typeof input !== 'object' || Array.isArray(input) ||
          Object.keys(input).sort().join(',') !== 'token,value' || typeof input.token !== 'string' ||
          !(input.value === null || typeof input.value === 'string' && input.value.length <= 128)) {
        response.writeHead(400).end(); return;
      }
      const control = controls.get(input.token);
      if (!control) { response.writeHead(404).end(); return; }
      controls.delete(input.token);
      if (input.value === '!reject') control.reject(new Error('Private deferred producer failure'));
      else control.resolve(input.value);
      response.writeHead(204).end(); return;
    }
    if (request.method !== 'GET') { response.writeHead(400).end('Invalid request'); return; }
    if (url.pathname === '/') {
      response.writeHead(200, {'Content-Type': 'text/html; charset=utf-8', 'Cache-Control': 'no-store'});
      response.end('<!doctype html><html lang="en"><head><meta charset="utf-8"><link rel="icon" href="data:,"><title>JX Flight proof</title></head><body><div id="app"></div><script src="/assets/application.js"></script></body></html>');
      return;
    }
    if (url.pathname.startsWith('/assets/')) {
      const name = url.pathname.slice('/assets/'.length);
      if (!/^[a-zA-Z0-9_.-]+\.(js|map)$/.test(name)) { response.writeHead(404).end(); return; }
      const path = resolve(site, name);
      if ((await stat(path)).size > 16 * 1024 * 1024) throw new Error('Oversized proof asset');
      response.writeHead(200, {'Content-Type': name.endsWith('.js') ? 'text/javascript' : 'application/json'});
      response.end(await readFile(path)); return;
    }
    if (url.pathname !== '/flight') { response.writeHead(404).end(); return; }
    const side = url.searchParams.get('side');
    const label = url.searchParams.get('request');
    const mode = url.searchParams.get('mode') || 'counter';
    const fileKind = url.searchParams.get('file') || 'binary';
    const dateKind = url.searchParams.get('date') || 'epoch';
    const datesKind = url.searchParams.get('dates') || 'epoch';
    const integerKind = url.searchParams.get('integer') || 'above53';
    if (!['jx', 'reference'].includes(side) || !/^[a-z]{1,32}$/.test(label || '') ||
        !['counter', 'promise', 'stream', 'file', 'date', 'dates','integer','binary','binary-kinds'].includes(mode) || !['binary', 'empty'].includes(fileKind) ||
        !Object.hasOwn(dateMillis, dateKind) || !['epoch', 'invalid'].includes(datesKind) || !Object.hasOwn(integerValues,integerKind)) {
      response.writeHead(400).end('Invalid proof props'); return;
    }
    if (active >= 8 || mode === 'stream' && audits.size >= 32) { response.writeHead(503).end('Proof is busy'); return; }
    active++;
    let bytes = 0;
    let closed = false;
    let stream;
    let token;
    let settle;
    let owner;
    let releases = 0;
    const pending = ['promise', 'stream'].includes(mode) ? new Promise((resolve, reject) => {
      token = randomUUID(); settle = resolve; controls.set(token, {resolve, reject});
    }) : null;
    const output = new Transform({transform(chunk, encoding, complete) {
      bytes += chunk.length;
      complete(bytes > 1024 * 1024 ? new Error('Flight output limit exceeded') : null, chunk);
    }});
    const cleanup = () => {
      if (closed) return;
      closed = true;
      clearTimeout(deadline);
      active--;
      stream?.abort();
      owner?.close();
      output.destroy();
      if (token) controls.delete(token);
      settle?.(null);
    };
    const deadline = setTimeout(() => { response.destroy(); cleanup(); }, 10000);
    response.once('close', cleanup);
    response.once('error', cleanup);
    output.once('error', error => response.destroy(error));
    try {
      if (mode === 'stream') {
        owner = side === 'jx' ? java.stream(label, deferred.jx, pending, () => { releases++; })
          : createRequest(label, pending, () => { releases++; });
        if (side === 'reference') owner.element = owner.render(deferred.reference);
        audits.set(token, {snapshot: owner.snapshot, releases: () => releases});
        // Bounded test-only receipt; never a session or production request store.
        setTimeout(() => audits.delete(token), 10000).unref();
      }
      const file = mode === 'file' ? new File([new Uint8Array(fileKind === 'empty' ? [] : [0, 255, 128, 65])],
        fileKind === 'empty' ? '' : 'report<&>.bin', {type: 'application/octet-stream', lastModified: 123}) : null;
      const tree = mode === 'binary-kinds'
        ? side === 'jx' ? java.binaryKinds(label,binaryKinds.jx,null):createElement(binaryKinds.reference,nativeBinaryKinds(label))
        : mode === 'binary'
        ? side === 'jx' ? java.binary(label,binaries.jx,null) : createElement(binaries.reference,nativeBinaryProps(label))
        : mode === 'integer'
        ? side === 'jx' ? java.integer(label, integers.jx, integerKind)
          : createElement(integers.reference,{label,value:integerValues[integerKind]})
        : mode === 'dates'
        ? side === 'jx' ? java.dates(label, dateHandles.jx, datesKind)
          : createElement(dateHandles.reference, {label, first:{date:new Date(datesKind === 'invalid' ? NaN : 0)}, second:{date:new Date(0)}})
        : mode === 'date'
        ? side === 'jx' ? java.date(label, dates.jx, dateKind)
          : createElement(dates.reference, {label, value: new Date(dateMillis[dateKind])})
        : mode === 'file'
        ? side === 'jx' ? java.file(label, files.jx, file)
          : createElement(files.reference, {label, attachment: {blob: file, name: file.name, modified: file.lastModified}})
        : mode === 'stream' ? owner.element : mode === 'promise'
        ? side === 'jx' ? java.promise(label, deferred.jx, pending)
          : createElement(deferred.reference, {request: label, message: pending})
        : side === 'jx' ? java.render(label, references.jx, null) : createElement(ReferencePage, {request: label});
      stream = renderToPipeableStream(tree, manifest, {onError() { return 'RSC_PROOF_FAILED'; }});
      response.writeHead(200, {'Content-Type': 'text/x-component', 'Cache-Control': 'no-store',
        ...(token ? {'X-Proof-Control': token} : {})});
      output.pipe(response);
      stream.pipe(output);
    } catch (error) {
      cleanup();
      if (!response.headersSent) response.writeHead(500).end('Flight render failed');
      else response.destroy(error);
    }
  } catch {
    if (!response.headersSent) response.writeHead(404).end();
    else response.destroy();
  }
});
http.listen(port, '127.0.0.1');
process.once('SIGTERM', () => http.close());
