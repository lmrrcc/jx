import {useState} from 'react';

const allowed = ['none', 'copy', 'copyLink', 'copyMove', 'link', 'linkMove', 'move', 'all', 'uninitialized'];
const drops = ['none', 'copy', 'link', 'move'];
const box = {width: '180px', height: '90px', border: '1px solid black', margin: '12px', padding: '8px'};

export function DragEffects() {
  const [mode, setMode] = useState('accepted');
  const [start, setStart] = useState('not started');
  const [over, setOver] = useState('not visited');
  const [drop, setDrop] = useState('not dropped');
  const [end, setEnd] = useState('not ended');
  const [unrelated, setUnrelated] = useState('not inspected');
  function choose(next) {
    setMode(next); setStart('not started'); setOver('not visited'); setDrop('not dropped'); setEnd('not ended');
  }
  function inspectUnrelated(event) {
      const transfer = event.dataTransfer;
      let dropRejected = false, allowedRejected = false;
      try { if (!transfer) throw new Error('No drag transfer'); transfer.dropEffect = 'copy'; } catch { dropRejected = true; }
      try { if (!transfer) throw new Error('No drag transfer'); transfer.effectAllowed = 'copy'; } catch { allowedRejected = true; }
      setUnrelated('type=' + event.type + ';get=' + (transfer ? transfer.dropEffect : 'absent') + '/' + (transfer ? transfer.effectAllowed : 'absent')
        + ';set=' + dropRejected + '/' + allowedRejected);
  }
  return <main>
    <button onClick={() => choose('accepted')}>Copy or move</button>
    <button onClick={() => choose('restricted')}>Copy only, request move</button>
    <button onClick={() => choose('uncancelled')}>Do not accept target</button>
    <button onClick={() => choose('cancelled')}>Cancel drag start</button>
    <button onClick={inspectUnrelated}>Inspect unrelated event</button>
    <div data-testid="drag-source" style={box} draggable onDragStart={event => {
      const transfer = event.dataTransfer;
      const initial = transfer.effectAllowed + '/' + transfer.dropEffect;
      const allowedReadback = allowed.map(value => { transfer.effectAllowed = value; return transfer.effectAllowed; });
      const dropReadback = drops.map(value => { transfer.dropEffect = value; return transfer.dropEffect; });
      transfer.effectAllowed = mode === 'restricted' ? 'copy' : 'copyMove';
      transfer.dropEffect = 'none';
      transfer.setData('text/plain', 'drag payload');
      setOver('not visited'); setDrop('not dropped'); setEnd('not ended');
      if (mode === 'cancelled') event.preventDefault();
      setStart('initial=' + initial + ';allowed=' + allowedReadback.join(',') + ';drop=' + dropReadback.join(',')
        + ';selected=' + transfer.effectAllowed + ';prevented=' + event.defaultPrevented);
    }} onDragEnd={event => setEnd('allowed=' + event.dataTransfer.effectAllowed + ';drop=' + event.dataTransfer.dropEffect)}>Drag item</div>
    <div data-testid="drag-target" style={box} onPaste={inspectUnrelated} onDragOver={event => {
      const transfer = event.dataTransfer, before = transfer.effectAllowed;
      transfer.effectAllowed = 'all';
      transfer.dropEffect = 'move';
      if (mode !== 'uncancelled') event.preventDefault();
      setOver('allowed=' + before + '->' + transfer.effectAllowed + ';drop=' + transfer.dropEffect
        + ';data=' + transfer.getData('text/plain') + ';prevented=' + event.defaultPrevented);
    }} onDrop={event => {
      const transfer = event.dataTransfer, before = transfer.effectAllowed;
      transfer.effectAllowed = 'all';
      transfer.dropEffect = 'move';
      event.preventDefault();
      setDrop('allowed=' + before + '->' + transfer.effectAllowed + ';drop=' + transfer.dropEffect
        + ';data=' + transfer.getData('text/plain') + ';prevented=' + event.defaultPrevented);
    }}>Drop target</div>
    <output data-testid="drag-mode">{mode}</output>
    <output data-testid="drag-start">{start}</output>
    <output data-testid="drag-over">{over}</output>
    <output data-testid="drag-drop">{drop}</output>
    <output data-testid="drag-end">{end}</output>
    <output data-testid="drag-unrelated">{unrelated}</output>
  </main>;
}
