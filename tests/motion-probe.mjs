import {chromium} from 'playwright';
import {createServer} from 'node:http';
import {readFileSync} from 'node:fs';
import {join} from 'node:path';
import assert from 'node:assert/strict';
const root=process.cwd(),server=createServer((req,res)=>{try{const p=new URL(req.url,'http://localhost').pathname,f=p==='/app'?'index.html':p.slice(1);res.setHeader('Content-Type',f.endsWith('.svg')?'image/svg+xml':f.endsWith('.json')?'application/json':f.endsWith('.mjs')?'application/javascript':'text/html');res.end(readFileSync(join(root,f)))}catch{res.statusCode=404;res.end()}});
await new Promise(r=>server.listen(0,'127.0.0.1',r));
const browser=await chromium.launch({executablePath:process.env.CHROMIUM_PATH,args:['--no-sandbox','--disable-dev-shm-usage']});
try{
 for(const [w,h,theme,reduced,native] of [[390,844,'dark',false,false],[320,568,'light',true,false],[390,844,'light',false,true]]){
  const p=await browser.newPage({viewport:{width:w,height:h},isMobile:true,hasTouch:true,colorScheme:theme,reducedMotion:reduced?'reduce':'no-preference'});
  if(native)await p.addInitScript(()=>{window.AndroidBridge={getAppVersion:()=> '1.0.16'}});
  const errors=[],writes=[];p.on('pageerror',e=>errors.push(e.message));p.on('request',r=>{if(r.method()!=='GET')writes.push(r.url())});
  await p.goto('http://127.0.0.1:'+server.address().port+'/app');
  await p.locator('#libraryDialog').waitFor();await p.waitForFunction(()=>!document.querySelector('#folderNew').disabled);
  await p.evaluate(async()=>{await dbOp('readwrite','add',{kind:'folder',id:'probe-f',name:'SENSITIVE_SYNTHETIC_NAME',created:Date.now()});await listLibrary()});
  await p.locator('.folder-card').waitFor();assert.equal(await p.evaluate(()=>motionProbe),null);
  await p.locator('#libraryMore').click();await p.locator('#menuMotionProbe').click();
  await p.locator('#motionProbeStart').click();await p.waitForFunction(()=>motionProbe&&!motionProbe.controlRunning&&!document.querySelector('#motionProbeDialog').open);
  await p.locator('#folderNew').click();await p.waitForTimeout(730);await p.locator('#sourceCancel').click();await p.waitForTimeout(730);
  await p.locator('.folder-card[data-id=probe-f]').click();await p.waitForTimeout(730);await p.locator('#libraryBack').click();await p.waitForTimeout(730);
  await p.locator('#rootScan').click();await p.waitForTimeout(730);await p.locator('#closeScan').click();await p.waitForTimeout(730);
  await p.locator('#libraryMore').click();await p.locator('#menuMotionProbe').click();
  const report=await p.locator('#motionProbeReport').inputValue();
  assert.match(report,/Markvacy · Uji kelancaran/);assert.match(report,native?/Mode: APK WebView/:/Mode: Browser/);if(native)assert.match(report,/APK: 1\.0\.16/);assert.match(report,/Kontrol: diam/);assert.match(report,/Tambah: buka/);assert.match(report,/Folder: buka/);assert.match(report,/Scan: buka/);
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
