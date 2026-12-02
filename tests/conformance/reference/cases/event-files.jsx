import {useEffect, useMemo, useState} from 'react';

function snapshot(list, limit) {
  if (limit < 0) throw new RangeError('Negative file limit');
  if (!list) return Object.freeze([]);
  if (list.length > limit) throw new RangeError('File count exceeds the requested limit');
  return Object.freeze(Array.from(list));
}

export function EventFiles() {
  const session = useMemo(() => ({files: [], generation: 0, active: false}), []);
  const [selection, setSelection] = useState('not captured');
  const [result, setResult] = useState('not read');
  useEffect(() => {
    session.active = true;
    session.generation++;
    return () => { session.active = false; session.generation++; session.files = []; };
  }, [session]);
  function capture(source, list) {
    try {
      const first = snapshot(list, 4), second = snapshot(list, 4);
      const same = first.length === second.length && first.every((file, i) => file === second[i]);
      const previous = first.length > 0 && session.files.length > 0 && first[0] === session.files[0];
      let immutable = false;
      if (first.length) { try { first.push(first[0]); } catch { immutable = true; } }
      session.files = first;
      session.generation++;
      setSelection(source + ':' + first.length + ';same=' + same + ';previous=' + previous
        + ';immutable=' + immutable + first.map(file => '|' + file.name + ':' + file.type + ':' + file.size + ':' + file.lastModified).join(''));
    } catch (error) {
      if (!(error instanceof RangeError)) throw error;
      setSelection('rejected:count');
    }
  }
  async function read() {
    const files = session.files, owner = ++session.generation;
    try {
      const parts = [];
      for (const file of files) {
        if (file.size > 16) throw new RangeError('Read limit');
        parts.push(file.name + '=' + [...new Uint8Array(await file.arrayBuffer())].join(','));
      }
      if (session.active && session.generation === owner) setResult(parts.join('|') || 'empty');
    } catch {
      if (session.active && session.generation === owner) setResult('rejected:read');
    }
  }
  function transfer(event) {
    event.preventDefault();
    capture(event.type, (event.clipboardData || event.dataTransfer)?.files);
  }
  return <main>
    <label>Selected files<input type="file" multiple onChange={event => capture('input', event.target.files)} /></label>
    <div data-testid="file-drop" onDragOver={event => event.preventDefault()} onDrop={transfer} onPaste={transfer}>Drop or paste files</div>
    <form onSubmit={event => {
      event.preventDefault();
      const selected = element => element.tagName === 'INPUT' ? element.files : null;
      setResult('form=' + snapshot(selected(event.target), 0).length + '/' + snapshot(selected(event.currentTarget), 0).length);
    }}>
      <input name="files" aria-label="Named files control" defaultValue="not a FileList" />
      <button type="submit">Inspect form file sources</button>
    </form>
    <button onClick={read}>Read captured files</button>
    <button onClick={event => {
      let targetNegative = false, transferNegative = false;
      try { snapshot(event.target.files, -1); } catch (error) { if (error instanceof RangeError) targetNegative = true; else throw error; }
      try { snapshot((event.clipboardData || event.dataTransfer)?.files, -1); } catch (error) { if (error instanceof RangeError) transferNegative = true; else throw error; }
      setResult('empty=' + snapshot(event.target.files, 0).length + '/' + snapshot((event.clipboardData || event.dataTransfer)?.files, 0).length
        + ';negative=' + targetNegative + '/' + transferNegative);
    }}>Inspect empty file sources</button>
    <output data-testid="event-file-selection">{selection}</output>
    <output data-testid="event-file-result">{result}</output>
  </main>;
}
