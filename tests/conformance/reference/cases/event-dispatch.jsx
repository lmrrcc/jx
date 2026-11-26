import { log } from '../bench.js';

function snapshot(label, event) {
  log([label, event.target.id, event.currentTarget.id, event.eventPhase,
    event.bubbles, event.cancelable, event.isTrusted, event.defaultPrevented,
    event.isDefaultPrevented(), event.isPropagationStopped()].join(':'));
}

function handle(phase, event) {
  snapshot(phase, event);
  const target = event.target.id;
  if (phase === 'child-bubble' && target === 'stop'
      || phase === 'child-capture' && target === 'stop-capture') {
    event.stopPropagation();
    snapshot(phase + '-stopped', event);
  }
  if (phase === 'child-bubble' && target === 'prevent'
      || phase === 'child-capture' && target === 'prevent-capture') {
    event.preventDefault();
    snapshot(phase + '-prevented', event);
  }
}

export function EventDispatch() {
  return (
    <main>
      <div id="dispatch-parent" onClickCapture={event => handle('parent-capture', event)}
        onClick={event => handle('parent-bubble', event)}>
        <button id="plain" onClickCapture={event => handle('child-capture', event)}
          onClick={event => handle('child-bubble', event)}>Plain dispatch</button>
        <button id="stop" onClickCapture={event => handle('child-capture', event)}
          onClick={event => handle('child-bubble', event)}>Stop bubbling</button>
        <button id="stop-capture" onClickCapture={event => handle('child-capture', event)}
          onClick={event => handle('child-bubble', event)}>Stop capture</button>
        <button id="prevent" onClickCapture={event => handle('child-capture', event)}
          onClick={event => handle('child-bubble', event)}>Prevent default</button>
        <button id="prevent-capture" onClickCapture={event => handle('child-capture', event)}
          onClick={event => handle('child-bubble', event)}>Prevent in capture</button>
      </div>
    </main>
  );
}
