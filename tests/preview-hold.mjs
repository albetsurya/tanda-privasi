import {chromium} from 'playwright';
import assert from 'node:assert/strict';
import {createServer} from 'node:http';
import {readFileSync} from 'node:fs';
import {join} from 'node:path';
const root=process.env.TANDA_TEST_SITE||process.cwd();
const server=createServer((req,res)=>{try{const p=new URL(req.url,'http://localhost').pathname,f=p==='/app'?'index.html':p.slice(1);res.setHeader('Content-Type',f.endsWith('.svg')?'image/svg+xml':f.endsWith('.png')?'image/png':'text/html');res.end(readFileSync(join(root,f)))}catch{res.statusCode=404;res.end()}});
await new Promise(r=>server.listen(0,'127.0.0.1',r));
const browser=await chromium.launch({executablePath:process.env.CHROMIUM_PATH,args:['--no-sandbox','--disable-dev-shm-usage']});
try{for(const [w,h,dark] of [[320,568,false],[390,844,false],[430,932,true],[1440,900,false]]){
 const mobile=w<761,p=await browser.newPage({viewport:{width:w,height:h},isMobile:mobile,hasTouch:mobile,colorScheme:dark?'dark':'light',reducedMotion:'reduce'});
 const errors=[];p.on('pageerror',e=>errors.push(e.message));await p.goto('http://127.0.0.1:'+server.address().port+'/app');
 await p.locator('#libraryMore').click();await p.locator('#menuSample').click();await p.locator('#editorTop').waitFor();
 const pix=id=>p.locator(id).evaluate(c=>c.toDataURL());const result=await pix('#preview');
 assert.equal(await p.locator('#preview').getAttribute('aria-pressed'),'false');assert.equal(await p.locator('#compare').count(),0);
 const cdp=await p.context().newCDPSession(p);
 const center=async id=>{const b=await p.locator(id).boundingBox();return {x:Math.round(b.x+b.width/2),y:Math.round(b.y+b.height/2)}};
 async function press(id,xshift=0){const xy=await center(id);if(mobile){await cdp.send('Input.dispatchTouchEvent',{type:'touchStart',touchPoints:[{x:xy.x+xshift,y:xy.y}]})}else{await p.mouse.move(xy.x+xshift,xy.y);await p.mouse.down()}return xy}
 async function release(cancel=false){if(mobile)await cdp.send('Input.dispatchTouchEvent',{type:cancel?'touchCancel':'touchEnd',touchPoints:[]});else await p.mouse.up()}
 await press('#preview');await release();assert.equal(await pix('#preview'),result,'short tap not changed');
 await press('#preview');await p.waitForFunction(()=>before);const original=await pix('#preview');assert.notEqual(original,result);assert.equal(await p.locator('#compareState').isVisible(),true);if(w===390)await p.screenshot({path:'/tmp/markvacy-hold-before.png'});await release();assert.equal(await pix('#preview'),result);assert.equal(await p.locator('#compareState').isVisible(),false);
 await press('#compareHint');await p.waitForFunction(()=>before);assert.equal(await pix('#preview'),original);assert.equal(await p.evaluate(()=>getSelection().toString()),'');await release();assert.equal(await pix('#preview'),result);
 for(const id of ['preview','compareHint','status'])assert.equal(await p.evaluate(id=>{const e=document.getElementById(id);return e.dispatchEvent(new Event('selectstart',{bubbles:true,cancelable:true}))},id),false);
 assert.equal(await p.locator('#compareHint').evaluate(e=>getComputedStyle(e).userSelect),'none');
 assert.equal(await p.evaluate(()=>{const r=document.createRange();r.selectNodeContents($('compareHint'));getSelection().removeAllRanges();getSelection().addRange(r);return true}),true);await p.waitForFunction(()=>getSelection().isCollapsed);

 const xy=await press('#preview');if(mobile)await cdp.send('Input.dispatchTouchEvent',{type:'touchMove',touchPoints:[{x:xy.x+45,y:xy.y}]});else await p.mouse.move(xy.x+45,xy.y);await p.waitForTimeout(350);assert.equal(await pix('#preview'),result);await release();
 await press('#preview');await p.waitForFunction(()=>before);await release(true);assert.equal(await pix('#preview'),result);
 await p.locator('#preview').focus();await p.keyboard.down('Space');assert.equal(await pix('#preview'),original);await p.keyboard.up('Space');assert.equal(await pix('#preview'),result);
 await p.keyboard.press('Enter');assert.equal(await pix('#preview'),original);await p.keyboard.press('Escape');assert.equal(await pix('#preview'),result);
 await p.locator('#expand').click();await p.locator('#fullPreview').waitFor();assert.equal(await pix('#fullCanvas'),result);await press('#fullCanvas');await p.waitForFunction(()=>before);assert.equal(await pix('#fullCanvas'),original);await release();assert.equal(await pix('#fullCanvas'),result);
 if(mobile){await press('#fullCanvas');await release();await press('#fullCanvas');await release();await p.waitForFunction(()=>fullZoomed);await p.locator('#fullZoom').click()}
 await p.locator('#fullZoom').click();assert.equal(await p.locator('#fullZoom').getAttribute('aria-pressed'),'true');await p.locator('#fullZoom').click();await p.locator('#closeFull').click();
 if(mobile)await p.locator('[data-dock-step="0"]').click();await p.locator('#purpose').fill('Teks dapat dipilih');await p.locator('#purpose').selectText();assert.equal(await p.locator('#purpose').evaluate(e=>e.selectionEnd-e.selectionStart), 'Teks dapat dipilih'.length);assert.notEqual(await p.locator('#purpose').evaluate(e=>getComputedStyle(e).userSelect),'none');
 if(w===390)await p.screenshot({path:'/tmp/markvacy-hold-after.png'});assert.deepEqual(errors,[]);console.log('PASS hold, release, move, cancel, keyboard, full preview and zoom',w,h,dark);await p.close();
}}finally{await browser.close();await new Promise(r=>server.close(r))}
