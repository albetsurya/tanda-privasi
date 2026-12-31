import {chromium} from 'playwright';import assert from 'node:assert/strict';import {createServer} from 'node:http';import {readFileSync} from 'node:fs';import {join} from 'node:path';
const root=process.env.TANDA_TEST_SITE||process.cwd(),server=createServer((req,res)=>{try{const p=new URL(req.url,'http://localhost').pathname,f=p==='/app'?'index.html':p.slice(1);res.setHeader('Content-Type',f.endsWith('.json')?'application/json':f.endsWith('.svg')?'image/svg+xml':f.endsWith('.png')?'image/png':f.endsWith('.mjs')?'application/javascript':'text/html');res.end(readFileSync(join(root,f)))}catch{res.statusCode=404;res.end()}});await new Promise(r=>server.listen(0,'127.0.0.1',r));const browser=await chromium.launch({executablePath:process.env.CHROMIUM_PATH,args:['--no-sandbox','--disable-dev-shm-usage']});
try {
const page=await browser.newPage({viewport:{width:390,height:844},isMobile:true,hasTouch:true,colorScheme:'dark',reducedMotion:'reduce'});
const errors=[];page.on('pageerror',e=>errors.push(e.message));
await page.goto('http://127.0.0.1:'+server.address().port+'/app');
await page.evaluate(async()=>{const c=document.createElement('canvas');c.width=250;c.height=150;const x=c.getContext('2d');x.fillStyle='#fff';x.fillRect(0,0,250,150);x.fillStyle='#153';x.fillText('SYNTHETIC TEST DATA',20,50);const blob=await canvasBlob(c,'image/png');await dbOp('readwrite','add',{id:'a',kind:'folder',name:'Identitas',created:Date.now()});const rec={id:'d',kind:'doc',folder:'a',name:'Dokumen uji',created:Date.now(),pages:[blob],size:blob.size,baked:false,ocr:{text:'sensitive'}};await dbOp('readwrite','add',await encryptDoc(rec,'password-doc-123'))});
await page.reload();
await page.getByRole('button',{name:'Identitas 1 dokumen'}).click();
await page.getByRole('button',{name:'Edit Dokumen uji',exact:true}).click();
await page.locator('#docField-password').fill('wrong');
await page.locator('#docFormConfirm').click();
await page.getByText('Kata sandi salah atau dokumen rusak.').waitFor();
await page.locator('#docField-password').fill('password-doc-123');
await page.locator('#docFormConfirm').click();
await page.waitForFunction(()=>activeLockSession?.id==='d');
await page.locator('#docForm').waitFor({state:'hidden'});
const before=await page.evaluate(async()=>Array.from(new Uint8Array((await dbOp('readonly','get','d')).locked.iv)));
await page.evaluate(()=>{const e=$('purposePreset');e.value='Hanya untuk lamaran kerja';e.dispatchEvent(new Event('change',{bubbles:true}))});
assert.equal(await page.locator('#purpose').inputValue(),'Hanya untuk lamaran kerja');
assert.equal(await page.evaluate(()=>watermarkEnabled),true);
await page.evaluate(async()=>{const f=await dbOp('readonly','get','a');await storeDocument({name:'Dokumen uji',folder:f,copy:true,applyMark:true,updateId:'d',expectedRevision:activePath.revision})});
const after=await page.evaluate(async()=>{const r=await dbOp('readonly','get','d');const dec=await decryptDoc(r,'password-doc-123');return {iv:Array.from(r.locked.iv),locked:!!r.locked,plain:!!r.pages||!!r.sourcePages||!!r.editRecipe||!!r.ocr,purpose:dec.editRecipe.settings.purpose}});
assert.notDeepEqual(after.iv,before);assert.equal(after.locked,true);assert.equal(after.plain,false);assert.equal(after.purpose,'Hanya untuk lamaran kerja');
await page.evaluate(async()=>{const f=await dbOp('readonly','get','a');await storeDocument({name:'Salinan uji',folder:f,copy:true,applyMark:true})});
assert.equal(await page.evaluate(async()=>{const r=await dbOp('readonly','get',activePath.id);return !!r.locked&&!r.pages&&!r.editRecipe}),true);
await page.evaluate(()=>lockTemporaryEditor());
await page.waitForFunction(()=>activeLockSession===null&&!hasImage);
assert.deepEqual(errors,[]);
// Mock native bridge verifies JS contract; actual keystore/hardware requires a physical-device run.
await page.evaluate(()=>{let envelope='',result='';window.mockCalls=[];window.AndroidBridge={
docBiometricAvailable:()=>true,hasDocBiometric:(id,salt)=>id==='d'&&!!envelope,
beginDocBiometric:(op,id,salt,raw)=>{mockCalls.push({op,id,salt,len:raw.length});if(op==='enroll'){envelope=raw;result='ok'}else result='key:'+envelope;return true},
takeDocBiometricResult:()=>{let r=result;result='';return r},cancelDocBiometric:()=>{result=''},removeDocBiometric:()=>{envelope=''}
}});
await page.getByRole('button',{name:'Edit Dokumen uji',exact:true}).click({button:'right'});
await page.locator('#docActionsList [data-action=bioEnroll]').click();
await page.locator('#docField-password').fill('password-doc-123');
await page.locator('#docFormConfirm').click();await page.locator('#docForm').waitFor({state:'hidden'});
await page.getByRole('button',{name:'Edit Dokumen uji',exact:true}).click();
await page.getByRole('button',{name:'Buka dengan biometrik'}).click();
await page.waitForFunction(()=>activeLockSession?.id==='d');await page.locator('#docForm').waitFor({state:'hidden'});
assert.deepEqual(await page.evaluate(()=>mockCalls.map(({op,len})=>[op,len])),[['enroll',44],['unlock',0]]);
console.log('PASS native bridge mock enrollment/unlock and no password handed to bridge (real hardware not tested)');
assert.deepEqual(errors,[]);
console.log('PASS wrong password, temporary unlock, presets, encrypted update with fresh IV, encrypted copy, relock, no OCR leak');
await page.close();
}finally{await browser.close();await new Promise(r=>server.close(r))}
