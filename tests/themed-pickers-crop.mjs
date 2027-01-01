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
function pngDimensions(b){assert.equal(b.subarray(0,8).toString('hex'),'89504e470d0a1a0a');return [b.readUInt32BE(16),b.readUInt32BE(20)]}
try{for(const [width,height,dark] of [[320,568,false],[390,844,false],[430,932,true],[1440,900,false]]){
 const mobile=width<761;const page=await browser.newPage({viewport:{width,height},isMobile:mobile,hasTouch:mobile,colorScheme:dark?'dark':'light',acceptDownloads:true,reducedMotion:'reduce'});const errors=[],posts=[];page.on('pageerror',e=>errors.push(e.message));page.on('request',r=>{if(r.method()!=='GET')posts.push(r.url())});page.on('dialog',d=>d.accept());
 const shot=async name=>{if(dir)await page.screenshot({path:join(dir,width+'-'+name+'.png')})};
 await page.goto('http://127.0.0.1:'+server.address().port+'/app');
 const fixture=await page.evaluate(()=>{const c=document.createElement('canvas');c.width=960;c.height=600;const x=c.getContext('2d');x.fillStyle='#9ca';x.fillRect(0,0,960,600);x.fillStyle='#f6f6f0';x.fillRect(160,90,640,420);x.fillStyle='#244';x.font='bold 34px sans-serif';x.fillText('SYNTHETIC DOCUMENT',215,300);return c.toDataURL().split(',')[1]});
 const image={name:'dummy.png',mimeType:'image/png',buffer:Buffer.from(fixture,'base64')};
 await page.locator('#file').setInputFiles(image);await page.locator('#editorTop').waitFor();
 const tab=async i=>{if(mobile){const b=page.locator('[data-dock-step="'+i+'"]');if(await b.getAttribute('aria-pressed')!=='true')await b.click()}else await page.locator(['#tab-content','#tab-style','#tab-result'][i]).click()};
 if(mobile){assert.equal(await page.locator('#sheetHandle svg').count(),0)}
 await tab(2);
 if(mobile){assert.equal(await page.locator('.format-grid button').count(),4);assert.match(await page.locator('.format-grid [aria-pressed=true]').textContent(),/PNG/);await shot('format-grid')}
 else{await page.locator('#formatPicker').click();await page.locator('#choiceDialog[data-positioned]').waitFor();assert.equal(await page.locator('#choiceDialog .choice-option').count(),4);assert.match(await page.locator('#choiceDialog [aria-pressed=true]').textContent(),/PNG/);await shot('themed-select');const c=await page.locator('#choiceDialog').evaluate(e=>getComputedStyle(e).backgroundColor);assert.equal(c,dark?'rgb(32, 36, 36)':'rgb(255, 255, 255)')}
 await page.getByRole('button',{name:'PDF (semua halaman/foto)',exact:true}).click();assert.equal(await page.locator('#format').inputValue(),'application/pdf');if(mobile)assert.equal(await page.locator('[data-format-value="application/pdf"]').getAttribute('aria-pressed'),'true');else assert.match(await page.locator('#formatPicker').textContent(),/PDF/);
 await tab(0);await page.locator('#datePicker').click();await page.locator('#calendarDialog[data-positioned]').waitFor();await shot('themed-calendar');
 const r=await page.locator('#calendarDialog').boundingBox();assert.ok(r.x>=0&&r.y>=0&&r.x+r.width<=width+1&&r.y+r.height<=height+1);
 const month=await page.locator('#calendarMonth').textContent();await page.locator('#calendarPrev').click();assert.notEqual(await page.locator('#calendarMonth').textContent(),month);await page.locator('#calendarMonth').click();await page.locator('#calendarYears').waitFor();await page.locator('#calendarYears button').first().click();await page.locator('.calendar-day').first().click();assert.match(await page.locator('#date').inputValue(),/^\d{4}-\d{2}-01$/);assert.notEqual(await page.locator('#datePicker').textContent(),'Pilih tanggal');
 await page.locator('#datePicker').click();await page.locator('#calendarClear').click();assert.equal(await page.locator('#date').inputValue(),'');assert.ok(await page.locator('#download').isDisabled());await page.locator('#datePicker').click();await page.locator('#calendarToday').click();assert.ok(await page.locator('#download').isEnabled());
 await tab(1);if(mobile)await page.locator('[data-style-choice="angle"]').click();await page.locator('#densityPicker').click();await page.getByRole('button',{name:'Rapat',exact:true}).click();assert.equal(await page.locator('#density').inputValue(),'dense');
 if(mobile)await page.locator('[data-dock-step="1"]').click();
 await page.locator('#cropOpen').click();await page.locator('#cropDialog').waitFor();await page.waitForFunction(()=>document.querySelector('#cropFrame').getBoundingClientRect().width>100);
 const frame=await page.locator('#cropFrame').boundingBox();const corner=page.locator('[data-crop-corner="nw"]');const x=frame.x,y=frame.y;await page.mouse.move(x,y);await page.mouse.down();await page.mouse.move(x+frame.width*.16,y+frame.height*.15,{steps:8});await page.mouse.up();
 await page.locator('[data-crop-corner="se"]').focus();await page.keyboard.press('ArrowLeft');await page.keyboard.press('ArrowUp');const sizes=await page.locator('#cropSize').textContent();assert.notEqual(sizes,'960 × 600 px');await shot('crop');
 await page.locator('#cropApply').click();await page.locator('#cropDialog').waitFor({state:'hidden'});const dims=await page.evaluate(()=>[preview.width,preview.height,base.width,base.height]);assert.ok(dims[0]<960&&dims[1]<600);assert.deepEqual(dims.slice(2),[960,600]);
 await tab(2);if(!mobile)await page.locator('#formatPicker').click();await page.getByRole('button',{name:'PNG (lossless)',exact:true}).click();const downloadPromise=page.waitForEvent('download');await page.locator('#download').click();const d=await downloadPromise;assert.deepEqual(pngDimensions(readFileSync(await d.path())),dims.slice(0,2));
 await page.locator('#saveEditor').click();await page.locator('#confirmSave:not(:disabled)').waitFor();await page.locator('#saveFolderPicker').click();await page.getByRole('button',{name:'＋ Buat folder baru',exact:true}).click();assert.equal(await page.locator('#saveFolder').inputValue(),'__new__');await page.locator('#saveNewFolder').fill('Identitas');await page.locator('#saveName').fill('Hasil crop');await page.locator('#confirmSave').click();await page.locator('#saveDialog').waitFor({state:'hidden'});
 const saved=await page.evaluate(async()=>{const rows=await dbOp('readonly','getAll');const doc=rows.find(r=>r.name==='Hasil crop');const img=await decodePhoto(doc.pages[0]);return [img.width,img.height,doc.baked]});assert.deepEqual(saved,[dims[0],dims[1],true]);
 // Cancel keeps the prior crop, reset restores original geometry.
 await page.locator('#cropOpen').click();await page.locator('#cropReset').click();await page.locator('#cropCancel').click();assert.deepEqual(await page.evaluate(()=>[preview.width,preview.height]),dims.slice(0,2));
 await page.locator('#cropOpen').click();await page.locator('#cropReset').click();await page.locator('#cropApply').click();await page.locator('#cropDialog').waitFor({state:'hidden'});assert.deepEqual(await page.evaluate(()=>[preview.width,preview.height]),[960,600]);
 assert.deepEqual(errors,[]);assert.deepEqual(posts,[]);assert.ok(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));console.log('PASS themed dropdown, calendar/year/clear, photo crop drag/keyboard/reset, export + local save, no uploads',width,height,dark);await page.close();
}}finally{await browser.close();await new Promise(r=>server.close(r))}
