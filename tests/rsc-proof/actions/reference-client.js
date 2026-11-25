'use client';
import {createElement as h, useActionState, useState, useTransition, startTransition, useLayoutEffect, useRef} from 'react';
import {useFormStatus} from 'react-dom';
function Progress() { return h('output', {'data-testid': 'form-pending'}, String(useFormStatus().pending)); }
export function NotesForm({preview: previewAction, save, note}) {
  const [title, setTitle] = useState('First note'), [preview, setPreview] = useState('not requested');
  const [pending, transition] = useTransition();
  const [state, action, actionPending] = useActionState(save, '0\nREADY\nFirst note');
  const committed = useRef(null), [pulse, setPulse] = useState(0);
  const sameSnapshot = committed.current === null || committed.current === state;
  useLayoutEffect(() => { committed.current = state; }, [state]);
  const separator = state.indexOf('\n'), second = state.indexOf('\n', separator + 1);
  return h('main', null, h('h1', null, 'Java Server Functions'),
    h('form', {action}, h('input', {type: 'hidden', name: 'note', value: note}),
      h('label', null, 'Title', h('input', {name: 'title', value: title, onChange: event => setTitle(event.currentTarget.value)})),
      h('button', {type: 'submit'}, 'Save note'), h(Progress)),
    h('p', {'data-testid': 'saved'}, state.slice(second + 1) + ':' + state.slice(0, separator) + ':' + state.slice(separator + 1, second)),
    h('p', {'data-testid': 'action-pending'}, String(actionPending)),
    h('button', {onClick: () => transition(async () => { const result = await previewAction(title); startTransition(() => setPreview(result)); })}, 'Preview on server'),
    h('p', {'data-testid': 'preview'}, preview), h('p', {'data-testid': 'preview-pending'}, String(pending)),
    h('button', {onClick: () => setPulse(value => value + 1)}, 'Rerender form'),
    h('p', {'data-testid': 'state-identity'}, sameSnapshot ? 'same' : 'changed'), h('p', {'data-testid': 'pulse'}, pulse));
}
