'use client';
import {Component, Suspense, createElement, use, useLayoutEffect, useMemo, useRef, useState} from 'react';
export function Counter({initial, label}) {
  const [count, setCount] = useState(initial);
  return createElement('button', {onClick: () => setCount(value => value + 1)}, label, ': ', count);
}

class MessageBoundary extends Component {
  state = {failed: false};
  static getDerivedStateFromError() { return {failed: true}; }
  render() {
    return this.state.failed
      ? createElement('p', {'data-testid': 'promise-failed'}, 'Message failed')
      : this.props.children;
  }
}

function MessageResult({message}) {
  const value = use(message);
  return createElement('output', {'data-testid': 'promise-result'}, value === null ? '<null>' : value);
}

export function DeferredMessage({request, message}) {
  const [pulse, setPulse] = useState(0);
  const first = useRef(message);
  return createElement('main', null,
    createElement('h1', null, 'Typed Flight promise'),
    createElement('p', {'data-testid': 'promise-request'}, request),
    createElement('button', {onClick: () => setPulse(value => value + 1)}, 'Rerender promise'),
    createElement('output', {'data-testid': 'promise-pulse'}, pulse),
    createElement('output', {'data-testid': 'promise-identity'}, first.current === message ? 'same' : 'changed'),
    createElement(MessageBoundary, null,
      createElement(Suspense, {fallback: createElement('p', {'data-testid': 'promise-pending'}, 'Message pending')},
        createElement(MessageResult, {message}))));
}

const maximumFileBytes = 8 * 1024 * 1024;

async function readFileBytes(file, limit) {
  if (!Number.isInteger(limit) || limit < 0 || limit > maximumFileBytes || file.size > limit)
    throw new RangeError('File exceeds the requested byte limit');
  return new Uint8Array(await file.arrayBuffer());
}

export function FileViewer({label, attachment}) {
  const original = useMemo(() => new File([attachment.blob], attachment.name, {
    type: attachment.blob.type,
    lastModified: attachment.modified,
  }), [attachment]);
  const [created, setCreated] = useState(null);
  const file = created === null ? original : created;
  const first = useRef(file);
  const [result, setResult] = useState('unread');
  const [pulse, setPulse] = useState(0);
  function create(empty) {
    const bytes = new Uint8Array(empty ? [] : [0,255,128,65]);
    const result = new File([bytes], empty ? '' : '\ud800report.bin', {
      type: empty ? 'text/\ninvalid' : 'TEXT/PLAIN',
      lastModified: empty ? -9007199254740991 : -123
    });
    if (bytes.length > 0) bytes[0] = 99;
    setCreated(result);
  }
  async function read() {
    setResult('reading');
    try {
      const one = await readFileBytes(file, file.size);
      const original = one.join(',');
      if (one.length > 0) one[0] = 99;
      const two = await readFileBytes(file, file.size);
      let limited = false;
      if (file.size > 0) {
        try { await readFileBytes(file, file.size - 1); }
        catch (failure) {
          if (!(failure instanceof RangeError)) throw failure;
          limited = true;
        }
      }
      setResult(`${original};fresh=${one !== two};again=${two.join(',')};limited=${limited}`);
    } catch (failure) {
      setResult(`failed:${failure.message}`);
    }
  }
  return createElement('main', null,
    createElement('h1', null, 'Typed Flight file'),
    createElement('p', {'data-testid': 'file-label'}, label),
    createElement('output', {'data-testid': 'file-name'}, file.name),
    createElement('output', {'data-testid': 'file-type'}, file.type),
    createElement('output', {'data-testid': 'file-size'}, file.size),
    createElement('output', {'data-testid': 'file-modified'}, file.lastModified),
    createElement('output', {'data-testid': 'file-identity'}, first.current === file ? 'same' : 'changed'),
    createElement('button', {onClick: read}, 'Read file bytes'),
    createElement('button', {onClick: () => setPulse(value => value + 1)}, 'Rerender file'),
    createElement('button', {onClick: () => create(false)}, 'Create file from bytes'),
    createElement('button', {onClick: () => create(true)}, 'Create empty file'),
    createElement('output', {'data-testid': 'file-pulse'}, pulse),
    createElement('output', {'data-testid': 'file-result'}, result));
}

export function DateViewer({label, value}) {
  const first = useRef(value);
  const [pulse, setPulse] = useState(0);
  return createElement('main', null,
    createElement('h1', null, 'Typed Flight date'),
    createElement('p', {'data-testid': 'date-label'}, label),
    createElement('output', {'data-testid': 'date-millis'}, value.getTime()),
    createElement('output', {'data-testid': 'date-identity'}, first.current === value ? 'same' : 'changed'),
    createElement('button', {onClick: () => setPulse(current => current + 1)}, 'Rerender date'),
    createElement('output', {'data-testid': 'date-pulse'}, pulse));
}

export function DateHandles({label, first, second}) {
  const firstDate = useMemo(() => first.date === null ? new Date(NaN) : first.date, [first]);
  const secondDate = useMemo(() => second.date === null ? new Date(NaN) : second.date, [second]);
  const initial = useRef(firstDate);
  const [pulse, setPulse] = useState(0);
  const [checked, setChecked] = useState('unchecked');
  function text(date) {
    const millis = date.getTime();
    return Number.isNaN(millis) ? 'invalid' : String(millis);
  }
  function setExact(date, millis) {
    if (!Number.isInteger(millis) || Math.abs(millis) > 8640000000000000)
      throw new RangeError('Date requires exact in-range milliseconds');
    date.setTime(millis);
  }
  function change(millis) {
    firstDate.setTime(millis);
    setPulse(value => value + 1);
  }
  function rejectFinerPrecision() {
    try {
      setExact(firstDate, 0.000001);
      setChecked('accepted');
    } catch (failure) {
      if (!(failure instanceof RangeError)) throw failure;
      setChecked('rejected');
    }
  }
  return createElement('main', null,
    createElement('h1', null, 'Native Date identity'),
    createElement('p', {'data-testid': 'dates-label'}, label),
    createElement('output', {'data-testid': 'dates-first'}, text(firstDate)),
    createElement('output', {'data-testid': 'dates-second'}, text(secondDate)),
    createElement('output', {'data-testid': 'dates-distinct'}, firstDate === secondDate ? 'same' : 'distinct'),
    createElement('output', {'data-testid': 'dates-stable'}, initial.current === firstDate ? 'same' : 'changed'),
    createElement('button', {onClick: () => change(1)}, 'Set first date'),
    createElement('button', {onClick: () => change(NaN)}, 'Invalidate first date'),
    createElement('button', {onClick: () => change(-1)}, 'Restore first date'),
    createElement('button', {onClick: rejectFinerPrecision}, 'Reject finer date precision'),
    createElement('button', {onClick: () => setPulse(value => value + 1)}, 'Rerender dates'),
    createElement('output', {'data-testid': 'dates-pulse'}, pulse),
    createElement('output', {'data-testid': 'dates-checked'}, checked));
}

export function BigIntegerViewer({label, value}) {
  const [number, setNumber] = useState(value);
  const [pulse, setPulse] = useState(0);
  const [inspected, setInspected] = useState('uninspected');
  const [scalar, setScalar] = useState(1n);
  const observed = useRef({commits: 0, setups: 0, cleanups: 0});
  const dependency = BigInt(number.toString());
  const calculation = useMemo(() => ({next: number + 1n}), [dependency]);
  const first = useRef(calculation);
  useLayoutEffect(() => { observed.current.commits++; });
  useLayoutEffect(() => {
    observed.current.setups++;
    return () => { observed.current.cleanups++; };
  }, [dependency]);
  return createElement('main', null,
    createElement('h1', null, 'Typed Flight BigInt'),
    createElement('p', {'data-testid': 'bigint-label'}, label),
    createElement('output', {'data-testid': 'bigint-value'}, number.toString()),
    createElement('output', {'data-testid': 'bigint-next'}, calculation.next.toString()),
    createElement('output', {'data-testid': 'bigint-memo'}, first.current === calculation ? 'same' : 'changed'),
    createElement('button', {onClick: () => setNumber(BigInt(number.toString()))}, 'Equal BigInt'),
    createElement('button', {onClick: () => setNumber(current => current + 1n)}, 'Increment BigInt'),
    createElement('button', {onClick: () => setPulse(current => current + 1)}, 'Rerender BigInt'),
    createElement('output', {'data-testid': 'bigint-pulse'}, pulse),
    createElement('button', {onClick: () => {
      const current = observed.current;
      setInspected(`${current.commits}:${current.setups}:${current.cleanups}`);
    }}, 'Inspect BigInt commits'),
    createElement('output', {'data-testid': 'bigint-inspected'}, inspected),
    createElement('button', {onClick: () => setScalar(1)}, 'Use Number one'),
    createElement('button', {onClick: () => setScalar(1n)}, 'Use BigInt one'),
    createElement('output', {'data-testid': 'bigint-scalar-kind'}, typeof scalar));
}

export function BinaryViewer({label, first, alias, other, buffer}) {
  const [pulse, setPulse] = useState(0);
  const [copied, setCopied] = useState('uninspected');
  const initial = useRef(first);
  const memo = useMemo(() => ({}), [first]);
  const initialMemo = useRef(memo);
  const local = useMemo(() => {
    const input = new Uint8Array([255, 128, 65]);
    const value = new Uint8Array(input);
    input[0] = 0;
    return value;
  }, []);
  function read(value) {
    const span = value instanceof ArrayBuffer ? new Uint8Array(value) : value;
    if (span.byteLength > 16) throw new RangeError('Binary span exceeds the requested byte limit');
    return new Uint8Array(span);
  }
  function bytes(value) { return read(value).join(','); }
  function copy() {
    const one = read(first);
    const two = read(first);
    one[0] = 0;
    setCopied(`${one !== two ? 'fresh' : 'same'}:${one.join(',')}:${two.join(',')}`);
  }
  return createElement('main', null,
    createElement('h1', null, 'Typed Flight binary'),
    createElement('p', {'data-testid': 'binary-label'}, label),
    createElement('output', {'data-testid': 'binary-first'}, bytes(first)),
    createElement('output', {'data-testid': 'binary-alias'}, bytes(alias)),
    createElement('output', {'data-testid': 'binary-other'}, bytes(other)),
    createElement('output', {'data-testid': 'binary-buffer'}, bytes(buffer)),
    createElement('output', {'data-testid': 'binary-kinds'},
      `${first instanceof Uint8Array ? 'UINT8_ARRAY' : 'unexpected'}:${buffer instanceof ArrayBuffer ? 'ARRAY_BUFFER' : 'unexpected'}`),
    createElement('output', {'data-testid': 'binary-identity'},
      `${first === alias ? 'alias' : 'different'}:${first !== other ? 'distinct' : 'same'}:${initial.current === first ? 'stable' : 'changed'}`),
    createElement('output', {'data-testid': 'binary-memo'}, initialMemo.current === memo ? 'same' : 'changed'),
    createElement('output', {'data-testid': 'binary-local'}, bytes(local)),
    createElement('button', {onClick: () => { first[1] = 42; setPulse(value => value + 1); }}, 'Mutate binary span'),
    createElement('button', {onClick: copy}, 'Copy binary bytes'),
    createElement('output', {'data-testid': 'binary-copy'}, copied),
    createElement('output', {'data-testid': 'binary-pulse'}, pulse));
}

export function BinaryKindsViewer({label, values, aliases}) {
  const initial = useRef(values);
  const [pulse, setPulse] = useState(0);
  const kinds = ['INT8_ARRAY', 'UINT8_CLAMPED_ARRAY', 'INT16_ARRAY', 'UINT16_ARRAY',
    'INT32_ARRAY', 'UINT32_ARRAY', 'FLOAT32_ARRAY', 'FLOAT64_ARRAY',
    'BIGINT64_ARRAY', 'BIGUINT64_ARRAY', 'DATA_VIEW'];
  function span(value, kind) {
    const prototype = kind === 'DATA_VIEW' ? DataView.prototype : Object.getPrototypeOf(Uint8Array.prototype);
    if (kind !== 'DATA_VIEW') prototype.values.call(value);
    const read = name => Object.getOwnPropertyDescriptor(prototype, name).get.call(value);
    return new Uint8Array(read('buffer'), read('byteOffset'), read('byteLength'));
  }
  function bytes(value, kind) {
    const view = span(value, kind);
    if (view.byteLength > 64) throw new RangeError('Binary span exceeds the requested byte limit');
    return new Uint8Array(view).join(',');
  }
  const rows = kinds.map((kind, index) => {
    const value = values[index], alias = aliases[index];
    return createElement('section', {key: kind, 'data-testid': `binary-kind-${kind}`},
      createElement('h2', null, kind),
      createElement('output', {'data-testid': `binary-bytes-${kind}`}, bytes(value, kind)),
      createElement('output', {'data-testid': `binary-alias-${kind}`}, bytes(alias, kind)),
      createElement('output', {'data-testid': `binary-identity-${kind}`},
        `${value === alias ? 'alias' : 'different'}:${value === initial.current[index] ? 'stable' : 'changed'}`));
  });
  return createElement('main', null,
    createElement('h1', null, 'Typed Flight binary kinds'),
    createElement('p', {'data-testid': 'binary-kinds-label'}, label),
    rows,
    createElement('button', {onClick: () => {
      values.forEach((value, index) => {
        const view = span(value, kinds[index]);
        if (view.byteLength === 0) throw new RangeError('Binary index is outside the span');
        view[0] = 42;
      });
      setPulse(current => current + 1);
    }}, 'Mutate all binary spans'),
    createElement('output', {'data-testid': 'binary-kinds-pulse'}, pulse));
}
