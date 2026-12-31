import {chromium} from 'playwright';
import assert from 'node:assert/strict';
import {createServer} from 'node:http';
import {readFileSync,mkdirSync} from 'node:fs';
import {join} from 'node:path';
const root=process.env.TANDA_TEST_SITE||process.cwd();
const server=createServer((req,res)=>{try{const p=new URL(req.url,'http://localhost').pathname,f=p==='/'?'landing.html':p==='/app'?'index.html':p.slice(1);res.setHeader('Content-Type',f.endsWith('.json')?'application/json':f.endsWith('.svg')?'image/svg+xml':f.endsWith('.png')?'image/png':f.endsWith('.mjs')?'application/javascript':'text/html');res.end(readFileSync(join(root,f)))}catch{res.statusCode=404;res.end()}});
await new Promise(r=>server.listen(0,'127.0.0.1',r));const browser=await chromium.launch({executablePath:process.env.CHROMIUM_PATH,args:['--no-sandbox','--disable-dev-shm-usage']});
const dir=process.env.TANDA_QA_SCREENSHOTS;if(dir)mkdirSync(dir,{recursive:true});
try{for(const [w,h,dark,native] of [[320,568,false,true],[390,844,false,false],[430,932,true,true],[1440,900,true,false]]){
 const p=await browser.newPage({viewport:{width:w,height:h},isMobile:w<761,hasTouch:w<761,colorScheme:dark?'dark':'light',reducedMotion:'reduce',acceptDownloads:true});const errors=[],dialogs=[];p.on('pageerror',e=>errors.push(e.message));p.on('dialog',d=>{dialogs.push(d.message());d.dismiss()});await p.addInitScript(native=>{if(native)window.AndroidBridge={};window.confirm=()=>{throw Error('Native confirm invoked')};window.alert=()=>{throw Error('Native alert invoked')}},native);await p.goto('http://127.0.0.1:'+server.address().port+'/app');
 const fixture=await p.evaluate(()=>{const c=document.createElement('canvas');c.width=960;c.height=600;const ctx=c.getContext('2d');ctx.fillStyle='#9ca';ctx.fillRect(0,0,960,600);ctx.fillStyle='#fff';ctx.fillRect(100,80,760,440);ctx.fillStyle='#233';ctx.font='bold 40px sans-serif';ctx.fillText('SYNTHETIC DOCUMENT',180,310);return c.toDataURL().split(',')[1]});
 const image={name:'synthetic.png',mimeType:'image/png',buffer:Buffer.from(fixture,'base64')};
 const q=p.locator('#appConfirm'),ask=async title=>{await q.waitFor();assert.equal(await p.locator('#confirmTitle').textContent(),title);const pos=await q.boundingBox();assert.ok(Math.abs(pos.y+pos.height/2-h/2)<3&&pos.x>=0&&pos.x+pos.width<=w+1);assert.equal(await p.locator('#confirmCancel').evaluate(e=>document.activeElement===e),true)};
 const cancel=async()=>{await p.locator('#confirmCancel').click();await q.waitFor({state:'hidden'})};
 const yes=async()=>{await p.locator('#confirmAction').click();await q.waitFor({state:'hidden'})};
 await p.locator('#folderNew').click();await p.locator('#sourceScan').click();await p.locator('#scanGallery').setInputFiles(image);await p.locator('#scanTransform').waitFor();
 assert.equal(await p.evaluate(()=>window.__tandaCloseTop()),true);await ask('Buang scan?');if(dir)await p.screenshot({path:join(dir,w+'-scan-confirm.png')});
 assert.equal(await p.evaluate(()=>window.__tandaCloseTop()),true);await q.waitFor({state:'hidden'});assert.equal(await p.locator('#scanDialog').evaluate(e=>e.open),true);assert.equal(await p.locator('#scanTitle').textContent(),'Atur sudut');
 await p.locator('#closeScan').click();await ask('Buang scan?');await cancel();assert.equal(await p.locator('#scanDialog').evaluate(e=>e.open),true);
 await p.locator('#closeScan').click();await ask('Buang scan?');await yes();await p.locator('#scanDialog').waitFor({state:'hidden'});assert.ok(await p.locator('#libraryDialog').isVisible());
 await p.locator('#file').setInputFiles(image);await p.locator('#editorTop').waitFor();await p.locator('#editorBack').click();await ask('Buang perubahan?');await cancel();assert.ok(await p.locator('#editorTop').isVisible());
 // Confirm original export doesn't lose current watermark state.
 if(w<761)await p.locator('[data-dock-step="2"]').click();else await p.locator('#tab-result').click();
 await p.locator('#downloadOriginal').click();await ask('Ekspor tanpa watermark?');await cancel();assert.equal(await p.evaluate(()=>watermarkEnabled),true);
 const dl=p.waitForEvent('download');await p.locator('#downloadOriginal').click();await ask('Ekspor tanpa watermark?');await yes();assert.match((await dl).suggestedFilename(),/tanpa-watermark/);
 // Store source and verify delete cancellation then acceptance.
 await p.locator('#saveEditor').click();await p.locator('#confirmSave:not(:disabled)').waitFor();await p.locator('#saveName').fill('Dokumen uji');await p.locator('#saveNewFolder').fill('Folder uji');await p.locator('#confirmSave').click();await p.locator('#saveDialog').waitFor({state:'hidden'});
 await p.locator('#editorBack').click();await p.locator('#libraryDialog[data-level=folder]').waitFor();await p.getByRole('button',{name:'Edit Dokumen uji',exact:true}).click({button:'right'});await p.locator('#docActionsList [data-action=delete]').click();await ask('Hapus dokumen?');await cancel();await p.locator('#savedList').getByText('Dokumen uji',{exact:true}).waitFor();await p.getByRole('button',{name:'Edit Dokumen uji',exact:true}).click({button:'right'});await p.locator('#docActionsList [data-action=delete]').click();await ask('Hapus dokumen?');await yes();await p.locator('#libraryEmpty').waitFor();
 await p.locator('#libraryMore').click();await p.locator('#menuTrash').click();await p.getByRole('button',{name:'Edit Dokumen uji',exact:true}).click();await p.locator('#docActionsList [data-action=permanent]').click();await ask('Hapus permanen?');await yes();await p.locator('#libraryEmpty').waitFor();await p.locator('#libraryBack').click();await p.getByRole('button',{name:'Folder uji 0 dokumen'}).click();
 await p.locator('#libraryMore').click();await p.locator('#menuDeleteFolder').click();await ask('Hapus folder kosong?');await cancel();assert.equal(await p.locator('#libraryDialog').getAttribute('data-level'),'folder');
 if(await p.locator('#libraryMenu').isVisible())await p.locator('#libraryMenu').evaluate(e=>e.close());await p.locator('#libraryMore').click();await p.locator('#menuDeleteFolder').click();await ask('Hapus folder kosong?');await yes();await p.locator('#libraryDialog[data-level=root]').waitFor();
 assert.deepEqual(dialogs,[]);assert.deepEqual(errors,[]);console.log('PASS themed scan Back/cancel, editor discard, export warning, document/folder delete, native dialogs absent',w,h,dark,native);await p.close();
}}finally{await browser.close();await new Promise(r=>server.close(r))}
