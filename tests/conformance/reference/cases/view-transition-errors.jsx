import {ViewTransition, startTransition, useEffect, useRef, useState} from 'react';
import {log} from '../bench.js';
export function ViewTransitionErrors() {
  const [value, setValue] = useState(0), marker = useRef(new Error('transition-marker'));
  useEffect(() => {
    const listener = event => {
      if (event.reason === marker.current) { event.preventDefault(); log('original-error:' + marker.current.message); }
    };
    addEventListener('unhandledrejection', listener);
    return () => removeEventListener('unhandledrejection', listener);
  }, []);
  return <main>
    <style>{'::view-transition-group(.held){animation-duration:60s}'}</style>
    <button onClick={() => startTransition(() => setValue(1))}>Throw in callback</button>
    <button onClick={() => startTransition(() => setValue(2))}>Throw in cleanup</button>
    <ViewTransition name="error-boundary" default="held" onUpdate={() => {
      log('error-callback:' + value);
      if (value === 1) throw marker.current;
      return () => { log('error-cleanup'); throw marker.current; };
    }}><p role="status">{value}</p></ViewTransition>
  </main>;
}
