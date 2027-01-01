import {chromium} from 'playwright';
import {createServer} from 'node:http';
import {readFileSync} from 'node:fs';
import {join} from 'node:path';
import assert from 'node:assert/strict';
const root=process.cwd(),server=createServer((req,res)=>{try{const p=new URL(req.url,'http://localhost').pathname,f=p==='/app'?'index.html':p.slice(1);res.setHeader('Content-Type',f.endsWith('.svg')?'image/svg+xml':f.endsWith('.json')?'application/json':f.endsWith('.mjs')?'application/javascript':'text/html');res.end(readFileSync(join(root,f)))}catch{res.statusCode=404;res.end()}});
await new Promise(r=>server.listen(0,'127.0.0.1',r));const browser=await chromium.launch({executablePath:process.env.CHROMIUM_PATH,args:['--no-sandbox','--disable-dev-shm-usage']});
try{
 for(const [theme,reduced] of [['dark',false],['light',true]]){
  const p=await browser.newPage({viewport:{width:411,height:857},deviceScaleFactor:2.625,isMobile:true,hasTouch:true,colorScheme:theme,reducedMotion:reduced?'reduce':'no-preference'});
  const errors=[],writes=[];p.on('pageerror',e=>errors.push(e.message));p.on('request',r=>{if(r.method()!=='GET')writes.push(r.url())});
  await p.addInitScript(()=>{window.__menu=null;window.__mode='native';window.AndroidBridge={
   getAppVersion:()=> '1.0.18',showNativeContextMenu:raw=>{const r=JSON.parse(raw);window.__menu=r;if(window.__mode==='false')return false;setTimeout(()=>window.markvacyNativeMenuResult(r.token,window.__mode==='fallback'?'__fallback':'__shown'),0);return true},
   dismissNativeContextMenu:token=>window.markvacyNativeMenuResult(token,'')
  }});
  await p.goto('http://127.0.0.1:'+server.address().port+'/app');await p.locator('#libraryDialog').waitFor();await p.evaluate(async()=>{await dbOp('readwrite','add',{kind:'folder',id:'native-test',name:'PRIVATE_TEST_FOLDER',created:Date.now()});await listLibrary()});await p.locator('.folder-card').waitFor();
  const open=async id=>{await p.locator(id).click();await p.waitForFunction(()=>nativeMenuRequest?.shown);return p.evaluate(()=>window.__menu)};
  const send=async(id,token)=>p.evaluate(({id,token})=>window.markvacyNativeMenuResult(token??window.__menu.token,id),{id,token});
  let m=await open('#libraryMore');assert.equal(m.kind,'library');assert.equal(m.dark,theme==='dark');assert.equal(m.reduced,reduced);assert.equal(m.width,411);assert.equal(m.height,857);assert.ok(m.rows.find(r=>r.id==='menuSelect'&&r.label==='Pilih folder'));assert.ok(m.rows.find(r=>r.id==='menuMotionProbe'));assert.ok(!m.rows.some(r=>['menuLanding','menuEditorLanding','menuSort'].includes(r.id)));assert.ok(!JSON.stringify(m).includes('PRIVATE_TEST_FOLDER'));assert.equal(await p.locator('#libraryMenu').evaluate(d=>d.open),false);
  await send('menuSelect',m.token+100);assert.equal(await p.locator('#libraryMore').getAttribute('aria-expanded'),'true');await send('');assert.equal(await p.locator('#libraryMore').getAttribute('aria-expanded'),'false');
  await open('#libraryMore');await send('menuSelect');await p.locator('#selectCancel').waitFor();await p.locator('#selectCancel').click();
  await open('#libraryMore');await send('menuTheme');await p.locator('#themeDialog').waitFor();await p.locator('#closeTheme').click();await p.locator('#themeDialog').waitFor({state:'hidden'});
  await open('#libraryMore');await send('menuBackupImport');await p.locator('#appConfirm').waitFor();assert.match(await p.locator('#confirmAction').textContent(),/Pilih berkas/);await p.locator('#confirmCancel').click();await p.locator('#appConfirm').waitFor({state:'hidden'});
  await open('#libraryMore');await send('menuLayout');await p.locator('#docForm').waitFor();await p.locator('#docFormCancel').click();await p.locator('#docForm').waitFor({state:'hidden'});
  // Bridge can reject or fail after dispatch. Fall back to the tested inline UI.
  await p.evaluate(()=>window.__mode='false');await p.locator('#libraryMore').click();await p.locator('#libraryMenu').waitFor();assert.equal(await p.locator('#libraryMenu').evaluate(d=>d.matches(':modal')),false);await p.evaluate(()=>window.__tandaCloseTop());await p.locator('#libraryMenu').waitFor({state:'hidden'});
  await p.evaluate(()=>window.__mode='fallback');await p.locator('#libraryMore').click();await p.locator('#libraryMenu').waitFor();await p.evaluate(()=>window.__tandaCloseTop());await p.locator('#libraryMenu').waitFor({state:'hidden'});
  await p.evaluate(()=>window.__mode='native');await open('#libraryMore');await send('menuSample');await p.locator('#editorTop').waitFor();await p.locator('#libraryDialog').waitFor({state:'hidden'});
  m=await open('#editorMore');assert.equal(m.kind,'editor');assert.ok(m.rows.some(r=>r.id==='menuCrop'));assert.ok(m.rows.some(r=>r.id==='menuEditorMotionProbe'));await send('menuCrop');await p.locator('#cropDialog').waitFor();await p.locator('#cropCancel').click();await p.locator('#cropDialog').waitFor({state:'hidden'});
  await open('#editorMore');await send('menuEditorMotionProbe');await p.locator('#motionProbeDialog').waitFor();await p.locator('#motionProbeClose').click();await p.locator('#motionProbeDialog').waitFor({state:'hidden'});
  assert.deepEqual(errors,[]);assert.deepEqual(writes,[]);assert.equal(await p.evaluate(()=>nativeMenuRequest),null);console.log('PASS native menu bridge request, privacy, action, stale token, escape dismissal, fallback, editor and backup confirmation',theme,reduced);await p.close();
 }
}finally{await browser.close();await new Promise(r=>server.close(r))}
