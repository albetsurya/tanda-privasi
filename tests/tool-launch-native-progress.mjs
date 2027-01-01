import {chromium} from 'playwright';
import assert from 'node:assert/strict';
import {createServer} from 'node:http';
import {readFileSync} from 'node:fs';
import {join} from 'node:path';
const root=process.env.TANDA_TEST_SITE||process.cwd();
const server=createServer((req,res)=>{try{const p=new URL(req.url,'http://localhost').pathname,f=p==='/app'?'index.html':p.slice(1);res.setHeader('Content-Type',f.endsWith('.svg')?'image/svg+xml':f.endsWith('.png')?'image/png':f.endsWith('.mjs')?'application/javascript':'text/html');res.end(readFileSync(join(root,f)))}catch{res.statusCode=404;res.end()}});
await new Promise(r=>server.listen(0,'127.0.0.1',r));
const browser=await chromium.launch({executablePath:process.env.CHROMIUM_PATH,args:['--no-sandbox','--disable-dev-shm-usage']});
try{
 for(const theme of ['light','dark']){
  const p=await browser.newPage({viewport:{width:390,height:844},isMobile:true,hasTouch:true,colorScheme:theme});
  await p.addInitScript(()=>{
   window.AndroidBridge={getAppVersion:()=>'1.0.15'};
   window.nativeCalls=0;window.nativeReject=false;window.nativeRelease=null;window.nativeState='';
   window.__wmSendBlobWithProgress=async(file,name,progress)=>{
    window.nativeCalls++;const total=file.size;
    progress({bytes:0,total,phase:'preparing'});
    await new Promise(r=>setTimeout(r,150));
    progress({bytes:Math.floor(total/2),total,phase:'writing'});
    await new Promise(r=>setTimeout(r,200));
    progress({bytes:total,total,phase:'finalizing'});
    nativeState='awaiting-commit';
    await new Promise(r=>window.nativeRelease=r);
    if(window.nativeReject)throw Error('native-write-error');
    nativeState='committed';return {success:true,bytes:total,total};
   };
  });
  const errors=[];p.on('pageerror',e=>errors.push(e.message));
  await p.goto('http://127.0.0.1:'+server.address().port+'/app');
  await p.locator('#libraryMore').click();await p.locator('#menuSample').click();
  await p.locator('#editorTop').waitFor();await p.locator('#download').click();
  await p.waitForFunction(()=>nativeState==='awaiting-commit');
  assert.ok(await p.locator('#exportDialog').isVisible());
  assert.equal(await p.locator('#exportCancel').isDisabled(),true);
  assert.match(await p.locator('#exportStatus').textContent(),/Menyelesaikan penulisan/);
  assert.ok(await p.locator('#exportProgress').evaluate(e=>e.value<e.max));
  assert.equal(await p.evaluate(()=>window.__tandaCloseTop()),true);
  assert.ok(await p.locator('#exportDialog').isVisible());
  assert.equal(await p.getByText('Tersimpan di Downloads.',{exact:true}).count(),0);
  await p.locator('#exportDialog').screenshot({path:'/tmp/markvacy-native-progress-'+theme+'.png'});
  await p.evaluate(()=>nativeRelease());await p.locator('#exportDialog').waitFor({state:'hidden'});
  await p.locator('#actionToast').getByText('Tersimpan di Downloads.',{exact:true}).waitFor();
  assert.equal(await p.evaluate(()=>nativeCalls),1);
  await p.evaluate(()=>{nativeReject=true;nativeState=''});
  await p.locator('#download').click();await p.waitForFunction(()=>nativeState==='awaiting-commit');
  await p.evaluate(()=>nativeRelease());await p.locator('#exportDialog').waitFor({state:'hidden'});
  await p.locator('#actionToast[data-tone=error]').waitFor();
  assert.match(await p.locator('#actionToast').textContent(),/Gagal menyimpan unduhan/);
  assert.equal(await p.evaluate(()=>nativeCalls),2);
  // Direct invocation exercises common launch guard with a delayed DB read in a real saved document.
  await p.locator('#saveEditor').click();await p.locator('#saveNewFolder').fill('Uji folder');await p.locator('#saveName').fill('Uji file');
  await p.locator('#confirmSave:not(:disabled)').click();await p.locator('#saveDialog').waitFor({state:'hidden'});
  const id=await p.evaluate(async()=> (await dbOp('readonly','getAll')).find(r=>r.kind==='doc').id);
  await p.evaluate(()=>{const old=dbOp;dbOp=async(...args)=>{if(args[1]==='get')await new Promise(r=>setTimeout(r,600));return old(...args)}});
  for(const [action,dialog] of [['pages','pageToolsDialog'],['compress','compressDialog'],['ocr','ocrDialog'],['redact','redactDialog']]){
   await p.evaluate(([a,id])=>{void runDocAction(a,[id])},[action,id]);
   await p.locator('#importDialog').waitFor();
   assert.equal(await p.locator('#importProgress').evaluate(e=>e.parentElement.dataset.state),'running');
   assert.match(await p.locator('#importStatus').textContent(),/dokumen|alat/);
   await p.evaluate(([a,id])=>{void runDocAction(a,[id]);window.__tandaCloseTop()},[action,id]);
   await p.locator('#importDialog').waitFor({state:'hidden'});
   await p.locator('#'+dialog).waitFor();
   await p.evaluate(()=>window.__tandaCloseTop());await p.locator('#'+dialog).waitFor({state:'hidden'});
  }
  assert.deepEqual(errors,[]);console.log('PASS tracked write progress until actual success/failure, protected commit, tool launch guard',theme);
  await p.close();
 }
}finally{await browser.close();await new Promise(r=>server.close(r))}
