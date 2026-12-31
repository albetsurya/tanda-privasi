import { chromium } from 'playwright';
import assert from 'node:assert/strict';
import { createServer } from 'node:http';
import { readFileSync } from 'node:fs';
import { join } from 'node:path';
const root=process.env.TANDA_TEST_SITE||process.cwd();
const server=createServer((req,res)=>{const path=new URL(req.url,'http://localhost').pathname;try{const f=path==='/app'?'index.html':path.slice(1);res.setHeader('Content-Type',f.endsWith('.svg')?'image/svg+xml':f.endsWith('.png')?'image/png':f.endsWith('.mjs')?'application/javascript':'text/html');res.end(readFileSync(join(root,f)))}catch{res.statusCode=404;res.end()}});
await new Promise(r=>server.listen(0,'127.0.0.1',r));const url='http://127.0.0.1:'+server.address().port;
const browser=await chromium.launch({executablePath:process.env.CHROMIUM_PATH,args:['--no-sandbox','--disable-dev-shm-usage']});
try{for(const [width,height] of [[320,568],[390,844],[1440,900]]){
 const page=await browser.newPage({viewport:{width,height},isMobile:width<760,hasTouch:width<760,acceptDownloads:true,reducedMotion:'reduce'});
 const errors=[],posts=[];page.on('pageerror',e=>errors.push(e.message));page.on('request',r=>{if(r.method()!=='GET')posts.push(r.url())});page.on('dialog',d=>d.accept());await page.goto(url+'/app');
 const fixture=await page.evaluate(()=>{const c=document.createElement('canvas');c.width=960;c.height=720;const x=c.getContext('2d');x.fillStyle='#726c59';x.fillRect(0,0,960,720);x.fillStyle='#f1e8d5';x.beginPath();x.moveTo(85,50);x.lineTo(870,90);x.lineTo(880,670);x.lineTo(110,640);x.closePath();x.fill();x.fillStyle='#24332f';x.font='bold 48px sans-serif';x.fillText('SYNTHETIC TEST',180,200);for(let i=0;i<6;i++)x.fillRect(180,260+i*50,500,10);return c.toDataURL('image/png').split(',')[1]});
 const image={name:'synthetic.png',mimeType:'image/png',buffer:Buffer.from(fixture,'base64')};
 await page.locator('#emptyChoose').click();await page.locator('#sourceScan').click();await page.locator('#scanGallery').setInputFiles(image);await page.locator('#scanTransform').waitFor();
 const box=await page.locator('#scanCanvas').boundingBox();assert.ok(box.width>90&&box.height>90,JSON.stringify(box));await page.locator('[data-corner="0"]').focus();await page.keyboard.press('ArrowRight');
 if(width===390)await page.screenshot({path:'/tmp/privio-crop.png'});
 await page.locator('#scanTransform').click();await page.locator('[data-scan-filter="bw"]').click();
 const bw=await page.locator('#scanCanvas').evaluate(c=>{const d=c.getContext('2d').getImageData(0,0,c.width,c.height).data;return Array.from({length:50},(_,i)=>d[i*4]).every(x=>x===0||x===255)});assert.ok(bw);
 if(width===390)await page.screenshot({path:'/tmp/privio-filter.png'});
 await page.locator('#scanAdd').click();await page.locator('#scanIntro').waitFor();await page.waitForFunction(()=>!document.querySelector('#chooseScan').disabled);await page.locator('#scanGallery').setInputFiles(image);await page.locator('#scanTransform').click();await page.locator('#scanAdd').click();await page.locator('#scanIntro').waitFor();await page.locator('#scanFinish').click();await page.waitForFunction(()=>document.body.dataset.workspace==='editor'&&!document.querySelector('#scanDialog').open);assert.equal(await page.locator('#withWatermark').isChecked(),false);
 await page.locator('#myDocs').click();await page.locator('#emptyFolderNew').click();await page.locator('#folderName').fill('Identitas');await page.locator('#createFolder').click();await page.locator('#libName').fill('KTP contoh');await page.locator('#saveLocal').click();await page.locator('#savedList').getByText('KTP contoh',{exact:true}).waitFor();
 await page.locator('#folderBack').click();await page.getByRole('button',{name:'Identitas 1 dokumen'}).waitFor();await page.locator('#folderNew').click();await page.locator('#folderName').fill('Pekerjaan');await page.locator('#createFolder').click();await page.locator('#folderBack').click();await page.getByRole('button',{name:'Pekerjaan 0 dokumen'}).waitFor();if(width===390)await page.screenshot({path:'/tmp/privio-folders.png'});
 await page.reload();await page.locator('#libraryDialog').waitFor();await page.getByRole('button',{name:'Identitas 1 dokumen'}).click();await page.locator('#savedList').getByText('KTP contoh',{exact:true}).click();await page.waitForFunction(()=>document.body.dataset.workspace==='editor'&&!document.querySelector('#libraryDialog').open);assert.equal(await page.locator('#purpose').inputValue(),'');assert.ok(await page.locator('#download').isDisabled());
 if(width<760)await page.locator('[data-dock-step="0"]').click();await page.locator('#purpose').fill('Lamaran kerja');const first=await page.locator('#preview').evaluate(c=>c.toDataURL());await page.locator('#purpose').fill('Verifikasi bank');assert.notEqual(await page.locator('#preview').evaluate(c=>c.toDataURL()),first);
 let dl=page.waitForEvent('download');await page.locator('#download').click();assert.match((await dl).suggestedFilename(),/\.pdf$/);
 await page.locator('#myDocs').click();await page.getByRole('button',{name:'Identitas 1 dokumen'}).click();await page.getByRole('button',{name:'Hapus',exact:true}).click();await page.locator('#libraryEmpty').waitFor();assert.deepEqual(posts,[]);assert.deepEqual(errors,[]);console.log('PASS scanner crop, binary filter, 2 pages, local save, reload, new variants, PDF, delete, no network write', width,height);await page.close();
}}finally{await browser.close();await new Promise(r=>server.close(r))}
