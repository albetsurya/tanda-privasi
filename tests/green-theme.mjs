import { chromium } from 'playwright';
import assert from 'node:assert/strict';
import { createServer } from 'node:http';
import { readFileSync,mkdirSync } from 'node:fs';
import { join } from 'node:path';
const root=process.env.TANDA_TEST_SITE||process.cwd();
const server=createServer((req,res)=>{try{const p=new URL(req.url,'http://localhost').pathname,f=p==='/'?'landing.html':p==='/app'?'index.html':p.slice(1);res.setHeader('Content-Type',f.endsWith('.svg')?'image/svg+xml':f.endsWith('.png')?'image/png':f.endsWith('.mjs')?'application/javascript':'text/html');res.end(readFileSync(join(root,f)))}catch{res.statusCode=404;res.end()}});
await new Promise(r=>server.listen(0,'127.0.0.1',r));
const browser=await chromium.launch({executablePath:process.env.CHROMIUM_PATH,args:['--no-sandbox','--disable-dev-shm-usage']});
const dir=process.env.TANDA_QA_SCREENSHOTS;if(dir)mkdirSync(dir,{recursive:true});
const channel=v=>{v/=255;return v<=.04045?v/12.92:((v+.055)/1.055)**2.4};
const luminance=rgb=>.2126*channel(rgb[0])+.7152*channel(rgb[1])+.0722*channel(rgb[2]);
const contrast=(a,b)=>{const [hi,lo]=[luminance(a),luminance(b)].sort((a,b)=>b-a);return (hi+.05)/(lo+.05)};
try{for(const [w,h,dark] of [[320,568,false],[390,844,false],[430,932,true],[1440,900,true]]){
 const mobile=w<761;const page=await browser.newPage({viewport:{width:w,height:h},isMobile:mobile,hasTouch:mobile,colorScheme:dark?'dark':'light',reducedMotion:'reduce'});
 const errors=[];page.on('pageerror',e=>errors.push(e.message));await page.goto('http://127.0.0.1:'+server.address().port+'/');
 const colors=sel=>page.locator(sel).evaluate(e=>{const c=getComputedStyle(e);return [c.color,c.backgroundColor].map(x=>x.match(/\d+/g).slice(0,3).map(Number))});
 let [fg,bg]=await colors('.action.primary');assert.ok(bg[1]>bg[0]&&bg[1]>bg[2]);assert.ok(contrast(fg,bg)>=4.5,'landing CTA AA');
 await page.getByRole('link',{name:'Buka di browser'}).click();await page.locator('#libraryDialog').waitFor();[fg,bg]=await colors('#folderNew');assert.ok(contrast(fg,bg)>=4.5);
 if(dir)await page.screenshot({path:join(dir,w+'-collection.png')});
 await page.locator('#libraryMore').click();await page.locator('#menuSample').click();await page.locator('#editorTop').waitFor();[fg,bg]=await colors('#saveEditor');assert.ok(contrast(fg,bg)>=4.5);
 if(mobile){
  await page.locator('[data-dock-step="0"]').click();const regular=await page.locator('#settingsSheet').boundingBox();
  const stops=await page.evaluate(()=>sheetStops());assert.ok(Math.abs(regular.height-stops.regular)<2);await page.locator('#sheetHandle').click();if(stops.expanded<=stops.regular+2){await page.waitForFunction(()=>document.querySelector('#settingsSheet').inert);await page.locator('[data-dock-step="0"]').click()}const expanded=await page.locator('#settingsSheet').boundingBox();assert.ok(Math.abs(expanded.height-stops.expanded)<2);
  const dock=await page.locator('.download-bar').boundingBox();assert.ok(expanded.y+expanded.height<=dock.y+1);
  await page.locator('#purpose').scrollIntoViewIfNeeded();
  if(dir)await page.screenshot({path:join(dir,w+'-expanded.png')});
  if(stops.expanded>stops.regular+2)await page.locator('#sheetHandle').click();assert.ok(Math.abs((await page.locator('#settingsSheet').boundingBox()).height-regular.height)<2);
 }
 await page.locator('#purpose').focus();const ring=await page.locator('#purpose').evaluate(e=>getComputedStyle(e).outlineColor);const rgb=ring.match(/\d+/g).slice(0,3).map(Number);assert.ok(rgb[1]>rgb[0]&&rgb[1]>rgb[2]);
 if(dir)await page.screenshot({path:join(dir,w+'-focus.png')});
 await page.locator('#saveEditor').click();await page.locator('#confirmSave:not(:disabled)').waitFor();
 const radio=await page.locator('#saveOriginal').evaluate(e=>getComputedStyle(e).accentColor);assert.ok(radio.match(/\d+/g).map(Number)[1]>radio.match(/\d+/g).map(Number)[0]);
 assert.deepEqual(errors,[]);assert.ok(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));console.log('PASS emerald accent, CTA contrast, focus, radio, detent bounds',w,h,dark);await page.close();
}}finally{await browser.close();await new Promise(r=>server.close(r))}
