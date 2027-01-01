import { chromium } from 'playwright';
import assert from 'node:assert/strict';
import { createServer } from 'node:http';
import { readFileSync,mkdirSync } from 'node:fs';
import { join } from 'node:path';
const root=process.env.TANDA_TEST_SITE||process.cwd();
const server=createServer((req,res)=>{try{const p=new URL(req.url,'http://localhost').pathname,f=p==='/app'?'index.html':p.slice(1);res.setHeader('Content-Type',f.endsWith('.svg')?'image/svg+xml':f.endsWith('.png')?'image/png':f.endsWith('.mjs')?'application/javascript':'text/html');res.end(readFileSync(join(root,f)))}catch{res.statusCode=404;res.end()}});
await new Promise(r=>server.listen(0,'127.0.0.1',r));
const browser=await chromium.launch({executablePath:process.env.CHROMIUM_PATH,args:['--no-sandbox','--disable-dev-shm-usage']});
const dir=process.env.TANDA_QA_SCREENSHOTS;if(dir)mkdirSync(dir,{recursive:true});
try{for(const [width,height,dark] of [[320,568,false],[390,844,false],[430,932,true],[1440,900,false]]){
 const mobile=width<761;const page=await browser.newPage({viewport:{width,height},isMobile:mobile,hasTouch:mobile,colorScheme:dark?'dark':'light',acceptDownloads:true,reducedMotion:'reduce'});
 const errors=[],posts=[];page.on('pageerror',e=>errors.push(e.message));page.on('request',r=>{if(r.method()!=='GET')posts.push(r.url())});page.on('dialog',d=>d.accept());
 await page.goto('http://127.0.0.1:'+server.address().port+'/app');
 const data=await page.evaluate(()=>{const c=document.createElement('canvas');c.width=960;c.height=600;const x=c.getContext('2d');x.fillStyle='#eee';x.fillRect(0,0,960,600);x.fillStyle='#333';x.font='bold 40px sans-serif';x.fillText('SYNTHETIC TEST CARD',120,280);return c.toDataURL().split(',')[1]});
 // Reproduce actual scan flow, where watermark previously remained turned off.
 await page.locator('#folderNew').click();await page.locator('#sourceScan').click();
 await page.locator('#scanGallery').setInputFiles({name:'dummy.png',mimeType:'image/png',buffer:Buffer.from(data,'base64')});await page.locator('#scanTransform').click();await page.locator('#scanAdd').click();await page.locator('#scanFinish').click();await page.locator('#editorTop').waitFor();
 assert.equal(await page.locator('#purpose').inputValue(),'');assert.equal(await page.evaluate(()=>watermarkEnabled),false);assert.match(await page.locator('#download').getAttribute('aria-label'),/tanpa watermark/);
 const pixels=()=>page.locator('#preview').evaluate(c=>c.toDataURL());
 const orig=await pixels();
 const tab=async (i)=>{if(mobile){const b=page.locator('[data-dock-step="'+i+'"]');if(await b.getAttribute('aria-pressed')!=='true')await b.click()}else await page.locator(['#tab-content','#tab-style','#tab-result'][i]).click()};
 await tab(0);await page.locator('#purpose').fill('Verifikasi bank');const first=await pixels();
 assert.notEqual(first,orig,'typing immediately paints watermark');assert.equal(await page.locator('#preview').getAttribute('aria-pressed'),'false');
 await page.locator('#preview').focus();await page.keyboard.down('Space');assert.equal(await pixels(),orig);await page.keyboard.up('Space');
 await tab(1);if(mobile)await page.locator('[data-style-choice="color"]').click();
 await page.locator('#inkOpen').click();await page.locator('#inkDraftHex').fill('#174cc0');await page.locator('#inkApply').click();const recolored=await pixels();assert.notEqual(recolored,first);assert.notEqual(recolored,orig);assert.equal(await page.locator('#preview').getAttribute('aria-pressed'),'false');
 if(dir)await page.screenshot({path:join(dir,width+'-watermark-color.png')});
 await tab(2);assert.equal(await page.locator('#withWatermark').count(),0);assert.match(await page.locator('#exportState').textContent(),/dengan watermark/);
 if(mobile)await page.locator('[data-format-value="image/png"]').click();else{await page.locator('#formatPicker').click();await page.getByRole('button',{name:'PNG (lossless)',exact:true}).click()}assert.match(await page.locator('#download').getAttribute('aria-label'),/berwatermark/);
 if(dir)await page.screenshot({path:join(dir,width+'-watermark-export.png')});
 const download=async id=>{const pending=page.waitForEvent('download');await page.locator(id).click();if(id==='#downloadOriginal')await page.locator('#confirmAction').click();const file=await pending;return {name:file.suggestedFilename(),bytes:readFileSync(await file.path()).toString('base64')}};
 // Comparison is transient; the primary export stays marked.
 await page.locator('#preview').focus();await page.keyboard.down('Space');assert.equal(await pixels(),orig);await page.keyboard.up('Space');
 const marked=await download('#download');assert.match(marked.name,/watermark-dokumen/);assert.equal(marked.bytes,recolored.split(',')[1]);
 const plain=await download('#downloadOriginal');assert.match(plain.name,/dokumen-tanpa-watermark/);assert.equal(plain.bytes,orig.split(',')[1]);
 assert.equal(await page.evaluate(()=>watermarkEnabled),true,'original export does not toggle watermark off');
 // Direct save after editing defaults to a separate watermarked copy.
 await page.locator('#saveEditor').click();await page.locator('#confirmSave:not(:disabled)').waitFor();assert.equal(await page.locator('#saveCopy').isChecked(),true);await page.locator('#cancelSave').click();
 await tab(0);await page.locator('#purpose').fill('');assert.ok(await page.locator('#download').isDisabled());assert.equal(await pixels(),orig);assert.match(await page.locator('#status').textContent(),/Isi tujuan/);
 await page.locator('#purpose').fill('Keperluan baru');assert.ok(await page.locator('#download').isEnabled());assert.notEqual(await pixels(),orig);
 assert.ok(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));assert.deepEqual(errors,[]);assert.deepEqual(posts,[]);
 console.log('PASS scan typing, color live, before/after, marked and explicit plain exports pixel-exact, copy default, validation',width,height,dark);await page.close();
}}finally{await browser.close();await new Promise(r=>server.close(r))}
