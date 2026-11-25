import {ViewTransition, addTransitionType, startTransition, useState} from 'react';
import {log} from '../bench.js';
const NAME = Object.freeze({toString: () => 'shared-card'});
export function ViewTransitionShared() {
  const [right, setRight] = useState(false), [suppress, setSuppress] = useState(false);
  const side = right ? 'right' : 'left';
  const unexpected = () => { log('unexpected:' + side); };
  const share = (instance, types) => {
    log(`share:${side}:token=${instance.name === NAME}:types=${types.join(',')}:z=${instance.group.getComputedStyle().getPropertyValue('z-index')}:parts=${!!(instance.imagePair && instance.old && instance.new)}`);
    return () => log('share-cleanup:' + side);
  };
  return <main>
    <style>{'::view-transition-group(.shared){animation-duration:60s;z-index:11}'}</style>
    <button onClick={() => startTransition(() => {
      addTransitionType('move'); if (suppress) addTransitionType('quiet'); setRight(value => !value);
    })}>Move shared card</button>
    <button onClick={() => setSuppress(true)}>Suppress shared animation</button>
    <ViewTransition key={side} name={NAME} default="none" share={{move: 'shared', quiet: 'none'}}
      onEnter={unexpected} onExit={unexpected} onUpdate={unexpected} onShare={share}><p role="status">{side}</p></ViewTransition>
  </main>;
}
