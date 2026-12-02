import {useActionState, useEffect, useMemo, useState} from 'react';
import {useFormStatus} from 'react-dom';
import {log} from '../bench.js';

const ceiling = 8 * 1024 * 1024;
const describe = data => Array.from(data.entries(), ([name, value]) => name + '='
  + (typeof value === 'string' ? 'text:' + value : `file:${value.name}:${value.type}:${value.size}`)).join('|');
const bytes = value => Array.from(value).join(',');
// Native File operation plus the explicitly limited JX whole-file policy under comparison.
function read(file, limit) {
  if (limit < 0 || limit > ceiling) throw new RangeError('invalid limit');
  if (file.size > limit) return Promise.reject(new RangeError('file limit'));
  return file.arrayBuffer().then(buffer => {
    const length = Object.getOwnPropertyDescriptor(ArrayBuffer.prototype, 'byteLength').get.call(buffer);
    if (length > limit) throw new RangeError('file limit');
    return new Uint8Array(buffer);
  });
}

class Session {
  activate() { this.mount = {disposed: false, gate: null, captured: null}; }
  dispose() {
    const old = this.mount;
    if (!old || old.disposed) return;
    old.disposed = true; old.captured = null;
    if (old.gate) { const done = old.gate; old.gate = null; done(); }
  }
  release() { if (this.mount?.gate) { const done = this.mount.gate; this.mount.gate = null; done(); } }
  async submit(previous, data) {
    const owner = this.mount;
    if (!owner || owner.disposed) return previous;
    if (owner.gate) throw Error('Concurrent file action');
    const first = data.get('item'), values = data.getAll('item');
    owner.captured = first;
    log('file snapshot ' + describe(data));
    log('file queries ' + (typeof first === 'string' ? first : null) + ':'
      + values.filter(value => typeof value === 'string').join(',') + ':'
      + data.has('item') + ':' + data.has('absent') + ':' + (data.get('absent') === null));
    log('file identity ' + (first === values[0] && first === Array.from(data.entries())[1][1]));
    log('file modified ' + first.lastModified);
    log('file blank ' + (data.get('blank') === '') + ':' + data.getAll('blank').length);
    await new Promise(resolve => { owner.gate = resolve; });
    if (owner.disposed) return previous;
    try {
      if (first.size > ceiling) { await read(first, ceiling); return 'unexpected oversized read'; }
      const one = await read(first, 3), original = bytes(one);
      if (one.length) one[0] = 99;
      const two = await read(first, 3), second = await read(values[1], 2), empty = await read(data.get('empty'), 0);
      let limited = false, negative = false, tooHigh = false;
      try { await read(first, 2); } catch (error) { if (!(error instanceof RangeError)) throw error; limited = true; }
      try { read(first, -1); } catch (error) { if (!(error instanceof RangeError)) throw error; negative = true; }
      try { read(first, ceiling + 1); } catch (error) { if (!(error instanceof RangeError)) throw error; tooHigh = true; }
      return original + ';fresh=' + (one !== two) + ';again=' + bytes(two) + ';second=' + bytes(second)
        + ';empty=' + empty.length + ';limited=' + limited + ';invalid=' + negative + ',' + tooHigh;
    } catch (error) {
      return error instanceof RangeError ? 'rejected:limit:size=' + first.size : 'rejected:read';
    } finally { owner.captured = null; }
  }
}

function Status({session}) {
  const status = useFormStatus();
  return <section>
    <output data-testid="files-status">{status.pending ? describe(status.data) : 'idle'}</output>
    <output data-testid="files-shared">{status.pending ? String(session.mount?.captured === status.data.get('item')) : 'idle'}</output>
  </section>;
}
export function FormFiles() {
  const session = useMemo(() => new Session(), []);
  const [ready, setReady] = useState(false);
  useEffect(() => { session.activate(); setReady(true); return () => session.dispose(); }, [session]);
  const [result, action, pending] = useActionState((previous, data) => session.submit(previous, data), 'not submitted');
  return <main>
    <h1>Files in form actions</h1>
    <form action={action}>
      <input type="hidden" name="marker" value="before" />
      <label>Attachments<input type="file" name="item" multiple={true} /></label>
      <label>Note<input name="item" defaultValue="after" /></label>
      <input type="hidden" name="item" value="tail" />
      <input type="hidden" name="blank" value="" />
      <label>Empty file<input type="file" name="empty" /></label>
      <button type="submit" disabled={!ready || pending}>Read files</button>
      <Status session={session} />
    </form>
    <button disabled={!pending} onClick={() => session.release()}>Release files</button>
    <output data-testid="files-pending">{pending ? 'pending' : 'idle'}</output>
    <output data-testid="files-result">{result}</output>
  </main>;
}
