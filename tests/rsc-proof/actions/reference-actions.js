import {registerServerReference} from 'react-server-dom-webpack/server.node';
import {verifiedContext} from './context.js';
const notes = new Map([
  ['alice-note', {subject: 'alice', tenant: 'alpha', version: 0, title: 'First note'}],
  ['bob-note', {subject: 'bob', tenant: 'beta', version: 0, title: 'First note'}]
]);
const completed = new Map();
let writeCount = 0;
export const writes = () => writeCount;
export function reset() {
  notes.clear(); completed.clear(); writeCount = 0;
  notes.set('alice-note', {subject: 'alice', tenant: 'alpha', version: 0, title: 'First note'});
  notes.set('bob-note', {subject: 'bob', tenant: 'beta', version: 0, title: 'First note'});
}
export const preview = registerServerReference(async function (input) {
  const request = verifiedContext('notes.preview.v1');
  if (arguments.length !== 1 || typeof input !== 'string' || input.length > 80) throw new Error('Invalid preview');
  await request.ready;
  if (input === 'fail-secret') throw new Error('JX_NOTE_SERVER_SECRET_DO_NOT_SERIALIZE');
  return input.trim().toUpperCase();
}, 'notes.preview.v1', null);
export const save = registerServerReference(async function (previous, data) {
  const request = verifiedContext('notes.save.v1');
  if (arguments.length !== 2 || !(data instanceof FormData) || typeof previous !== 'string' ||
      previous.length > 100 || !/^(0|[1-9][0-9]{0,6})\n(READY|SAVED|INVALID|CONFLICT)\n[\s\S]{0,80}$/.test(previous)) throw new Error('Invalid previous state');
  const version = Number(previous.slice(0, previous.indexOf('\n')));
  if (version > 1_000_000) throw new Error('Invalid version');
  await request.ready;
  const ids = data.getAll('note'), titles = data.getAll('title');
  if (ids.length !== 1 || titles.length !== 1 || typeof ids[0] !== 'string' || typeof titles[0] !== 'string') throw new Error('Invalid fields');
  const id = ids[0], title = titles[0], current = notes.get(id);
  if (!current || current.subject !== request.subject || current.tenant !== request.tenant) throw new Error('Note operation denied');
  const key = request.tenant + ':' + request.subject + ':' + request.operation;
  const old = completed.get(key);
  if (old) {
    if (old.id !== id || old.version !== version || old.title !== title) throw new Error('Operation ID reused');
    return old.result;
  }
  if (completed.size >= 128) throw new Error('Proof operation capacity reached');
  let status;
  if (!title.trim() || title.length > 80 || title.includes('\0')) status = 'INVALID';
  else if (version !== current.version) status = 'CONFLICT';
  else { current.title = title.trim(); current.version++; writeCount++; status = 'SAVED'; }
  const result = current.version + '\n' + status + '\n' + current.title;
  completed.set(key, {id, version, title, result});
  return result;
}, 'notes.save.v1', null);
