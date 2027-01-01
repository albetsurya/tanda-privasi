import { chromium } from 'playwright';
import assert from 'node:assert/strict';
import { createServer } from 'node:http';
import { readFileSync } from 'node:fs';
import { join } from 'node:path';
const root=process.env.TANDA_TEST_SITE||process.cwd();const server=createServer((req,res)=>{const p=new URL(req.url,'http://127.0.0.1').pathname;let file=p==='/'?'landing.html':p==='/app'?'index.html':p.slice(1);try{const b=readFileSync(join(root,file));res.setHeader('Content-Type',file.endsWith('.mjs')?'application/javascript':file.endsWith('.svg')?'image/svg+xml':file.endsWith('.webmanifest')?'application/manifest+json':'text/html');res.end(b)}catch{res.statusCode=404;res.end('missing')}});await new Promise(r=>server.listen(0,'127.0.0.1',r));const base='http://127.0.0.1:'+server.address().port;const browser=await chromium.launch({executablePath:process.env.CHROMIUM_PATH||undefined,args:['--no-sandbox','--disable-dev-shm-usage']});
collect: try {
 for(const [width,height] of [[320,568],[390,844],[768,1024],[1440,900]]){
  const page=await browser.newPage({viewport:{width,height},hasTouch:width<768,isMobile:width<768,deviceScaleFactor:1,colorScheme:'light',acceptDownloads:true,reducedMotion:'reduce'});
  const errs=[];page.on('pageerror',e=>errs.push(e.message));await page.goto(base);
  await page.getByRole('link',{name:'Buka di browser'}).click();await page.locator('#libraryDialog').waitFor();
  assert.ok(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));
  
  await page.locator('#libraryMore').click();await page.locator('#menuSample').click();await page.locator('#editorTop').waitFor();
  assert.equal(await page.locator('body').getAttribute('data-workspace'),'editor');
  assert.equal(await page.locator('#purpose').inputValue(),'Hanya untuk keperluan ini');assert.match(await page.evaluate(()=>watermarkText()),/^HANYA UNTUK KEPERLUAN INI · /);
  const first=await page.locator('#preview').evaluate(c=>c.toDataURL());
  await page.locator('#preview').focus();await page.keyboard.down('Space');assert.notEqual(await page.locator('#preview').evaluate(c=>c.toDataURL()),first);await page.keyboard.up('Space');assert.equal(await page.locator('#preview').evaluate(c=>c.toDataURL()),first);
  if(width<768){await page.locator('[data-dock-step="0"]').click();await page.locator('#purpose').waitFor();await page.locator('#purpose').fill('Khusus pengujian');await page.locator('[data-dock-step="1"]').click();await page.locator('#size').waitFor();assert.equal(await page.locator('#settingsSheet').evaluate(el=>el.inert),false);const boxes=await page.evaluate(()=>{const preview=document.querySelector('#preview').getBoundingClientRect(),panel=document.querySelector('#settingsSheet').getBoundingClientRect();return {bottom:preview.bottom,top:panel.top,width:preview.width,height:preview.height}});assert.ok(boxes.bottom<=boxes.top+1,'inspector must never obscure canvas');assert.ok(boxes.width>=230&&boxes.height>=125,'landscape document remains comfortably sized');await page.locator('[data-style-choice="angle"]').click();await page.locator('#angle').waitFor();await page.locator('[data-style-choice="color"]').click();await page.locator('[data-dock-step="1"]').click();assert.equal(await page.locator('#settingsSheet').evaluate(el=>el.inert),true);await page.locator('#expand').click();await page.locator('#fullPreview').waitFor();const fit=await page.locator('#fullCanvas').boundingBox();await page.locator('#fullZoom').click();const zoom=await page.locator('#fullCanvas').boundingBox();assert.ok(zoom.width>fit.width*1.8);await page.locator('#fullZoom').click();await page.locator('#closeFull').click();
  } else {await page.locator('#purpose').fill('Khusus pengujian');}
  
  const p=page.waitForEvent('download');await page.locator('#download').click();const dl=await p;assert.match(dl.suggestedFilename(),/\.png$/);const out=await dl.path();assert.equal(readFileSync(out).subarray(0,8).toString('hex'),'89504e470d0a1a0a');
  assert.ok(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));
  assert.deepEqual(errs,[]);console.log('PASS viewport',width,height,'sample and PNG export');await page.close();
 }
 const page=await browser.newPage({viewport:{width:390,height:844},isMobile:true,hasTouch:true,acceptDownloads:true,reducedMotion:'reduce'});await page.goto(base+'/app');
 // Generate a tiny synthetic image; no real IDs or data.
 const data=await page.evaluate(()=>{const c=document.createElement('canvas');c.width=640;c.height=480;const x=c.getContext('2d');x.fillStyle='#caf';x.fillRect(0,0,640,480);return c.toDataURL().split(',')[1]});const buffer=Buffer.from(data,'base64');
 await page.locator('#photos').setInputFiles([{name:'dummy1.png',mimeType:'image/png',buffer},{name:'dummy2.png',mimeType:'image/png',buffer}]);await page.waitForFunction(()=>document.body.dataset.workspace==='editor'&&!document.querySelector('#download').disabled);assert.match(await page.locator('#pageLabel').textContent(),/Foto 1 dari 2/);await page.locator('#pageNext').click();await page.getByText('Foto 2 dari 2',{exact:true}).waitFor();await page.locator('[data-dock-step="2"]').click();await page.locator('[data-format-value="application/pdf"]').click();const p=page.waitForEvent('download');await page.locator('#download').click();const pdf=await p;const pdfPath=await pdf.path();const pdfBytes=readFileSync(pdfPath);assert.ok(pdfBytes.subarray(0,8).toString().startsWith('%PDF-1.4'));assert.match(pdfBytes.toString('latin1'),/\/Count 2/);
 await page.locator('[data-format-value="application/zip"]').click();const q=page.waitForEvent('download');await page.locator('#download').click();const zip=await q;assert.equal(readFileSync(await zip.path()).subarray(0,4).toString('hex'),'504b0304');console.log('PASS multi-photo pagination, PDF and ZIP');await page.locator('#download:not(:disabled)').waitFor();
 await page.locator('[data-dock-step="2"]').click();await page.locator('#file').setInputFiles([{name:'dummy.pdf',mimeType:'application/pdf',buffer:pdfBytes}]);await page.waitForFunction(()=>document.querySelector('#pageLabel').textContent==='Halaman 1 dari 2'&&!document.querySelector('#download').disabled,{timeout:20000});await page.locator('#pageNext').click();await page.getByText('Halaman 2 dari 2',{exact:true}).waitFor();console.log('PASS PDF import, pagination');
 await page.close();
 }finally{await browser.close();await new Promise(r=>server.close(r))}
