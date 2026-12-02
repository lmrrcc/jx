// Framework-only, loopback read-only forwarding proof. It authorizes no mutation
// and never sees the original Java client values behind temporary proxies.
import {PassThrough} from 'node:stream';
import {createTemporaryReferenceSet, decodeReply, renderToPipeableStream} from 'react-server-dom-webpack/server.node';

const pending = new Map();
const uuid = /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/;
async function body(request, limit) {
  const chunks=[]; let bytes=0;
  for await (const chunk of request) { bytes+=chunk.length; if(bytes>limit) throw new Error('Oversized temporary request'); chunks.push(chunk); }
  return Buffer.concat(chunks).toString('utf8');
}
export async function handleTemporary(request,response,url,origin) {
  if (!['/temporary','/temporary-release','/temporary-state'].includes(url.pathname)) return false;
  if (url.pathname==='/temporary-state' && request.method==='GET') {
    const owner=url.searchParams.get('owner');
    const entry=pending.get(owner);
    response.writeHead(entry?200:404,{'Content-Type':'application/json','Cache-Control':'no-store'});
    response.end(JSON.stringify(entry?{rendered:entry.rendered,opaque:entry.opaque}:{}));return true;
  }
  if (request.method!=='POST'||request.headers.origin!==origin) {response.writeHead(403).end();return true;}
  if (url.pathname==='/temporary-release') {
    try {
      const input=JSON.parse(await body(request,512));
      if (!input || Object.keys(input).sort().join(',')!=='owner,phase' || !uuid.test(input.owner)||!['root','eof','whole'].includes(input.phase))
        throw new Error('Invalid temporary release');
      const entry=pending.get(input.owner);
      if (!entry) {response.writeHead(404).end();return true;}
      if (!entry.ready) {response.writeHead(409).end();return true;}
      if(input.phase==='root'||input.phase==='whole')entry.render();
      if(input.phase==='eof'||input.phase==='whole')entry.finish();
      response.writeHead(204).end();
    } catch {response.writeHead(400).end();}
    return true;
  }
  if(url.pathname!=='/temporary'){response.writeHead(405).end();return true;}
  const owner=request.headers['x-jx-temporary-owner'],schema=request.headers['x-jx-temporary-schema'];
  const mode=url.searchParams.get('mode')||'hold';
  if(!uuid.test(owner||'')||schema!=='callback.v1'||!['hold','wrong-owner','unknown','large'].includes(mode)||pending.has(owner)) {
    response.writeHead(400).end();return true;
  }
  if(pending.size>=8){response.writeHead(503).end();return true;}
  let closed=false,stream=null,output=null,rootEnded=false,finishRequested=false;
  const entry={ready:false,rendered:false,opaque:false,render,finish,payload:()=>({owner,schema,values:input.values,references})};
  pending.set(owner,entry);
  const deadline=setTimeout(()=>{response.destroy();cleanup();},10000);
  function cleanup(){
    if(closed)return;closed=true;clearTimeout(deadline);pending.delete(owner);
    stream?.abort();output?.destroy();
  }
  response.once('close',cleanup);response.once('error',cleanup);
  let input,references;
  function render(){
    if(closed||entry.rendered)return;
    entry.rendered=true;
    const other=mode==='wrong-owner'?[...pending.entries()].find(([id,item])=>id!==owner&&item.opaque)?.[1]:null;
    const source=other?other.payload():{owner,schema,values:input.values,references};
    const responseOwner=mode==='wrong-owner'?(other?source.owner:'00000000-0000-4000-8000-000000000000'):owner;
    const value={owner:responseOwner,schema,values:mode==='unknown'?['not-a-temporary-reference']:source.values};
    response.writeHead(200,{'Content-Type':'text/x-component','Cache-Control':'no-store',
      'X-JX-Temporary-Owner':responseOwner,'X-JX-Temporary-Schema':schema});
    if(mode==='large'){response.end(' '.repeat(65537));return;}
    output=new PassThrough();
    output.on('error',()=>{response.destroy();cleanup();});
    output.once('end',()=>{rootEnded=true;if(finishRequested)response.end();});
    output.pipe(response,{end:false});
    stream=renderToPipeableStream(value,{}, {temporaryReferences:source.references,onError(){return 'TEMPORARY_PROOF_FAILED';}});
    stream.pipe(output);
  }
  function finish(){finishRequested=true;if(rootEnded)response.end();}
  try {
    const encoded=await body(request,65536);
    references=createTemporaryReferenceSet();
    input=await decodeReply(encoded,{}, {temporaryReferences:references,arraySizeLimit:32});
    if(closed)return true;
    if(!input||Object.keys(input).sort().join(',')!=='owner,schema,values'||input.owner!==owner||input.schema!==schema||
      !Array.isArray(input.values)||input.values.length<1||input.values.length>32||input.values.some(value=>typeof value!=='function'))
      throw new Error('Invalid temporary input');
    try {input.values[0]();}catch(error){entry.opaque=/temporary Client Reference/.test(error.message);}
    if(!entry.opaque)throw new Error('Server could invoke a temporary value');
    entry.ready=true;
    if(mode!=='hold'){render();finish();}
  } catch {
    cleanup();if(!response.headersSent)response.writeHead(400).end();else response.destroy();
  }
  return true;
}
