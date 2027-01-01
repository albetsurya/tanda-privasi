import {chromium} from 'playwright';
import assert from 'node:assert/strict';
import {createServer} from 'node:http';
import {readFileSync} from 'node:fs';
import {join} from 'node:path';
const root=process.env.TANDA_TEST_SITE||process.cwd();
const server=createServer((req,res)=>{try{const p=new URL(req.url,'http://localhost').pathname,f=p==='/app'?'index.html':p.slice(1);res.setHeader('Content-Type',f.endsWith('.svg')?'image/svg+xml':f.endsWith('.png')?'image/png':f.endsWith('.mjs')?'application/javascript':'text/html');res.end(readFileSync(join(root,f)))}catch{res.statusCode=404;res.end()}});
await new Promise(r=>server.listen(0,'127.0.0.1',r));const browser=await chromium.launch({executablePath:process.env.CHROMIUM_PATH,args:['--no-sandbox','--disable-dev-shm-usage']});
try{for(const [width,height,theme] of [[320,568,'light'],[390,844,'dark'],[1440,900,'light']]){
 const mobile=width<=760,p=await browser.newPage({viewport:{width,height},isMobile:mobile,hasTouch:mobile,reducedMotion:'reduce',colorScheme:theme});const errors=[];p.on('pageerror',e=>errors.push(e.message));await p.goto('http://127.0.0.1:'+server.address().port+'/app');
 const fixtures=await p.evaluate(()=>[1,2].map(i=>{const c=document.createElement('canvas');c.width=900;c.height=600;const g=c.getContext('2d');g.fillStyle='#edf1f0';g.fillRect(0,0,900,600);g.fillStyle='#244';g.font='36px system-ui';g.fillText('DOKUMEN UJI '+i,80,140);return c.toDataURL().split(',')[1]}));
 await p.locator('#photos').setInputFiles(fixtures.map((v,i)=>({name:'sample-'+i+'.png',mimeType:'image/png',buffer:Buffer.from(v,'base64')})));await p.locator('#saveEditor:not(:disabled)').waitFor();
 await p.evaluate(()=>{const original=canvasBlob;canvasBlob=async(...args)=>{await new Promise(r=>setTimeout(r,550));return original(...args)}});
 const titleBefore=await p.locator('#editorFile').textContent();
 if(mobile)await p.locator('[data-dock-step="0"]').click();await p.locator('#purpose').fill('Uji salinan');
 const before=await p.locator('#preview').evaluate(c=>c.toDataURL());
 await p.locator('#saveEditor').click();await p.locator('#confirmSave:not(:disabled)').waitFor();assert.equal(await p.locator('#saveCopy').isChecked(),true);await p.locator('#saveNewFolder').fill('Folder Uji');await p.locator('#saveName').fill('Nama baru');
 await p.locator('#confirmSave').click();await p.locator('#saveWorkPanel').waitFor();assert.equal(await p.locator('#saveDialog').getAttribute('aria-labelledby'),'saveWorkTitle');assert.equal(await p.locator('.save-form').isVisible(),false);assert.equal(await p.locator('#confirmSave').isVisible(),false);const dialogBox=await p.locator('#saveDialog').boundingBox();assert.ok(Math.abs(dialogBox.y+dialogBox.height/2-height/2)<3,'progress modal centered');
 await p.waitForFunction(()=>document.querySelector('#saveStatus').textContent.includes('halaman 1 dari 2')&&document.querySelector('#saveProgress').value>=1);assert.equal(await p.locator('#saveProgress').getAttribute('max'),'10');assert.match(await p.locator('#saveProgressDetail').textContent(),/0 dari 2/);assert.equal(await p.locator('#editorFile').textContent(),titleBefore);
 if(width===390)await p.screenshot({path:'/tmp/markvacy-save-progress-dark.png'});if(width===320)await p.screenshot({path:'/tmp/markvacy-save-progress-light.png'});
 await p.waitForFunction(()=>document.querySelector('#saveStatus').textContent.includes('halaman 2 dari 2'));assert.ok(await p.locator('#saveProgress').evaluate(e=>e.value>=4&&e.value<8));
 // Android Back cancels before the transaction.
 await p.evaluate(()=>window.__tandaCloseTop());await p.locator('#confirmSave:not(:disabled)').waitFor();assert.match(await p.locator('#saveStatus').textContent(),/dibatalkan/);assert.equal(await p.evaluate(async()=> (await dbOp('readonly','getAll')).length),0);assert.equal(await p.locator('#editorFile').textContent(),titleBefore);
 await p.locator('#confirmSave').click();await p.locator('#saveWorkPanel').waitFor();await p.locator('#saveDialog').waitFor({state:'hidden'});assert.equal(await p.locator('#editorFile').textContent(),'Nama baru');assert.equal(await p.locator('#editorFolder').textContent(),'Folder Uji');assert.equal(await p.evaluate(()=>activePath.baked),false);assert.equal(await p.locator('#preview').evaluate(c=>c.toDataURL()),before);
 const records=await p.evaluate(async()=> (await dbOp('readonly','getAll')).map(r=>({name:r.name,kind:r.kind,pageCount:r.pages?.length,baked:r.baked})));assert.deepEqual(records.filter(r=>r.kind==='doc'),[{name:'Nama baru',kind:'doc',pageCount:2,baked:true}]);
 assert.ok(await p.locator('#saveEditor').isDisabled());await p.locator('#editorMore').click();await p.locator('#menuSaveNew').click();await p.locator('#confirmSave:not(:disabled)').waitFor();await p.locator('#saveUpdate').check();assert.ok(await p.locator('#confirmSave').isDisabled());assert.equal(await p.locator('#saveName').inputValue(),'Nama baru');assert.equal(await p.locator('#saveCopy').isChecked(),true);await p.locator('#cancelSave').click();assert.deepEqual(errors,[]);console.log('PASS visible per-page progress, Back cancel atomic, first marked save name/path, editable source and repeat name',width,height,theme);await p.close();
}}finally{await browser.close();await new Promise(r=>server.close(r))}
