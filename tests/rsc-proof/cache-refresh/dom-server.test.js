import {test} from 'node:test';
import assert from 'node:assert/strict';
import * as React from 'react';
import {renderToString} from 'react-dom/server';
test('the DOM-server hook exists but invoking refresh throws during SSR', () => {
  const failure = /Cache cannot be refreshed during server rendering/;
  let refresh;
  function Capture() { refresh = React.unstable_useCacheRefresh(); return React.createElement('p', null, 'ready'); }
  assert.equal(renderToString(React.createElement(Capture)), '<p>ready</p>');
  assert.equal(typeof refresh, 'function');
  assert.throws(() => refresh(), failure);
  function Invoke() { React.unstable_useCacheRefresh()(); return React.createElement('p', null, 'unreachable'); }
  assert.throws(() => renderToString(React.createElement(Invoke)), failure);
});
