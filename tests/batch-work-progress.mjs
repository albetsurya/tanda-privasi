import {chromium} from 'playwright';
import assert from 'node:assert/strict';
import {createServer} from 'node:http';
import {readFileSync} from 'node:fs';
import {join} from 'node:path';
const root=process.env.TANDA_TEST_SITE||process.cwd(),server=createServer((req,res)=>{try{const route=new URL(req.url,'http://localhost').pathname,name=route==='/app'?'index.html':route.slice(1);res.setHeader('Content-Type',name.endsWith('.svg')?'image/svg+xml':name.endsWith('.png')?'image/png':name.endsWith('.json')?'application/json':'text/html');res.end(readFileSync(join(root,name)))}catch{res.statusCode=404;res.end()}});
await new Promise(r=>server.listen(0,'127.0.0.1',r));
const browser=await chromium.launch({executablePath:process.env.CHROMIUM_PATH,args:['--no-sandbox','--disable-dev-shm-usage']});
try{
 const p=await browser.newPage({viewport:{width:390,height:844},isMobile:true,hasTouch:true,colorScheme:'dark',reducedMotion:'reduce'});
 const errors=[];p.on('pageerror',e=>errors.push(e.message));await p.goto('http://127.0.0.1:'+server.address().port+'/app');await p.locator('#libraryDialog').waitFor();
 const ids=await p.evaluate(async()=>{
  const folder=crypto.randomUUID(),now=Date.now();await dbOp('readwrite','put',{id:folder,kind:'folder',name:'Synthetic folder',created:now,updated:now});
  const c=document.createElement('canvas');c.width=300;c.height=200;c.getContext('2d').fillRect(0,0,300,200);const b=await canvasBlob(c,'image/png'),ids=[];
  for(let i=0;i<2;i++){const id=crypto.randomUUID();ids.push(id);await dbOp('readwrite','put',{id,kind:'doc',folder,name:'Synthetic '+(i+1),created:now,updated:now,revision:crypto.randomUUID(),pages:[b],pageSizes:[[225,150]],size:b.size,baked:false})}
  collectionCache=null;await listLibrary();setLibLevel(folder);window.batchTrace=[];const meter=updateWorkMeter;updateWorkMeter=(...args)=>{meter(...args);if(args[0].id==='importProgress')batchTrace.push([args[1],args[2],args[3]])};
  for(const name of ['encryptDoc','decryptDoc']){const fn=name==='encryptDoc'?encryptDoc:decryptDoc;const delayed=async(...args)=>{await new Promise(r=>setTimeout(r,350));return fn(...args)};if(name==='encryptDoc')encryptDoc=delayed;else decryptDoc=delayed}
  return ids;
 });
 for(const action of ['lock','unlock','merge']){
  await p.evaluate(([a,ids])=>runDocAction(a,ids),[action,ids]);
  await p.locator('#docForm').waitFor();
  if(action!=='merge'){await p.locator('#docField-password').fill('synthetic-password-2027');if(action==='lock')await p.locator('#docField-confirm').fill('synthetic-password-2027')}
  await p.evaluate(()=>batchTrace=[]);await p.locator('#docFormConfirm').click();await p.locator('#importDialog').waitFor();
  await p.waitForFunction(()=>/dokumen 1 dari 2/i.test(document.querySelector('#importStatus').textContent));
  assert.ok(await p.locator('#importProgress').evaluate(e=>e.value<e.max));
  const during=await p.evaluate(async ids=> Promise.all(ids.map(id=>dbOp('readonly','get',id))),ids);
  assert.ok(during.every(r=>!!r.locked===(action==='unlock')),'source is unchanged before atomic commit');
  await p.locator('#importDialog').waitFor({state:'hidden'});await p.locator('#docForm').waitFor({state:'hidden'});
  const trace=await p.evaluate(()=>batchTrace);assert.ok(trace.some(t=>/dokumen 2 dari 2/i.test(t[2])));assert.ok(trace.every((t,i)=>!i||t[0]>=trace[i-1][0]));assert.equal(trace.at(-1)[0],trace.at(-1)[1]);
  const after=await p.evaluate(async()=> (await dbOp('readonly','getAll')).filter(r=>r.kind==='doc'));assert.equal(after.length,action==='merge'?3:2);assert.ok(after.filter(r=>ids.includes(r.id)).every(r=>!!r.locked===(action==='lock')));if(action==='merge')assert.equal(after.find(r=>!ids.includes(r.id)).pages.length,2);
 }
 assert.deepEqual(errors,[]);console.log('PASS batch lock, unlock, merge actual progress counts, atomic source retention and completion');
 await p.close();
}finally{await browser.close();await new Promise(r=>server.close(r))}
