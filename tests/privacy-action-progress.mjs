import {chromium} from 'playwright';
import assert from 'node:assert/strict';
import {createServer} from 'node:http';
import {readFileSync} from 'node:fs';
import {join} from 'node:path';
const root=process.env.TANDA_TEST_SITE||process.cwd();
const server=createServer((req,res)=>{try{const p=new URL(req.url,'http://localhost').pathname,f=p==='/app'?'index.html':p.slice(1);res.setHeader('Content-Type',f.endsWith('.json')?'application/json':f.endsWith('.svg')?'image/svg+xml':f.endsWith('.png')?'image/png':f.endsWith('.mjs')?'application/javascript':'text/html');res.end(readFileSync(join(root,f)))}catch{res.statusCode=404;res.end()}});
await new Promise(r=>server.listen(0,'127.0.0.1',r));
const browser=await chromium.launch({executablePath:process.env.CHROMIUM_PATH,args:['--no-sandbox','--disable-dev-shm-usage']});
try{for(const [scheme,motion] of [['light','reduce'],['dark','no-preference']]){
 const p=await browser.newPage({viewport:{width:390,height:844},isMobile:true,hasTouch:true,colorScheme:scheme,reducedMotion:motion});
 const errors=[];p.on('pageerror',e=>errors.push(e.message));
 await p.goto('http://127.0.0.1:'+server.address().port+'/app');
 await p.evaluate(async()=>{
  const c=document.createElement('canvas');c.width=540;c.height=330;const x=c.getContext('2d');x.fillStyle='white';x.fillRect(0,0,c.width,c.height);x.fillStyle='#145';x.font='24px Arial';x.fillText('SYNTHETIC PAGE',40,60);const b=await canvasBlob(c,'image/png');
  const f={id:'f',kind:'folder',name:'Arsip',created:Date.now()},d={id:'d',kind:'doc',folder:'f',name:'Uji privasi',created:Date.now(),revision:'r',pages:[b,b],size:b.size*2};
  await dbOp('readwrite','add',f);await dbOp('readwrite','add',d);await dbOp('readwrite','add',await encryptDoc({...d,id:'locked',name:'Terkunci'},'synthetic-password'));collectionCache=null;await listLibrary();setLibLevel(f.id);
  window.trace=[];const meter=updateWorkMeter;updateWorkMeter=(...args)=>{meter(...args);trace.push([args[0].id,args[1],args[2],args[3]])};
  const wait=ms=>new Promise(r=>setTimeout(r,ms)),oldDerive=deriveDocKey;deriveDocKey=async(...args)=>{await wait(550);return oldDerive(...args)};
  const oldDecode=decodePhoto;decodePhoto=async(...args)=>{await wait(350);return oldDecode(...args)};
 });
 const expectMeter=async id=>{
  await p.locator('#'+id).waitFor();const style=await p.locator('#'+id).evaluate(e=>({state:e.parentElement.dataset.state,fill:getComputedStyle(e.parentElement.querySelector('.work-meter-fill')).transitionDuration,activity:getComputedStyle(e.parentElement.querySelector('.work-meter-pending'),'::after').animationName}));
  assert.equal(style.state,'running');assert.equal(style.fill,motion==='reduce'?'0s':'0.22s');assert.equal(style.activity,motion==='reduce'?'none':'workMeterActivity');
 };
 await p.evaluate(async()=>requestTemporaryUnlock(await dbOp('readonly','get','locked')));
 await p.locator('#docField-password').fill('wrong');await p.locator('#docFormConfirm').click();await expectMeter('importProgress');
 assert.equal(await p.locator('#importProgress').evaluate(e=>e.value),0,'pending key derivation is opaque');
 await p.waitForTimeout(100);assert.equal(await p.locator('#importProgress').evaluate(e=>e.value),0,'no synthetic progress');
 assert.equal(await p.evaluate(()=>window.__tandaCloseTop()),true);assert.equal(await p.locator('#docForm').isVisible(),true);
 await p.locator('#importDialog').waitFor({state:'hidden'});await p.locator('#docFormError').getByText(/Kata sandi salah/).waitFor();
 assert.equal(await p.evaluate(async()=>!!(await dbOp('readonly','get','locked')).locked),true);
 await p.locator('#docFormCancel').click();

 await p.evaluate(()=>beginRedact('d'));await p.waitForFunction(()=>redactSource&&!redactLoading);await p.locator('#redactNext').click();await p.waitForFunction(()=>redactLoading);
 assert.equal(await p.locator('#redactPrev').isDisabled(),true);assert.equal(await p.locator('#redactManual').isDisabled(),true);assert.equal(await p.locator('#redactSave').isDisabled(),true);assert.match(await p.locator('#redactStatus').textContent(),/Memuat halaman 2 dari 2/);assert.equal(await p.locator('#redactCanvas').getAttribute('aria-busy'),'true');await p.waitForFunction(()=>redactIndex===1&&!redactLoading);assert.equal(await p.locator('#redactPrev').isEnabled(),true);
 await p.locator('#redactManual').click();await p.locator('#docField-x').fill('0');await p.locator('#docField-y').fill('0');await p.locator('#docField-w').fill('50');await p.locator('#docField-h').fill('50');await p.locator('#docFormConfirm').click();await p.locator('#docForm').waitFor({state:'hidden'});
 await p.locator('#redactSave').click();await p.locator('#confirmAction').click();await expectMeter('importProgress');await p.waitForFunction(()=>trace.some(x=>x[0]==='importProgress'&&x[1]===1&&/Memproses halaman 2/.test(x[3])));await p.locator('#redactDialog').waitFor({state:'hidden'});assert.equal(await p.evaluate(async()=> (await dbOp('readonly','getAll')).filter(r=>r.name==='Uji privasi - Disensor').length),1);

 await p.evaluate(()=>openCompression('d'));await p.locator('#ctRun').click();await expectMeter('ctProgress');await p.locator('#ctCancel').click();await p.locator('#ctRun').waitFor();assert.match(await p.locator('#ctStatus').textContent(),/dibatalkan/);assert.equal(await p.locator('#ctDownload').isVisible(),false);
 await p.locator('#ctRun').click();await expectMeter('ctProgress');await p.locator('#ctDownload').waitFor();assert.match(await p.locator('#ctStatus').textContent(),/Target tercapai/);
 await p.evaluate(()=>{downloadFileDirect=async(file,report)=>{report?.({bytes:0,total:file.size,phase:'writing'});await new Promise(r=>setTimeout(r,550));report?.({bytes:file.size,total:file.size,phase:'finalizing'});await new Promise(r=>setTimeout(r,250));return true}});
 await p.locator('#ctDownload').click();await expectMeter('ctProgress');await p.waitForFunction(()=>document.querySelector('#ctStatus').textContent.includes('Menyimpan file'));assert.equal(await p.locator('#ctClose').isDisabled(),true);assert.notEqual(await p.locator('#ctProgress').evaluate(e=>e.value/e.max),1);await p.locator('#ctDownload').waitFor();assert.match(await p.locator('#ctStatus').textContent(),/tersimpan di Downloads/);await p.locator('#ctClose').click();

 await p.evaluate(()=>{prepareOcrCache=async()=>{await new Promise(r=>setTimeout(r,550))};ocrLoadScript=async()=>{window.Tesseract={createWorker:async(lang,mode,opts)=>({terminate:async()=>{},recognize:async()=>{opts.logger({status:'recognizing text',progress:.5});await new Promise(r=>setTimeout(r,350));opts.logger({status:'recognizing text',progress:1});return {data:{text:'SYNTHETIC PAGE',blocks:[]}}}})}}});
 await p.evaluate(()=>beginOcr('d'));await p.locator('#ocrRecognize').click();await expectMeter('ocrProgress');assert.equal(await p.locator('#ocrProgress').evaluate(e=>e.value),0);
 await p.waitForFunction(()=>trace.some(x=>x[0]==='ocrProgress'&&x[1]===1.5));await p.waitForFunction(()=>trace.some(x=>x[0]==='ocrProgress'&&/Menyimpan teks/.test(x[3])));assert.equal(await p.locator('#ocrClose').isDisabled(),true);await p.waitForFunction(()=>!ocrWorking);assert.match(await p.locator('#ocrText').inputValue(),/SYNTHETIC PAGE/);
 await p.locator('#ocrExport').click();await expectMeter('ocrProgress');await p.waitForFunction(()=>document.querySelector('#ocrStatus').textContent.includes('Menyimpan file'));assert.equal(await p.locator('#ocrClose').isDisabled(),true);await p.waitForFunction(()=>!ocrWorking);assert.match(await p.locator('#ocrStatus').textContent(),/tersimpan di Downloads/);await p.locator('#ocrClose').click();
 assert.deepEqual(errors,[]);console.log('PASS unlock failure, redact loading and save phases, compression safe cancel and native completion, OCR phases and export',scheme,motion);await p.close();
}}finally{await browser.close();await new Promise(r=>server.close(r))}
