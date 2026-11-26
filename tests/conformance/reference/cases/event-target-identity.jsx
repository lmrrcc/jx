import {useRef, useState} from 'react';
import {log} from '../bench.js';

function report(label, event, captured, previous) {
  log(label + ':self=' + (event.target === event.currentTarget)
    + ';target=' + (event.target === event.target)
    + ';current=' + (event.currentTarget === event.currentTarget)
    + ';capture=' + (event.target === captured)
    + ';previous=' + (event.target === previous));
}

function focus(event, previous) {
  log(event.target.id + ':self=' + (event.target === event.currentTarget)
    + ';related=' + (event.relatedTarget === event.relatedTarget)
    + ';previous=' + (event.relatedTarget === previous.current));
  previous.current = event.target;
}

export function EventTargetIdentity() {
  const [epoch, setEpoch] = useState(0);
  const captured = useRef(null);
  const previous = useRef(null);
  const focused = useRef(null);
  return (
    <main>
      <div id="identity-parent" onClickCapture={event => { captured.current = event.target; }}
        onClick={event => report('parent', event, captured.current, null)}>
        <button key={epoch} id="identity-child" onClick={event => {
          report('child', event, captured.current, previous.current);
          previous.current = event.target;
        }}>Inspect target</button>
      </div>
      <button onClick={() => setEpoch(value => value + 1)}>Replace target</button>
      <input id="identity-first" aria-label="Identity first" onFocus={event => focus(event, focused)} />
      <input id="identity-second" aria-label="Identity second" onFocus={event => focus(event, focused)} />
    </main>
  );
}
