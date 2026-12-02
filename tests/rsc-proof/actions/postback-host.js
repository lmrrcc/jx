import {Worker} from 'node:worker_threads';
import {Writable} from 'node:stream';
import {resolve} from 'node:path';
import {randomBytes} from 'node:crypto';

export function createSsrHost(directory, references) {
  const worker = new Worker(resolve(directory, '../target/actions-ssr/worker.cjs'), {execArgv: ['--enable-source-maps'], env: {...process.env}, workerData: references});
  const jobs = new Map(); let failure;
  const failed = error => { failure = error; for (const job of jobs.values()) job.reject(error); jobs.clear(); };
  worker.on('error', failed); worker.on('exit', () => failed(new Error('SSR worker exited')));
  worker.on('message', message => {
    const job = jobs.get(message.id); if (!job) return;
    jobs.delete(message.id);
    if (message.error || typeof message.html !== 'string' || Buffer.byteLength(message.html) > 1024 * 1024) job.reject(new Error('SSR render failed'));
    else job.resolve(message.html);
  });
  return {
    render(flight, side, mode, strict, replay = false) {
      if (failure || jobs.size >= 8) throw failure || new Error('SSR host busy');
      const id = randomBytes(12).toString('hex'); let reject;
      const promise = new Promise((resolve, fail) => { reject = fail; jobs.set(id, {resolve, reject: fail}); });
      worker.postMessage({type: 'render', id, flight, side, mode, strict, replay});
      return {promise, cancel() { if (jobs.delete(id)) { worker.postMessage({type: 'cancel', id}); reject(new Error('SSR request ended')); } }};
    },
    close() { failed(new Error('SSR host closed')); return worker.terminate(); }
  };
}
export function collectFlight(render, model, manifest, onError) {
  const chunks = []; let size = 0, stream;
  const promise = new Promise((resolve, reject) => {
    const sink = new Writable({write(chunk, encoding, done) {
      size += chunk.length;
      if (size > 1024 * 1024) { done(new Error('Flight envelope too large')); return; }
      chunks.push(Buffer.from(chunk)); done();
    }});
    sink.once('finish', () => resolve(Buffer.concat(chunks)));
    sink.once('error', error => { stream?.abort(); reject(error); });
    stream = render(model, manifest, {onError}); stream.pipe(sink);
  });
  return {promise, abort() { stream?.abort(); }};
}
