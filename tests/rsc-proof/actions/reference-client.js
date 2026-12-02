'use client';
import {createElement as h, useActionState, useState, useTransition, startTransition, useLayoutEffect, useRef} from 'react';
import {useFormStatus} from 'react-dom';
export {Counter} from '../reference-client.js';
export function NativeNotes({children, preview, save, note}) {
  return h('section', {'data-testid':'native-props'},
    h('aside', {'data-testid':'server-children'}, children), h(NotesForm, {preview, save, note}));
}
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
function PostbackForm({action: server, name, permalink, note, csrf, operation, build, disabled, replay}) {
  const clientAction = (previous, fields) => server(previous, fields);
  const [state, action, pending] = useActionState(replay ? clientAction : server, '0\nREADY\nFirst note', permalink === null ? undefined : permalink);
  const split = state.indexOf('\n'), second = state.indexOf('\n', split + 1);
  return h('section', {'data-testid': name}, h('h2', null, name), h('form', {action},
    h('input', {type: 'hidden', name: 'note', value: note}),
    h('input', {type: 'hidden', name: '_csrf', value: csrf}),
    h('input', {type: 'hidden', name: '_operation', value: operation}),
    h('input', {type: 'hidden', name: '_build', value: build}),
    h('input', {type: 'hidden', name: '_schema', value: 'note-state.v1'}),
    h('label', null, 'Title', h('input', {name: 'title', defaultValue: 'First note'})),
    h('button', {type: 'submit', disabled}, 'Save note')),
    h('p', {'data-testid': name + '-saved'}, state.slice(second + 1) + ':' + state.slice(0, split) + ':' + state.slice(split + 1, second)),
    h('p', {'data-testid': name + '-pending'}, String(pending)));
}
export function PostbackApp(props) {
  return h('main', null, h('h1', null, 'Progressive Java forms'),
    h(PostbackForm, {...props, key: props.primaryKey, action: props.save, name: 'primary', disabled: false}),
    h(PostbackForm, {...props, action: props.save, name: 'different-permalink', permalink: props.otherPermalink, disabled: false}),
    h(PostbackForm, {...props, action: props.other, name: 'different-action', disabled: true}),
    h(PostbackForm, {...props, action: props.bound, name: 'different-signature', disabled: true}));
}
