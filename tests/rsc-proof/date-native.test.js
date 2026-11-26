import {test} from 'node:test';
import assert from 'node:assert/strict';
import {PassThrough,Readable} from 'node:stream';
import {renderToPipeableStream} from 'react-server-dom-webpack/server.node';
import {createFromReadableStream} from 'react-server-dom-webpack/client.node';

test('actual native Flight preserves Date milliseconds at epoch and native range boundaries',async()=>{
  const millis=[0,-1,8640000000000000,-8640000000000000];
  const output=new PassThrough();
  const errors=[];
  const stream=renderToPipeableStream(millis.map(value=>new Date(value)),{},
    {onError:error=>{errors.push(error);return 'date-native-proof';}});
  const value=createFromReadableStream(Readable.toWeb(output),
    {serverConsumerManifest:{moduleMap:{},serverModuleMap:{},moduleLoading:null}});
  stream.pipe(output);
  try {
    const decoded=await value;
    assert.deepEqual(decoded.map(date=>Date.prototype.getTime.call(date)),millis);
    assert.deepEqual(errors,[]);
  } finally {stream.abort();output.destroy();}
});

test('native Flight Date aliasing and Invalid Date are observed through the actual codec', async () => {
  const first = new Date(0), second = new Date(0), invalid = new Date(NaN);
  const output = new PassThrough(), errors = [];
  const stream = renderToPipeableStream([first, first, second, invalid], {},
    {onError:error=>{errors.push(error);return 'date-native-proof';}});
  const decoded = createFromReadableStream(Readable.toWeb(output),
    {serverConsumerManifest:{moduleMap:{},serverModuleMap:{},moduleLoading:null}});
  stream.pipe(output);
  try {
    const values = await decoded;
    assert.equal(values[0].getTime(), 0);
    assert.equal(values[1].getTime(), 0);
    assert.equal(values[2].getTime(), 0);
    assert.notEqual(values[0], values[2], 'equal Date values remain distinct objects');
    assert.equal(values[3], null, 'pinned Flight loses Invalid Date through native toJSON; a typed envelope must distinguish it');
    assert.deepEqual(errors, []);
    // This assertion records the pinned transport, not an invented identity guarantee.
    assert.notEqual(values[0], values[1], 'pinned Flight emits Date values separately even when the sender aliases them');
  } finally { stream.abort(); output.destroy(); }
});
