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
