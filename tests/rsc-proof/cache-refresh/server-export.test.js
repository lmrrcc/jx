import {test} from 'node:test';
import assert from 'node:assert/strict';
import * as React from 'react';
test('the pinned react-server entry exports cache and signal but no refresh hook', () => {
  assert.equal(React.version, '19.3.1');
  assert.equal(typeof React.cache, 'function');
  assert.equal(typeof React.cacheSignal, 'function');
  assert.equal(Object.hasOwn(React, 'unstable_useCacheRefresh'), false);
});
