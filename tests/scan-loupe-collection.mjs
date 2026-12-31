import { chromium } from 'playwright';
import assert from 'node:assert/strict';
import { createServer } from 'node:http';
import { readFileSync } from 'node:fs';
import { join } from 'node:path';
const root=process.env.TANDA_TEST_SITE||process.cwd();
const server=createServer((req,res)=>{try{const p=new URL(req.url,'http://localhost').pathname,f=p==='/app'?'index.html':p.slice(1);res.setHeader('Content-Type',f.endsWith('.svg')?'image/svg+xml':f.endsWith('.png')?'image/png':f.endsWith('.mjs')?'application/javascript':'text/html');res.end(readFileSync(join(root,f)))}catch{res.statusCode=404;res.end()}});
await new Promise(r=>server.listen(0,'127.0.0.1',r));const url='http://127.0.0.1:'+server.address().port;
const browser=await chromium.launch({executablePath:process.env.CHROMIUM_PATH,args:['--no-sandbox','--disable-dev-shm-usage']});
try{for(const [width,height,theme] of [[320,568,'light'],[390,844,'dark'],[1440,900,'light']]){
 const p=await browser.newPage({viewport:{width,height},isMobile:width<760,hasTouch:width<760,reducedMotion:'reduce'});
 const errors=[],external=[];p.on('pageerror',e=>errors.push(e.message));p.on('request',r=>{if(!r.url().startsWith(url)&&!r.url().startsWith('data:')&&!r.url().startsWith('blob:'))external.push(r.url())});
 await p.goto(url+'/app');await p.evaluate(t=>{applyTheme(t,{save:true})},theme);
 const fixture=await p.evaluate(()=>{const c=document.createElement('canvas');c.width=1000;c.height=640;const x=c.getContext('2d');x.fillStyle='#222';x.fillRect(0,0,1000,640);x.fillStyle='#eeddbb';x.fillRect(100,80,800,480);x.fillStyle='#123456';x.fillRect(100,80,20,20);x.font='40px sans-serif';x.fillText('TEST DOCUMENT',200,200);return c.toDataURL('image/png').split(',')[1]});
 const image={name:'synthetic.png',mimeType:'image/png',buffer:Buffer.from(fixture,'base64')};
 await p.locator('#folderNew').click();await p.locator('#sourceScan').click();await p.locator('#scanGallery').setInputFiles(image);await p.locator('#scanTransform').waitFor();
 const corner=p.locator('[data-corner="0"]');const b=await corner.boundingBox(),r=await p.locator('#scanWrap').boundingBox();await p.mouse.move(b.x+b.width/2,b.y+b.height/2);await p.mouse.down();
 await p.locator('#scanLoupe').waitFor();const initial=await p.locator('#scanLoupeCanvas').evaluate(c=>c.toDataURL());await p.mouse.move(r.x+r.width*.1,r.y+r.height*.125,{steps:7});assert.notEqual(await p.locator('#scanLoupeCanvas').evaluate(c=>c.toDataURL()),initial);
 const lens=await p.locator('#scanLoupe').boundingBox();assert.ok(lens.width>=100&&lens.x>=0&&lens.x+lens.width<=width+1);if(width===390)await p.screenshot({path:'/tmp/markvacy-loupe.png'});
 await p.mouse.up();await p.locator('#scanLoupe').waitFor({state:'hidden'});await p.locator('#scanTransform').click();await p.locator('#scanAdd').waitFor();
 assert.equal(await p.locator('#cropOverlay').isVisible(),false);assert.equal(await p.locator('#cropOverlay').evaluate(e=>getComputedStyle(e).display),'none');assert.equal(await p.locator('.crop-point:visible').count(),0);if(width===390)await p.screenshot({path:'/tmp/markvacy-clean-scan.png'});
 await p.locator('#scanBack').click();assert.equal(await p.locator('#cropOverlay').isVisible(),true);await p.locator('#scanTransform').click();await p.locator('[data-scan-filter="gray"]').click();await p.waitForFunction(()=>!scanBusy);assert.equal(await p.locator('#cropOverlay').isVisible(),false);
 await p.locator('#closeScan').click();await p.locator('#confirmAction').click();await p.locator('#scanDialog').waitFor({state:'hidden'});
 // Seed ONLY artificial local fixtures, with legacy records that have no thumbnail field.
 await p.evaluate(async b64=>{const blob=new Blob([Uint8Array.from(atob(b64),c=>c.charCodeAt(0))],{type:'image/png'});for(let n=0;n<=4;n++){const id='folder-'+n;await dbOp('readwrite','add',{id,kind:'folder',name:'Folder '+n,created:Date.now()});for(let i=0;i<n;i++)await dbOp('readwrite','add',{id:id+'-'+i,kind:'doc',folder:id,name:'Dokumen '+i,created:Date.now()+i,pages:[blob],size:blob.size,baked:false})}},fixture);
 await p.reload();await p.locator('#libraryDialog').waitFor();await p.getByRole('button',{name:'Folder 4 4 dokumen'}).waitFor();
 for(let n=0;n<=4;n++){const card=p.getByRole('button',{name:'Folder '+n+' '+n+' dokumen'});assert.equal(await card.locator('.folder-paper').count(),Math.min(3,n))}
 const layout=await p.locator(".folder-card").evaluateAll(cards=>cards.map(c=>({rect:c.getBoundingClientRect().toJSON(),name:c.querySelector("strong").getBoundingClientRect().toJSON()})));for(let i=0;i<layout.length;i++){assert.ok(layout[i].name.height>0);if(width<760&&i>0)assert.ok(layout[i].rect.top>=layout[i-1].rect.bottom-1,"folder rows overlap")}
 if(width===390)await p.screenshot({path:'/tmp/markvacy-folder-counts.png'});
 await p.getByRole('button',{name:'Folder 4 4 dokumen'}).click();await p.locator('.lib-icon[data-ready="true"]').first().waitFor();assert.ok(await p.locator('.lib-icon[data-ready="true"] img').first().evaluate(i=>i.naturalWidth>0&&i.src.startsWith('data:image/jpeg')));
 if(width===390)await p.screenshot({path:'/tmp/markvacy-thumbnails.png'});
 await p.locator('.lib-name').first().click({button:'right'});await p.locator('#docActionsList [data-action=delete]').click();await p.locator('#confirmAction').click();await p.waitForFunction(()=>document.querySelectorAll('.saved-item').length===3);await p.locator('#folderBack').click();const card=p.getByRole('button',{name:'Folder 4 3 dokumen'});await card.waitFor();assert.equal(await card.locator('.folder-paper').count(),3);
 assert.deepEqual(errors,[]);assert.deepEqual(external,[]);console.log('PASS loupe drag, clean crop, folder counts 0–4, legacy local preview, deletion',width,height,theme);await p.close();
}}finally{await browser.close();await new Promise(r=>server.close(r))}
