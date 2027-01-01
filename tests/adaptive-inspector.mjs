import {chromium} from 'playwright';
import assert from 'node:assert/strict';
import {createServer} from 'node:http';
import {readFileSync} from 'node:fs';
import {join} from 'node:path';
const root=process.env.TANDA_TEST_SITE||process.cwd();
const server=createServer((req,res)=>{try{const p=new URL(req.url,'http://localhost').pathname,f=p==='/app'?'index.html':p.slice(1);res.setHeader('Content-Type',f.endsWith('.svg')?'image/svg+xml':f.endsWith('.png')?'image/png':f.endsWith('.mjs')?'application/javascript':'text/html');res.end(readFileSync(join(root,f)))}catch{res.statusCode=404;res.end()}});
await new Promise(r=>server.listen(0,'127.0.0.1',r));const browser=await chromium.launch({executablePath:process.env.CHROMIUM_PATH,args:['--no-sandbox','--disable-dev-shm-usage']});
try{for(const [w,h,theme] of [[320,568,'light'],[390,844,'dark'],[430,932,'light']]){
 const p=await browser.newPage({viewport:{width:w,height:h},isMobile:true,hasTouch:true,reducedMotion:'reduce',colorScheme:theme});const errors=[];p.on('pageerror',e=>errors.push(e.message));await p.goto('http://127.0.0.1:'+server.address().port+'/app');await p.locator('#libraryMore').click();await p.locator('#menuSample').click();await p.locator('#editorTop').waitFor();
 // Portrait fixture, not the user's private CV.
 if(w===390){const fixture=await p.evaluate(()=>{const c=document.createElement('canvas');c.width=595;c.height=842;const x=c.getContext('2d');x.fillStyle='#fff';x.fillRect(0,0,c.width,c.height);x.fillStyle='#242827';x.font='bold 25px sans-serif';x.fillText('CONTOH DOKUMEN',32,54);for(let i=0;i<18;i++)x.fillRect(32,90+i*27,400-(i%3)*50,4);return c.toDataURL().split(',')[1]});await p.locator('#file').setInputFiles({name:'CV-Contoh.png',mimeType:'image/png',buffer:Buffer.from(fixture,'base64')});await p.locator('#importDialog').waitFor({state:'hidden'});await p.waitForFunction(()=>preview.width===595)}
 const measure=()=>p.evaluate(()=>{const sheet=document.querySelector('#settingsSheet'),inside=sheet.querySelector('.inspector-inner'),rect=sheet.getBoundingClientRect(),c=document.querySelector('#preview').getBoundingClientRect(),stage=document.querySelector('.stage').getBoundingClientRect();return {height:rect.height,top:rect.top,bottom:rect.bottom,preview:c.bottom,w:c.width,h:c.height,canvasTop:c.top,stageHeight:stage.height,dock:document.querySelector('.download-bar').getBoundingClientRect().top,scroll:inside.scrollHeight-inside.clientHeight,overflow:document.documentElement.scrollWidth>innerWidth}});
 const verify=async(base=null)=>{await p.waitForFunction(()=>!sheetCompositor&&Math.abs(document.querySelector('#settingsSheet').getBoundingClientRect().height-targetHeight())<2);const b=await measure();assert.ok(!b.overflow&&b.bottom<=b.dock+1&&b.preview<=b.top+1,JSON.stringify(b));if(base){for(const k of ['height','top','w','h','canvasTop','stageHeight'])assert.ok(Math.abs(b[k]-base[k])<=1.1,k+' shifted: '+JSON.stringify({b,base}))}return b};
 await p.locator('[data-dock-step="0"]').click();const content=await verify();if(w===390)assert.ok(content.height>=285&&content.height<=300);
 for(const id of ['purpose','recipient','datePicker','uppercase']){await p.locator('#'+id).scrollIntoViewIfNeeded();assert.ok(await p.locator('#'+id).isVisible())}
 if(w===390)await p.screenshot({path:'/tmp/fixed-inspector-portrait-isi.png'});
 await p.locator('[data-dock-step="1"]').click();await verify(content);assert.equal(await p.locator('#sheetHandle').getAttribute('data-title'),'Tampilan watermark');
 for(const [choice,tools] of [['font',['font','size']],['angle',['angle','density']],['color',['color','opacity']]]){
  await p.locator('[data-style-choice="'+choice+'"]').click();await verify(content);
  const shown=await p.locator('#step-style [data-style-tool].tool-active').evaluateAll(els=>els.map(e=>e.dataset.styleTool));assert.deepEqual(shown,tools);
  if(w===390)await p.screenshot({path:'/tmp/fixed-inspector-portrait-'+choice+'.png'});
 }
 await p.getByRole('button',{name:'Biru',exact:true}).click();assert.equal(await p.locator('#color').inputValue(),'#22599b');assert.equal(await p.locator('#inkHex').textContent(),'#22599B');
 await p.locator('#reset').click();assert.equal(await p.locator('#color').inputValue(),'#b52c34');await verify(content);
 await p.locator('[data-dock-step="2"]').click();await verify(content);
 for(const [format,note] of [['image/jpeg',/JPG/],['application/pdf',/tanda tangan digital/],['application/zip',/ZIP/],['image/png',/PNG lossless/]]){
  const button=p.locator('[data-format-value="'+format+'"]');await button.click();assert.equal(await p.locator('#format').inputValue(),format);assert.equal(await button.getAttribute('aria-pressed'),'true');assert.match(await p.locator('#exportNote').textContent(),note);await verify(content)
 }
 if(w===390)await p.screenshot({path:'/tmp/fixed-inspector-portrait-hasil.png'});
 await p.locator('#sheetHandle').click();assert.ok(await p.evaluate(()=>sheetDetent==='expanded'));const expanded=await verify();assert.ok(expanded.height>content.height);
 await p.locator('[data-dock-step="1"]').click();await verify(expanded);await p.locator('#sheetHandle').click();await verify(content);
 await p.locator('[data-dock-step="0"]').click();await verify(content);
 if(w===390){
  await p.locator('#recipient').focus();await p.setViewportSize({width:w,height:460});await p.waitForFunction(()=>document.body.dataset.editorKeyboard==='true');assert.equal(await p.locator('.download-bar').isVisible(),false);
  const bounds=await p.locator('#recipient').boundingBox();assert.ok(bounds.y>=0&&bounds.y+bounds.height<=460,'focused recipient stays visible above simulated keyboard');
  await p.locator('#recipient').fill('Instansi contoh');await p.locator('#recipient').blur();await p.setViewportSize({width:w,height:h});await p.waitForFunction(()=>document.body.dataset.editorKeyboard==='false');await verify(content);assert.ok(await p.locator('.download-bar').isVisible());
 }
 await p.locator('[data-dock-step="0"]').click();await p.waitForFunction(()=>document.querySelector('#settingsSheet').inert);
 assert.deepEqual(errors,[]);console.log('PASS fixed inspector and canvas, grouped live controls, four formats, detents, responsive viewport',w,h,theme);await p.close()
}}finally{await browser.close();await new Promise(r=>server.close(r))}
