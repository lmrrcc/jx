import {test} from 'node:test';
import assert from 'node:assert/strict';
import {Readable,PassThrough} from 'node:stream';
import {createTemporaryReferenceSet as clientSet,encodeReply,createFromReadableStream} from 'react-server-dom-webpack/client.node';
import {createTemporaryReferenceSet as serverSet,decodeReply,renderToPipeableStream} from 'react-server-dom-webpack/server.node';

const manifest={moduleMap:{},serverModuleMap:{},moduleLoading:null};
async function decode(value,set,receiving=set) {
  const serverReferences=serverSet();
  const input=await decodeReply(await encodeReply([value],{temporaryReferences:set}),{},
    {temporaryReferences:serverReferences,arraySizeLimit:8});
  const output=new PassThrough();
  const failures=[];
  const renderer=renderToPipeableStream({value:input[0]}, {},
    {temporaryReferences:serverReferences,onError:error=>{failures.push(error);return 'temporary-proof';}});
  const result=createFromReadableStream(Readable.toWeb(output),
    {serverConsumerManifest:manifest,temporaryReferences:receiving});
  renderer.pipe(output);
  try { return {value:(await result).value,opaque:input[0],failures}; }
  finally {renderer.abort();output.destroy();}
}

test('native temporary references round-trip identity but grant no server invocation',async()=>{
  const callback=()=> 'client-owned';
  const set=clientSet();
  const result=await decode(callback,set);
  assert.equal(result.value,callback);
  assert.equal(result.value(),'client-owned');
  assert.throws(()=>result.opaque(),/temporary Client Reference/);
  assert.deepEqual(result.failures,[]);
  assert.ok(set.size>0);
  set.clear();
  assert.equal(set.size,0);
});

test('native temporary reference identity belongs to the paired client request set',async()=>{
  const a=()=> 'a',b=()=> 'b';
  const first=clientSet(),second=clientSet();
  const [one,two]=await Promise.all([decode(a,first),decode(b,second)]);
  assert.equal(one.value,a);assert.equal(two.value,b);
  const missing=await decode(a,clientSet(),clientSet());
  assert.equal(missing.value,undefined,'native lookup does not invent an identity for an empty set');
  const wrong=await decode(a,clientSet(),second);
  assert.equal(wrong.value,b,'native request-local reference IDs can collide across different sets');
  first.clear();second.clear();
});
