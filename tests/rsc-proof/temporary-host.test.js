import assert from 'node:assert/strict';
import {once} from 'node:events';
import {createServer, request} from 'node:http';
import {Readable} from 'node:stream';
import {test} from 'node:test';
import {createTemporaryReferenceSet, encodeReply, createFromReadableStream} from 'react-server-dom-webpack/client.node';
import {handleTemporary} from './temporary-host.js';

test('early release of a slow request does not consume its later valid release', {timeout:10000}, async()=>{
  const owner=crypto.randomUUID(),schema='callback.v1',callback=()=> 'original';
  const references=createTemporaryReferenceSet();
  const body=await encodeReply({owner,schema,values:[callback]}, {temporaryReferences:references});
  assert.equal(typeof body,'string');
  const started=Promise.withResolvers(),ready=Promise.withResolvers();
  let origin;
  const server=createServer((incoming,outgoing)=>{
    const url=new URL(incoming.url,origin);
    const handled=handleTemporary(incoming,outgoing,url,origin);
    if(url.pathname==='/temporary') {
      started.resolve();
      handled.then(ready.resolve,ready.reject);
    }
    handled.catch(error=>{outgoing.destroy(error);});
  });
  server.listen(0,'127.0.0.1');await once(server,'listening');
  origin='http://127.0.0.1:'+server.address().port;
  const exchange=request(origin+'/temporary',{method:'POST',headers:{Origin:origin,
    'X-JX-Temporary-Owner':owner,'X-JX-Temporary-Schema':schema,'Content-Type':'text/plain'} });
  const response=once(exchange,'response').then(([value])=>value);
  response.catch(()=>{});
  const release=()=>fetch(origin+'/temporary-release',{method:'POST',headers:{Origin:origin,'Content-Type':'application/json'},
    body:JSON.stringify({owner,phase:'whole'})});
  try {
    exchange.write(body.slice(0,1));await started.promise;
    assert.equal((await release()).status,409);
    const state=await (await fetch(origin+'/temporary-state?owner='+owner)).json();
    assert.equal(state.rendered,false);
    exchange.end(body.slice(1));await ready.promise;
    assert.equal((await release()).status,204);
    const incoming=await response;
    assert.equal(incoming.statusCode,200);
    const result=await createFromReadableStream(Readable.toWeb(incoming),{
      serverConsumerManifest:{moduleMap:{},serverModuleMap:null,moduleLoading:null},temporaryReferences:references});
    assert.equal(result.values[0],callback);
    assert.equal(result.values[0](),'original');
  } finally {
    exchange.destroy();server.closeAllConnections();
    await new Promise(resolve=>server.close(resolve));
  }
});
