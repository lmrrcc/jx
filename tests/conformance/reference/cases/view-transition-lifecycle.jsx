import {ViewTransition, addTransitionType, startTransition, useRef, useState} from 'react';
import {log} from '../bench.js';

export function ViewTransitionLifecycle() {
  const [value, setValue] = useState(0), [visible, setVisible] = useState(true);
  const instance = useRef(null), owned = useRef(null);
  const change = (action, types) => startTransition(() => {
    if (types) { addTransitionType('forward'); addTransitionType('accent'); }
    action();
  });
  const event = kind => (current, types) => {
    log(`${kind}:${types.join(',')}:${current.name}:ref=${current === instance.current}:z=${current.group.getComputedStyle().getPropertyValue('z-index')}:opacity=${current.group.getComputedStyle().getPropertyValue('opacity')}`);
    if (kind === 'update') log(`parts:${current.imagePair.getComputedStyle().getPropertyValue('z-index')}:${current.old.getComputedStyle().getPropertyValue('z-index')}:${current.new.getComputedStyle().getPropertyValue('z-index')}`);
    const animation = current.group.animate([
      {transform: 'translateX(0px)', opacity: 0.2, offset: 0, easing: 'linear', composite: 'replace'},
      {transform: 'translateX(1px)', opacity: 0.9, offset: 1, easing: 'linear', composite: 'replace'}
    ], {duration: 60000, delay: 7, endDelay: -3, iterations: 2, iterationStart: 0.25,
      direction: 'alternate', fill: 'both', easing: 'ease-in', composite: 'add', id: kind + '-owned'});
    owned.current = animation;
    log(`${kind}:listed=${current.group.getAnimations().includes(animation)}`);
    animation.pause(); log(`${kind}:paused=${animation.playState}`); animation.play();
    animation.ready.then(ready => log(`${kind}:ready=${ready === animation}`), () => log(`${kind}:ready-error`));
    animation.finished.then(done => log(`${kind}:finished=${done === animation}`), failure => log(`${kind}:cancelled=${failure instanceof DOMException && failure.name === 'AbortError'}`));
    return () => { animation.cancel(); if (owned.current === animation) owned.current = null; log(`${kind}:cleanup`); };
  };
  return <main>
    <style>{'::view-transition-group(.forward){animation-duration:60s;z-index:7}::view-transition-group(.accent){opacity:0.75}::view-transition-group(.fallback){animation-duration:60s;z-index:9}::view-transition-image-pair(lifecycle){z-index:21}::view-transition-old(lifecycle){z-index:22}::view-transition-new(lifecycle){z-index:23}'}</style>
    <button onClick={() => change(() => setValue(value => value + 1), true)}>Update transition</button>
    <button onClick={() => change(() => setValue(value => value + 1), false)}>Fallback update</button>
    <button onClick={() => change(() => setVisible(false), false)}>Exit transition</button>
    <button onClick={() => change(() => setVisible(true), true)}>Enter transition</button>
    <button onClick={() => owned.current?.finish()}>Finish owned animation</button>
    <button onClick={() => {
      if (!owned.current) return;
      const current = owned.current; current.reverse(); log('reversed:' + current.playState);
      current.finished.then(() => log('reverse-finished'), failure => log('reverse-cancelled=' + (failure instanceof DOMException && failure.name === 'AbortError')));
    }}>Reverse owned animation</button>
    <button onClick={() => owned.current?.cancel()}>Cancel owned animation</button>
    <button onClick={() => log(`attached:${instance.current !== null}`)}>Inspect transition ref</button>
    {visible && <ViewTransition name="lifecycle" enter={{forward: 'forward', accent: 'accent', default: 'fallback'}} exit="fallback" update={{forward: 'forward', accent: 'accent', default: 'fallback'}} ref={instance}
      onEnter={event('enter')} onExit={event('exit')} onUpdate={event('update')}><p role="status">{'value ' + value}</p></ViewTransition>}
  </main>;
}
