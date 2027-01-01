import {chromium} from 'playwright';
import assert from 'node:assert/strict';
import {createServer} from 'node:http';
import {readFileSync} from 'node:fs';
import {join} from 'node:path';
const server=createServer((q,r)=>{try{const pathname=new URL(q.url,'http://localhost').pathname,f=pathname==='/app'?'index.html':pathname.slice(1);r.setHeader('Content-Type',f.endsWith('.mjs')?'application/javascript':f.endsWith('.json')?'application/json':f.endsWith('.svg')?'image/svg+xml':f.endsWith('.png')?'image/png':'text/html');r.end(readFileSync(join(process.cwd(),f)))}catch{r.statusCode=404;r.end()}});
await new Promise(r=>server.listen(0,'127.0.0.1',r));
const browser=await chromium.launch({executablePath:process.env.CHROMIUM_PATH,args:['--no-sandbox','--disable-dev-shm-usage']});
try{
 for(const [width,height,theme,reduced] of [[320,568,'light',false],[390,844,'dark',false],[430,932,'light',true],[768,1024,'dark',false]]){
  const p=await browser.newPage({viewport:{width,height},isMobile:width<761,hasTouch:true,colorScheme:theme,reducedMotion:reduced?'reduce':'no-preference'});
  const errors=[];p.on('pageerror',e=>errors.push(e.message));
  await p.goto('http://127.0.0.1:'+server.address().port+'/app');
  const photo=await p.evaluate(()=>{const c=document.createElement('canvas');c.width=900;c.height=650;const x=c.getContext('2d');x.fillStyle='#a74b37';x.fillRect(0,0,c.width,c.height);x.fillStyle='#fff';x.fillRect(25,25,425,52);return c.toDataURL().split(',')[1]});
  await p.locator('#photos').setInputFiles([1,2,3].map(n=>({name:n+'.png',mimeType:'image/png',buffer:Buffer.from(photo,'base64')})));
  await p.waitForFunction(()=>hasImage&&!busy&&pageTotal()===3);
  if(width<761)await p.locator('[data-dock-step="0"]').click();
  await p.waitForTimeout(450);
  async function open(){await p.locator('#expand').click();await p.waitForFunction(()=>full.open);await p.waitForTimeout(350)}
  const inspect=()=>p.evaluate(()=>{const r=c=>{const b=c.getBoundingClientRect();return [b.x,b.y,b.width,b.height]};return {open:full.open,bitmap:fullCanvas.width,src:r(fullCanvas),dest:r(canvas),zoom:fullZoomed,label:$('fullPageLabel').textContent,pointer:getComputedStyle(full).pointerEvents,opacity:Number(getComputedStyle(full).opacity),dir:getComputedStyle(full).flexDirection,exit:!!fullExitMotion,anim:fullExitMotion?.currentTime??0}});
  await open();const before=await inspect();assert.ok(before.bitmap>1&&before.label);
  await p.locator('#closeFull').click();let closing=await inspect();assert.equal(closing.open,false);assert.equal(closing.pointer,'none');
  if(!reduced){assert.equal(closing.bitmap,before.bitmap);assert.equal(closing.label,before.label);if(width<761){assert.equal(closing.dir,'column');assert.ok(closing.exit);await p.waitForTimeout(115);closing=await inspect();assert.ok(closing.opacity>0&&closing.opacity<1&&closing.bitmap>1);const distance=(a,b)=>a.reduce((sum,v,i)=>sum+Math.abs(v-b[i]),0);assert.ok(distance(closing.src,closing.dest)<distance(before.src,before.dest),JSON.stringify({before,closing}));await p.screenshot({path:'/tmp/full-dismiss-'+width+'.png'})}}
  await p.waitForTimeout(360);assert.equal((await inspect()).bitmap,1);assert.equal(await p.evaluate(()=>document.activeElement.id),'expand');
  await open();await p.locator('#fullZoom').click();await p.waitForTimeout(100);const zoomed=await inspect();assert.equal(zoomed.zoom,true);
  await p.evaluate(()=>backAction());let zoomExit=await inspect();assert.equal(zoomExit.open,false);if(!reduced){assert.equal(zoomExit.zoom,true);assert.equal(zoomExit.bitmap,zoomed.bitmap);assert.equal(zoomExit.exit,false)}
  await p.waitForTimeout(370);assert.equal((await inspect()).zoom,false);
  await open();await p.keyboard.press('Escape');assert.equal((await inspect()).open,false);
  // Reopen during the exit, ensuring no stale cleanup wipes a newly drawn image.
  await p.locator('#expand').evaluate(e=>e.click());await p.waitForTimeout(400);assert.equal((await inspect()).open,true);assert.ok((await inspect()).bitmap>1);
  await p.locator('#closeFull').click();await p.waitForTimeout(350);
  assert.deepEqual(errors,[]);console.log('PASS retained layout and bitmap, anchored dismissal, zoom fallback, Back/Escape, rapid reopen, reduced motion',width,theme,reduced);await p.close();
 }
}finally{await browser.close();await new Promise(r=>server.close(r))}
