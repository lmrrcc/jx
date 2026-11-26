'use client';
import {Component, Suspense, createElement, use, useMemo, useRef, useState} from 'react';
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
  const file = useMemo(() => new File([attachment.blob], attachment.name, {
    type: attachment.blob.type,
    lastModified: attachment.modified,
  }), [attachment]);
  const first = useRef(file);
  const [result, setResult] = useState('unread');
  const [pulse, setPulse] = useState(0);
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
    createElement('output', {'data-testid': 'file-pulse'}, pulse),
    createElement('output', {'data-testid': 'file-result'}, result));
}
