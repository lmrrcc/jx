import {test} from 'node:test';
import assert from 'node:assert/strict';
import {PassThrough,Readable} from 'node:stream';
import {renderToPipeableStream} from 'react-server-dom-webpack/server.node';
import {createFromReadableStream} from 'react-server-dom-webpack/client.node';

test('native Flight binary values expose their actual byte spans and receiving aliasing',async()=>{
  const buffer=new Uint8Array([0,255,128,65,90,7]).buffer;
  const view=new Uint8Array(buffer,1,3),overlap=new Uint8Array(buffer,2,3);
  const source={buffer,bufferAgain:buffer,view,viewAgain:view,overlap,empty:new Uint8Array(0)};
  const output=new PassThrough(),errors=[];
  const renderer=renderToPipeableStream(source,{}, {onError:error=>{errors.push(error.message);return 'BINARY_PROOF';}});
  const root=createFromReadableStream(Readable.toWeb(output),{
    serverConsumerManifest:{moduleMap:{},serverModuleMap:null,moduleLoading:null}});
  renderer.pipe(output);
  try {
    const result=await root;
    assert.ok(result.buffer instanceof ArrayBuffer);
    assert.ok(result.view instanceof Uint8Array);
    assert.deepEqual([...new Uint8Array(result.buffer)],[0,255,128,65,90,7]);
    assert.deepEqual([...result.view],[255,128,65]);
    assert.deepEqual([...result.overlap],[128,65,90]);
    assert.equal(result.empty.byteLength,0);
    assert.equal(result.buffer,result.bufferAgain);
    assert.equal(result.view,result.viewAgain);
    assert.notEqual(result.view.buffer,result.buffer);
    result.view[1]=42;
    assert.deepEqual([...result.viewAgain],[255,42,65]);
    assert.deepEqual([...new Uint8Array(result.buffer)],[0,255,128,65,90,7]);
    assert.deepEqual([...result.overlap],[128,65,90]);
    assert.deepEqual(errors,[]);
  } finally {renderer.abort();output.destroy();}
});
