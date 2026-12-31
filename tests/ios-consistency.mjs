import { chromium } from 'playwright';
import assert from 'node:assert/strict';
import { createServer } from 'node:http';
import { readFileSync, mkdirSync } from 'node:fs';
import { join } from 'node:path';
const root=process.env.TANDA_TEST_SITE||process.cwd();
const server=createServer((req,res)=>{try{const p=new URL(req.url,'http://localhost').pathname,f=p==='/app'?'index.html':p.slice(1);res.setHeader('Content-Type',f.endsWith('.svg')?'image/svg+xml':f.endsWith('.png')?'image/png':f.endsWith('.mjs')?'application/javascript':'text/html');res.end(readFileSync(join(root,f)))}catch{res.statusCode=404;res.end()}});
await new Promise(r=>server.listen(0,'127.0.0.1',r));
const browser=await chromium.launch({executablePath:process.env.CHROMIUM_PATH,args:['--no-sandbox','--disable-dev-shm-usage']});
const out=process.env.TANDA_QA_SCREENSHOTS;
if(out)mkdirSync(out,{recursive:true});
try{for(const [w,h,dark] of [[320,568,false],[390,844,false],[430,932,true],[1440,900,false]]){
 const mobile=w<761;
 const page=await browser.newPage({viewport:{width:w,height:h},isMobile:mobile,hasTouch:mobile,colorScheme:dark?'dark':'light',reducedMotion:'reduce'});
 page.on('dialog',d=>d.accept());const errors=[],network=[];page.on('pageerror',e=>errors.push(e.message));page.on('request',r=>{if(r.method()!=='GET')network.push(r.url())});
 const shot=async name=>{if(out)await page.screenshot({path:join(out,w+'-'+name+'.png')})};
 await page.goto('http://127.0.0.1:'+server.address().port+'/app');
 await page.locator('#libraryMore').click();await page.locator('#menuSample').click();
 await page.locator('#editorTop').waitFor();
 if(mobile){
  await page.locator('[data-dock-step="0"]').click();
  const getHeight=()=>page.locator('#settingsSheet').evaluate(e=>e.getBoundingClientRect().height);const height=await getHeight();assert.ok(Math.abs(height-await page.evaluate(()=>targetHeight()))<=1);
  await shot('content');
  for(const id of ['purpose','recipient','datePicker','uppercase']){
   const c=page.locator('#'+id);await c.scrollIntoViewIfNeeded();assert.ok(await c.isVisible());
   const r=await c.boundingBox(),s=await page.locator('#settingsSheet').boundingBox(),dock=await page.locator('.download-bar').boundingBox();
   assert.ok(r.y+r.height<=Math.min(s.y+s.height,dock.y)+1,id+' not covered by dock');
  }
  if(w>=390){const values=await page.evaluate(()=>{const i=document.querySelector('.inspector-inner');return [i.scrollHeight,i.clientHeight]});assert.ok(values[0]-values[1]<=8,'normal phone initial content fits');}
  for(const step of [1,2]){
   await page.locator('[data-dock-step="'+step+'"]').click();
   assert.ok(Math.abs(await getHeight()-await page.evaluate(()=>targetHeight()))<=1,'adaptive height matches content');
   await shot(step===1?'style':'result');
  }
  await page.locator('[data-dock-step="2"]').click();
  assert.ok(parseFloat(await page.locator('[data-dock-step="0"]').evaluate(e=>getComputedStyle(e).fontSize))>=11);
 }
 await page.locator('#saveEditor').click();await page.locator('#confirmSave:not(:disabled)').waitFor();await shot('save');
 const size=await page.locator('#saveDialog').boundingBox();assert.ok(size.x>=0&&size.y>=0&&size.y+size.height<=h+1);
 const rows=await page.locator('.save-modes label').evaluateAll(els=>els.map(e=>e.getBoundingClientRect().toJSON()));assert.ok(rows[1].y>=rows[0].bottom-1);
 if(mobile){await page.setViewportSize({width:w,height:410});await page.locator('#saveName').fill('Dokumen uji');await page.waitForFunction(()=>{const r=document.querySelector('#confirmSave').getBoundingClientRect();return r.y>=-1&&r.bottom<=411});await shot('keyboard');await page.setViewportSize({width:w,height:h});}
 await page.locator('#cancelSave').click();
 await page.locator('#editorBack').click();await page.locator('#appConfirm[open], #libraryDialog[open]').first().waitFor();if(await page.locator('#appConfirm').isVisible()){await page.locator('#confirmAction').click();await page.locator('#appConfirm').waitFor({state:'hidden'})}await page.locator('#libraryDialog').waitFor();await page.locator('#folderNew').click();await page.locator('#sourceScan').click();await page.locator('#scanIntro').waitFor();await shot('scanner');
 assert.equal(await page.locator('#scanTitle').textContent(),'Scan dokumen');assert.ok((await page.locator('#closeScan').boundingBox()).width>=44);
 assert.ok(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));
 assert.deepEqual(errors,[]);assert.deepEqual(network,[]);
 console.log('PASS adaptive detent, field reachability, save sheet, keyboard simulation, scanner nav, dark mode',w,h,dark);await page.close();
}}finally{await browser.close();await new Promise(r=>server.close(r))}
