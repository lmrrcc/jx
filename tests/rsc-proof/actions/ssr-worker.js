import {parentPort, workerData} from 'node:worker_threads';
import {Readable, Writable} from 'node:stream';
import {createElement, StrictMode} from 'react';
import {createFromNodeStream} from 'react-server-dom-webpack/client.node';
import {renderToPipeableStream, renderToReadableStream} from 'react-dom/server';
import {runtime as java} from './jx-ssr-client.js';
import './reference-client.js';
import moduleIds from './ssr-module-ids.cjs';
import {replayTree} from './hydration-replay.js';
if (!Array.isArray(workerData) || workerData.length > 128) throw new Error('Invalid SSR module bindings');
const moduleMap = Object.create(null);
for (const entry of workerData) {
  const id = entry.side === 'jx' ? moduleIds.jx.ids[entry.module] : entry.side === 'reference' ? moduleIds.reference : undefined;
  if ((typeof id !== 'string' && typeof id !== 'number') || typeof entry.clientId !== 'string' || Object.hasOwn(moduleMap, entry.clientId))
    throw new Error('Missing or duplicate SSR client module');
  moduleMap[entry.clientId] = {'*': {id, chunks: [], name: '*'}};
}
const manifest = {moduleMap, serverModuleMap: null, moduleLoading: null};
const owners = new Map();
parentPort.on('message', async message => {
  if (message.type === 'cancel') { owners.get(message.id)?.abort(); return; }
  if (message.type !== 'render' || typeof message.id !== 'string' || owners.size >= 8 ||
      !['jx', 'reference'].includes(message.side) || !['pipe', 'web'].includes(message.mode) || typeof message.strict !== 'boolean' || typeof message.replay !== 'boolean' ||
      !(message.flight instanceof Uint8Array) || message.flight.byteLength > 1024 * 1024) {
    parentPort.postMessage({id: message.id, error: 'SSR_INPUT_REJECTED'}); return;
  }
  let cancel = () => {}, cancelled = false;
  const owner = {abort() { cancelled = true; cancel(); }};
  owners.set(message.id, owner);
  try {
    const envelope = await createFromNodeStream(Readable.from([Buffer.from(message.flight)]), manifest);
    const content = message.replay ? replayTree(envelope.tree) : envelope.tree;
    const tree = message.strict ? createElement(StrictMode, null, content) : content;
    if (cancelled) throw new Error('SSR cancelled');
    let html;
    if (message.mode === 'pipe') {
      html = await new Promise((resolve, reject) => {
        const chunks = []; let size = 0;
        const sink = new Writable({write(chunk, encoding, done) {
          size += chunk.length;
          if (size > 1024 * 1024) { done(new Error('SSR output limit')); return; }
          chunks.push(Buffer.from(chunk)); done();
        }});
        sink.once('finish', () => resolve(Buffer.concat(chunks).toString('utf8')));
        sink.once('error', reject);
        const rendered = message.side === 'jx' ? java.pipe(content, envelope.formState, sink, message.strict)
          : renderToPipeableStream(tree, {formState: envelope.formState,
              onShellReady() { rendered.pipe(sink); }, onShellError: reject, onError() { return 'SSR_FAILED'; }});
        cancel = () => { rendered.abort(); sink.destroy(new Error('SSR cancelled')); };
        if (message.side === 'jx') Promise.resolve(rendered.ready).catch(reject);
        if (cancelled) cancel();
      });
    } else {
      const controller = new AbortController();
      cancel = () => controller.abort();
      const rendered = message.side === 'jx' ? await java.web(content, envelope.formState, null, message.strict)
        : {stream: await renderToReadableStream(tree, {formState: envelope.formState, signal: controller.signal, onError() { return 'SSR_FAILED'; }}), abort: () => controller.abort()};
      cancel = rendered.abort;
      if (cancelled) { cancel(); throw new Error('SSR cancelled'); }
      const reader = rendered.stream.getReader(), chunks = []; let size = 0;
      try {
        for (;;) {
          const part = await reader.read(); if (part.done) break;
          size += part.value.byteLength;
          if (size > 1024 * 1024) throw new Error('SSR output limit');
          chunks.push(Buffer.from(part.value));
        }
      } finally { reader.releaseLock(); }
      html = Buffer.concat(chunks).toString('utf8');
    }
    if (!cancelled) parentPort.postMessage({id: message.id, html});
  } catch (error) {
    cancel(); if (!cancelled) parentPort.postMessage({id: message.id, error: 'SSR_FAILED'});
  } finally { owners.delete(message.id); }
});
