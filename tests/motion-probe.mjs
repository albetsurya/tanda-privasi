import {chromium} from 'playwright';
import {createServer} from 'node:http';
import {readFileSync} from 'node:fs';
import {join} from 'node:path';
import assert from 'node:assert/strict';
const root=process.cwd(),server=createServer((req,res)=>{try{const p=new URL(req.url,'http://localhost').pathname,f=p==='/app'?'index.html':p.slice(1);res.setHeader('Content-Type',f.endsWith('.svg')?'image/svg+xml':f.endsWith('.json')?'application/json':f.endsWith('.mjs')?'application/javascript':'text/html');res.end(readFileSync(join(root,f)))}catch{res.statusCode=404;res.end()}});
await new Promise(r=>server.listen(0,'127.0.0.1',r));
const browser=await chromium.launch({executablePath:process.env.CHROMIUM_PATH,args:['--no-sandbox','--disable-dev-shm-usage']});
try{
 for(const [w,h,theme,reduced,native,nativeV17] of [[390,844,'dark',false,false],[320,568,'light',true,false],[390,844,'light',false,true],[411,857,'dark',false,true,true]]){
  const p=await browser.newPage({viewport:{width:w,height:h},isMobile:true,hasTouch:true,colorScheme:theme,reducedMotion:reduced?'reduce':'no-preference'});
  if(native)await p.addInitScript(v17=>{
   window.AndroidBridge={getAppVersion:()=>v17?'1.0.17':'1.0.16'};
   if(v17){
    window.__nativeProbeCalls=[];
    Object.assign(window.AndroidBridge,{
     startNativeFrameProbe:()=>window.__nativeProbeCalls.push('start'),
     markNativeFrameProbe:group=>window.__nativeProbeCalls.push(group),
     finishNativeFrameProbe:()=>{window.__nativeProbeCalls.push('finish');return 'Native Android Window (durasi frame, bukan FPS layar)\nStatus: test | HW acceleration: ya | Refresh layar: 120.0Hz\nPopover: n=12 | total p95/max 8.2/12.0'}
    });
   }
  },!!nativeV17);
  const errors=[],writes=[];p.on('pageerror',e=>errors.push(e.message));p.on('request',r=>{if(r.method()!=='GET')writes.push(r.url())});
  await p.goto('http://127.0.0.1:'+server.address().port+'/app');
  await p.locator('#libraryDialog').waitFor();await p.waitForFunction(()=>!document.querySelector('#folderNew').disabled);
  await p.evaluate(async()=>{await dbOp('readwrite','add',{kind:'folder',id:'probe-f',name:'SENSITIVE_SYNTHETIC_NAME',created:Date.now()});await listLibrary()});
  await p.locator('.folder-card').waitFor();assert.equal(await p.evaluate(()=>motionProbe),null);if(nativeV17)assert.deepEqual(await p.evaluate(()=>window.__nativeProbeCalls),[]);
  await p.locator('#libraryMore').click();await p.locator('#menuMotionProbe').click();
  await p.locator('#motionProbeStart').click();await p.waitForFunction(()=>motionProbe&&!motionProbe.controlRunning&&!document.querySelector('#motionProbeDialog').open);
  await p.locator('#folderNew').click();await p.waitForTimeout(730);await p.locator('#sourceCancel').click();await p.waitForTimeout(730);
  await p.locator('.folder-card[data-id=probe-f]').click();await p.waitForTimeout(730);await p.locator('#libraryBack').click();await p.waitForTimeout(730);
  await p.locator('#rootScan').click();await p.waitForTimeout(730);await p.locator('#closeScan').click();await p.waitForTimeout(730);
  await p.locator('#libraryMore').click();await p.locator('#menuMotionProbe').click();
  const report=await p.locator('#motionProbeReport').inputValue();
  assert.match(report,/Markvacy · Uji kelancaran/);assert.match(report,native?/Mode: APK WebView/:/Mode: Browser/);if(native)assert.match(report,nativeV17?/APK: 1\.0\.17/:/APK: 1\.0\.16/);assert.match(report,/Kontrol: diam/);assert.match(report,/Tambah: buka/);assert.match(report,/Folder: buka/);assert.match(report,/Scan: (buka|tampil|tahap)/);
  if(nativeV17){
   assert.match(report,/Native Android Window \(durasi frame, bukan FPS layar\)/);
   const calls=await p.evaluate(()=>window.__nativeProbeCalls);assert.equal(calls[0],'start');assert.equal(calls.at(-1),'finish');assert.equal(calls.filter(x=>x==='start').length,1);assert.equal(calls.filter(x=>x==='finish').length,1);
   for(const group of [0,1,2,3,4,5,6,7])assert.ok(calls.includes(group),'Native sample group '+group);
   assert.ok(calls.slice(1,-1).every(x=>Number.isInteger(x)&&x>=0&&x<9),'only fixed categories cross bridge');
  }else assert.ok(!report.includes('Native Android Window'));
  if(!reduced){assert.match(report,/Kontrol: transform/);assert.match(report,/Kontrol: translate\/scale/)}
  assert.ok(!report.includes('SENSITIVE_SYNTHETIC_NAME')&&!report.includes('probe-f'));assert.equal(await p.evaluate(()=>motionProbe),null);assert.equal(await p.evaluate(()=>motionProbeSample),null);
  assert.ok(await p.locator('#motionProbeCopy').isVisible());await p.locator('#motionProbeCopy').click();await p.waitForFunction(()=>/disalin|dipilih/.test(document.querySelector('#motionProbeStatus').textContent));
  if(w===390)await p.screenshot({path:'/tmp/markvacy-motion-probe.png'});
  await p.locator('#motionProbeClose').click();await p.locator('#motionProbeDialog').waitFor({state:'hidden'});
  assert.deepEqual(errors,[]);assert.deepEqual(writes,[]);assert.ok(await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));
  console.log('PASS opt-in controls/action measurement, privacy, copy, dismiss',w,theme,reduced,report.split('\n').length);
  await p.close();
 }
}finally{await browser.close();await new Promise(r=>server.close(r))}
