import {chromium} from 'playwright';
import assert from 'node:assert/strict';
import {createServer} from 'node:http';
import {readFileSync} from 'node:fs';
import {join} from 'node:path';
const root=process.env.TANDA_TEST_SITE||process.cwd();
const server=createServer((req,res)=>{try{const p=new URL(req.url,'http://localhost').pathname,f=p==='/app'?'index.html':p.slice(1);res.setHeader('Content-Type',f.endsWith('.svg')?'image/svg+xml':f.endsWith('.png')?'image/png':f.endsWith('.mjs')?'application/javascript':'text/html');res.end(readFileSync(join(root,f)))}catch{res.statusCode=404;res.end()}});
await new Promise(r=>server.listen(0,'127.0.0.1',r));const browser=await chromium.launch({executablePath:process.env.CHROMIUM_PATH,args:['--no-sandbox','--disable-dev-shm-usage']});
try{for(const [w,h,theme] of [[320,568,'light'],[390,844,'light'],[430,932,'dark']]){
 const p=await browser.newPage({viewport:{width:w,height:h},isMobile:true,hasTouch:true,reducedMotion:'reduce',colorScheme:theme});const errors=[];p.on('pageerror',e=>errors.push(e.message));await p.goto('http://127.0.0.1:'+server.address().port+'/app');await p.locator('#libraryMore').click();await p.locator('#menuSample').click();await p.locator('#editorTop').waitFor();
 const measure=()=>p.evaluate(()=>{const sheet=document.querySelector('#settingsSheet'),inside=sheet.querySelector('.inspector-inner'),panel=sheet.querySelector('.step-panel:not([hidden])'),handle=document.querySelector('#sheetHandle'),rect=sheet.getBoundingClientRect(),c=getComputedStyle(inside);return {height:rect.height,natural:handle.offsetHeight+panel.offsetHeight+parseFloat(c.paddingBottom)+parseFloat(c.borderTopWidth)+parseFloat(c.borderBottomWidth),max:targetHeight(),dock:document.querySelector('.download-bar').getBoundingClientRect().top,bottom:rect.bottom,preview:document.querySelector('#preview').getBoundingClientRect().bottom,top:rect.top,scroll:inside.scrollHeight,client:inside.clientHeight}});
 const verify=async()=>{await p.waitForFunction(()=>Math.abs(document.querySelector('#settingsSheet').getBoundingClientRect().height-targetHeight())<2);const b=await measure();assert.ok(b.height<=b.natural+3,JSON.stringify(b));assert.ok(b.bottom<=b.dock+1&&b.preview<=b.top+1,JSON.stringify(b));return b};
 await p.locator('[data-dock-step="0"]').click();const content=await verify();for(const id of ['purpose','recipient','datePicker','uppercase']){const loc=p.locator('#'+id);await loc.scrollIntoViewIfNeeded();assert.ok(await loc.isVisible())}if(w===390)await p.screenshot({path:'/tmp/adaptive-content.png'});
 await p.locator('[data-dock-step="1"]').click();const opacity=await verify();assert.ok(opacity.height<content.natural);if(w===390)await p.screenshot({path:'/tmp/adaptive-opacity.png'});
 for(const option of ['size','angle','density','color']){await p.locator('[data-style-choice="'+option+'"]').click();await verify()}
 await p.getByRole('button',{name:'Biru',exact:true}).click();assert.equal(await p.locator('#color').inputValue(),'#22599b');assert.equal(await p.locator('#inkHex').textContent(),'#22599B');assert.equal(await p.getByRole('button',{name:'Biru',exact:true}).getAttribute('aria-pressed'),'true');if(w===390)await p.screenshot({path:'/tmp/adaptive-color.png'});
 await p.locator('#reset').click();assert.equal(await p.locator('#color').inputValue(),'#b52c34');await verify();
 await p.locator('[data-dock-step="2"]').click();const result=await verify();assert.match(await p.locator('#exportNote').textContent(),/PNG lossless/);if(w===390)await p.screenshot({path:'/tmp/adaptive-result.png'});
 await p.locator('#formatPicker').click();await p.locator('#choiceOptions').getByRole('button',{name:'PDF (semua halaman/foto)'}).click();assert.match(await p.locator('#exportNote').textContent(),/tanda tangan digital/);await verify();
 // A full fit closes on tap; a limited detent expands to reveal more controls.
 await p.locator('[data-dock-step="0"]').click();await verify();const stops=await p.evaluate(()=>sheetStops());await p.locator('#sheetHandle').click();
 if(stops.expanded>stops.regular+2){await verify();assert.ok(await p.evaluate(()=>sheetDetent==='expanded'));await p.locator('#sheetHandle').click();await verify()}else{await p.waitForFunction(()=>document.querySelector('#settingsSheet').inert);await p.locator('[data-dock-step="0"]').click();await verify()}
 assert.deepEqual(errors,[]);console.log('PASS content-sized panels, ink presets/reset, format-note resize, sheet grip and safe preview',w,h,theme);await p.close()
}}finally{await browser.close();await new Promise(r=>server.close(r))}
