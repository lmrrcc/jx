import {createElement, Suspense, use} from 'react';

// Public native React control shared by both renderer paths. The gate delays only
// this subtree's hydration; React itself captures and replays the submit events.
function HydrationGate({children, gate}) {
  if (gate) {
    gate.attempts++;
    use(gate.promise);
  }
  return children;
}
export function replayTree(tree, gate = null) {
  return createElement(Suspense, {fallback: createElement('p', null, 'Hydration pending')},
    createElement(HydrationGate, {gate}, tree));
}
export function replayGate() {
  let release;
  const promise = new Promise(resolve => { release = resolve; });
  return {promise, release, attempts: 0};
}
