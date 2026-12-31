import {chromium} from 'playwright';
import assert from 'node:assert/strict';
import {createServer} from 'node:http';
import {readFileSync} from 'node:fs';
import {join} from 'node:path';
const root=process.env.TANDA_TEST_SITE||process.cwd();
const server=createServer((req,res)=>{try{const p=new URL(req.url,'http://localhost').pathname,f=p==='/app'?'index.html':p.slice(1);res.setHeader('Content-Type',f.endsWith('.svg')?'image/svg+xml':f.endsWith('.png')?'image/png':f.endsWith('.mjs')?'application/javascript':'text/html');res.end(readFileSync(join(root,f)))}catch{res.statusCode=404;res.end()}});
await new Promise(r=>server.listen(0,'127.0.0.1',r));const browser=await chromium.launch({executablePath:process.env.CHROMIUM_PATH,args:['--no-sandbox','--disable-dev-shm-usage']});
try{for(const [width,height,theme] of [[320,568,'light'],[390,844,'dark'],[1440,900,'light']]){
 const mobile=width<=760,p=await browser.newPage({viewport:{width,height},isMobile:mobile,hasTouch:mobile,reducedMotion:'reduce',colorScheme:theme,acceptDownloads:true});const errors=[],native=[];p.on('pageerror',e=>errors.push(e.message));p.on('dialog',d=>{native.push(d.type());d.dismiss()});
 await p.goto('http://127.0.0.1:'+server.address().port+'/app');await p.locator('#libraryMore').click();await p.locator('#menuSample').click();
 const pixels=()=>p.locator('#preview').evaluate(c=>c.toDataURL());
 const orig=await pixels();if(mobile){await p.locator('[data-dock-step="1"]').click();await p.locator('[data-style-choice="font"]').click()}else await p.locator('#tab-style').click();
 await p.locator('#fontFamilyPicker').click();await p.locator('#choiceOptions').getByRole('button',{name:'Serif',exact:true}).click();const serif=await pixels();assert.notEqual(serif,orig);
 await p.getByRole('button',{name:'Tebal',exact:true}).click();const regular=await pixels();assert.notEqual(regular,serif);
 await p.locator('[data-text-format="italic"]').click();const italic=await pixels();assert.notEqual(italic,regular);
 await p.getByRole('button',{name:'Garis bawah',exact:true}).click();const underline=await pixels();assert.notEqual(underline,italic);
 await p.locator('#fontFamilyPicker').click();await p.getByRole('button',{name:'Monospace',exact:true}).click();assert.notEqual(await pixels(),underline);
 if(mobile)await p.locator('[data-style-choice="color"]').click();const current=await pixels();
 await p.locator('#inkOpen').click();assert.equal(await p.locator('input[type=color]').count(),0);
 const dialog=p.locator('#inkDialog');assert.equal(await dialog.evaluate(e=>getComputedStyle(e).backgroundColor),theme==='dark'?'rgb(32, 36, 36)':'rgb(255, 255, 255)');
 const b=await dialog.boundingBox();assert.ok(b.x>=0&&b.y>=0&&b.x+b.width<=width+1&&b.y+b.height<=height+1);
 await p.locator('#inkDraftHex').fill('#bad');assert.ok(await p.locator('#inkApply').isDisabled());await p.locator('#inkDraftHex').fill('#174CC0');assert.ok(await p.locator('#inkApply').isEnabled());assert.equal(await pixels(),current);
 await p.locator('#inkCancel').click();assert.equal(await pixels(),current);assert.equal(await p.locator('#color').inputValue(),'#b52c34');
 await p.locator('#inkOpen').click();await p.locator('#inkHue').focus();await p.keyboard.press('ArrowRight');assert.notEqual(await p.locator('#inkDraftHex').inputValue(),'#B52C34');await p.evaluate(()=>window.__tandaCloseTop());await dialog.waitFor({state:'hidden'});assert.equal(await pixels(),current);
 await p.locator('#inkOpen').click();await p.locator('#inkDraftHex').fill('#174CC0');if(width===390)await p.screenshot({path:'/tmp/markvacy-ink-dark.png'});if(width===320)await p.screenshot({path:'/tmp/markvacy-ink-light.png'});await p.locator('#inkApply').click();assert.equal(await p.locator('#color').inputValue(),'#174cc0');const marked=await pixels();assert.notEqual(marked,current);
 // Exact pixels from the same render function are exported, including formatting.
 const download=p.waitForEvent('download');await p.locator('#download').click();const file=await download;assert.equal(readFileSync(await file.path()).toString('base64'),marked.split(',')[1]);
 if(mobile)await p.locator('[data-style-choice="font"]').click();if(width===390)await p.screenshot({path:'/tmp/markvacy-typography.png'});
 await p.locator('#reset').click();assert.equal(await p.locator('#fontFamily').inputValue(),'system');assert.equal(await p.locator('#bold').inputValue(),'1');assert.equal(await p.locator('#italic').inputValue(),'0');assert.equal(await p.locator('#underline').inputValue(),'0');assert.equal(await pixels(),orig);
 assert.deepEqual(errors,[]);assert.deepEqual(native,[]);assert.ok(await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));console.log('PASS custom themed color, cancel/back, HEX and keyboard, three font families, B/I/U, exact PNG and reset',width,height,theme);await p.close()
}}finally{await browser.close();await new Promise(r=>server.close(r))}
