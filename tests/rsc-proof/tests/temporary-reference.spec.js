import {expect,test} from '@playwright/test';
const pageErrors=new WeakMap();

async function open(page,side){
  const errors=[];
  pageErrors.set(page,errors);
  page.on('pageerror',error=>errors.push(error.message));
  page.on('console',message=>{if(['error','warning'].includes(message.type()))errors.push(message.text());});
  // Observe the real Response without replacing transport, decoding or ownership.
  await page.addInitScript(()=>{
    const nativeFetch=globalThis.fetch,responses=new Map();
    globalThis.__temporaryResponses=responses;
    globalThis.fetch=async function(input,options){
      const response=await nativeFetch.call(this,input,options);
      if(typeof input==='string'&&input.startsWith('/temporary?')) {
        const owner=new Headers(options.headers).get('X-JX-Temporary-Owner');
        if(responses.size===32)responses.delete(responses.keys().next().value);
        responses.set(owner,response);
      }
      return response;
    };
  });
  await page.goto('/?mode=temporary&side='+side);
  await expect(page.getByRole('heading',{name:'Owned temporary references'})).toBeVisible();
  return errors;
}
async function start(page,label,action='Start'){
  await page.getByRole('button',{name:action+' '+label,exact:true}).click();
  await expect.poll(async()=>({status:await page.getByTestId('temporary-status-'+label).textContent(),errors:pageErrors.get(page)}))
    .toEqual({status:'pending',errors:[]});
  const owner=await page.getByTestId('temporary-owner-'+label).textContent();
  await expect.poll(async()=>{
    const response=await page.request.get('/temporary-state?owner='+owner);return response.ok()?(await response.json()).opaque:false;
  }).toBe(true);
  return owner;
}
async function release(page,owner,phase){
  return (await page.request.post('/temporary-release',{
    headers:{Origin:new URL(page.url()).origin},data:{owner,phase}})).status();
}
async function absent(page,owner){
  await expect.poll(async()=>(await page.request.get('/temporary-state?owner='+owner)).status()).toBe(404);
}
async function unlocked(page,owner){
  await expect.poll(()=>page.evaluate(id=>globalThis.__temporaryResponses.get(id)?.body.locked,owner)).toBe(false);
}

test('two Java/native temporary owners return exact values only after EOF and remain isolated',async({page},info)=>{
  const errors=await open(page,info.project.name);
  const a=await start(page,'A'),b=await start(page,'B');expect(a).not.toBe(b);
  expect(await release(page,b,'root')).toBe(204);
  await expect(page.getByTestId('temporary-decoded-B')).toHaveText('1');
  await expect(page.getByTestId('temporary-status-B')).toHaveText('pending');
  await expect(page.getByTestId('temporary-calls-B')).toHaveText('0');
  expect(await release(page,b,'eof')).toBe(204);
  await expect(page.getByTestId('temporary-status-B')).toHaveText('same:B,B-second;closed=true');
  await expect(page.getByTestId('temporary-calls-B')).toHaveText('2');
  await expect(page.getByTestId('temporary-status-A')).toHaveText('pending');
  expect(await release(page,a,'whole')).toBe(204);
  await expect(page.getByTestId('temporary-status-A')).toHaveText('same:A,A-second;closed=true');
  await absent(page,a);await absent(page,b);expect(errors).toEqual([]);
});

test('wrong ownership, unknown placeholders and limits reject without invoking callbacks',async({page},info)=>{
  const errors=await open(page,info.project.name);
  const b=await start(page,'B');
  for(const label of ['Wrong response','Unknown result','Oversized result','Expire']){
    await page.getByRole('button',{name:label+' A',exact:true}).click();
    await expect(page.getByTestId('temporary-status-A')).toHaveText('rejected;closed=true');
    await expect(page.getByTestId('temporary-calls-A')).toHaveText('0');
    await expect(page.getByTestId('temporary-status-B')).toHaveText('pending');
    if(label==='Wrong response')await expect(page.getByTestId('temporary-decoded-A')).toHaveText('0');
  }
  await page.getByRole('button',{name:'Reject foreign reference A',exact:true}).click();
  await expect(page.getByTestId('temporary-status-A')).toHaveText('foreign rejected');
  await page.getByRole('button',{name:'Reject oversized registration A',exact:true}).click();
  await expect(page.getByTestId('temporary-status-A')).toHaveText('bounds rejected');
  expect(await release(page,b,'whole')).toBe(204);
  await expect(page.getByTestId('temporary-status-B')).toHaveText('same:B,B-second;closed=true');
  expect(errors).toEqual([]);
});

test('explicit disposal, replacement and unmount release the old request and reject late output',async({page},info)=>{
  const errors=await open(page,info.project.name);
  const old=await start(page,'A');
  await page.getByRole('button',{name:'Cancel A',exact:true}).click();
  await expect(page.getByTestId('temporary-status-A')).toHaveText('rejected;closed=true');
  await absent(page,old);expect(await release(page,old,'whole')).toBe(404);
  const decoded=await start(page,'A');
  expect(await release(page,decoded,'root')).toBe(204);
  await expect(page.getByTestId('temporary-decoded-A')).toHaveText('1');
  await expect(page.getByTestId('temporary-status-A')).toHaveText('pending');
  await page.getByRole('button',{name:'Cancel A',exact:true}).click();
  await expect(page.getByTestId('temporary-status-A')).toHaveText('rejected;closed=true');
  await expect(page.getByTestId('temporary-calls-A')).toHaveText('0');
  await absent(page,decoded);expect(await release(page,decoded,'eof')).toBe(404);
  await unlocked(page,decoded);
  const replaced=await start(page,'A');
  const fresh=await start(page,'A');expect(fresh).not.toBe(replaced);await absent(page,replaced);
  expect(await release(page,replaced,'whole')).toBe(404);
  await page.getByRole('button',{name:'Toggle temporary A',exact:true}).click();
  await expect(page.getByTestId('temporary-status-A')).toHaveCount(0);await absent(page,fresh);
  await page.getByRole('button',{name:'Toggle temporary A',exact:true}).click();
  await expect(page.getByTestId('temporary-status-A')).toHaveText('idle');
  const remounted=await start(page,'A');expect(remounted).not.toBe(fresh);
  expect(await release(page,remounted,'whole')).toBe(204);
  await expect(page.getByTestId('temporary-status-A')).toHaveText('same:A,A-second;closed=true');
  expect(errors).toEqual([]);
});

test('a decoded-root observer failure preserves the original error and releases the unfinished stream',async({page},info)=>{
  const errors=await open(page,info.project.name);
  const owner=await start(page,'A','Fail observer');
  expect(await release(page,owner,'root')).toBe(204);
  await expect(page.getByTestId('temporary-decoded-A')).toHaveText('1');
  await expect(page.getByTestId('temporary-status-A')).toHaveText('observer-same=true;closed=true');
  await expect(page.getByTestId('temporary-calls-A')).toHaveText('0');
  await absent(page,owner);expect(await release(page,owner,'eof')).toBe(404);
  await unlocked(page,owner);
  const fresh=await start(page,'A');
  expect(await release(page,fresh,'whole')).toBe(204);
  await expect(page.getByTestId('temporary-status-A')).toHaveText('same:A,A-second;closed=true');
  expect(errors).toEqual([]);
});
