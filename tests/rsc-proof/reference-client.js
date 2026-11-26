'use client';
import {Component, Suspense, createElement, use, useRef, useState} from 'react';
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
