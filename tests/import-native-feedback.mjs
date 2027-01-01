import {chromium} from 'playwright';
import assert from 'node:assert/strict';
import {createServer} from 'node:http';
import {readFileSync} from 'node:fs';
import {join} from 'node:path';
const root=process.env.TANDA_TEST_SITE||process.cwd();
const server=createServer((req,res)=>{try{const p=new URL(req.url,'http://localhost').pathname,f=p==='/app'?'index.html':p.slice(1);res.setHeader('Content-Type',f.endsWith('.svg')?'image/svg+xml':f.endsWith('.png')?'image/png':f.endsWith('.mjs')?'application/javascript':'text/html');res.end(readFileSync(join(root,f)))}catch{res.statusCode=404;res.end()}});
await new Promise(r=>server.listen(0,'127.0.0.1',r));const browser=await chromium.launch({executablePath:process.env.CHROMIUM_PATH,args:['--no-sandbox','--disable-dev-shm-usage']});
try{for(const native of [false,true]){
 const p=await browser.newPage({viewport:{width:390,height:844},isMobile:true,hasTouch:true,colorScheme:native?'dark':'light',acceptDownloads:true});
 if(native)await p.addInitScript(()=>{window.AndroidBridge={getAppVersion:()=>'1.0.14'}});
 const errors=[];p.on('pageerror',e=>errors.push(e.message));await p.goto('http://127.0.0.1:'+server.address().port+'/app');await p.locator('#libraryDialog').waitFor();
 const fixture=await p.evaluate(()=>{const c=document.createElement('canvas');c.width=1600;c.height=1200;const x=c.getContext('2d');x.fillStyle='#eee';x.fillRect(0,0,c.width,c.height);x.fillStyle='#000';x.fillText('Synthetic document',50,60);return c.toDataURL('image/png').split(',')[1]});
 const f={name:'synthetic.png',mimeType:'image/png',buffer:Buffer.from(fixture,'base64')};
 await p.evaluate(()=>{let count=0;const original=decodePhoto;decodePhoto=async(...args)=>{count++;window.testDecodeCount=count;await new Promise(r=>setTimeout(r,700));return original(...args)}});
 if(native){await p.locator('#emptyFolderNew').click();const chooser=p.waitForEvent('filechooser');await p.locator('#sourcePhotos').click();await chooser;assert.equal(await p.evaluate(()=>markvacyNativePickerReturned()),true);await p.locator('#importDialog').waitFor();assert.match(await p.locator('#importStatus').textContent(),/Menyiapkan file/)}
 await p.locator('#photos').setInputFiles([f,{...f,name:'second.png'}]);await p.locator('#importDialog').waitFor();await p.waitForFunction(()=>document.querySelector('#importStatus').textContent.includes('Membaca foto 1 dari 2'));
 assert.equal(await p.locator('#importProgress').getAttribute('max'),'3');assert.equal(await p.locator('#importProgress').evaluate(e=>e.parentElement.dataset.state),'running');
 await p.locator('#importDialog').screenshot({path:'/tmp/markvacy-import-'+native+'.png'});await p.mouse.click(10,100);assert.ok(await p.locator('#importDialog').isVisible(),'active import is not accidentally dismissed');
 await p.locator('#importDialog').waitFor({state:'hidden'});assert.equal(await p.evaluate(()=>testDecodeCount),2,'first photo decoded once');assert.match(await p.locator('#status').textContent(),/2 foto siap/);
 if(native){await p.evaluate(()=>{document.querySelector('#download').addEventListener('click',()=>{}, {once:true});const old=downloadBlob;downloadBlob=(...args)=>{setTimeout(()=>markvacyNativeDownloadResult({success:true,name:'synthetic.png',error:null}),100)}})}
 const dl=native?null:p.waitForEvent('download');await p.locator('#download').click();if(dl)await dl;await p.locator('#download:not(:disabled)').waitFor();await p.locator('#actionToast').getByText(native?'Tersimpan di Downloads.':'File siap diunduh.',{exact:true}).waitFor();if(native){assert.equal(await p.getByText('File siap diunduh.',{exact:true}).count(),0)}
 await p.locator('#photos').setInputFiles({name:'bad.png',mimeType:'image/png',buffer:Buffer.from('bad image')});await p.locator('#importDialog').waitFor({state:'hidden'});await p.locator('#actionToast[data-tone=error]').waitFor();assert.match(await p.locator('#status').textContent(),/tidak dapat dibaca/);assert.deepEqual(errors,[]);console.log('PASS immediate import activity, actual photo count, single decode, private errors and '+(native?'native':'web')+' download feedback');await p.close();
}}finally{await browser.close();await new Promise(r=>server.close(r))}
