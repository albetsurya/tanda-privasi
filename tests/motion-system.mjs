import {chromium} from 'playwright';
import assert from 'node:assert/strict';
import {createServer} from 'node:http';
import {readFileSync} from 'node:fs';
import {join} from 'node:path';
const root=process.env.TANDA_TEST_SITE||process.cwd();
const server=createServer((req,res)=>{try{const p=new URL(req.url,'http://localhost').pathname,f=p==='/app'?'index.html':p.slice(1);res.setHeader('Content-Type',f.endsWith('.svg')?'image/svg+xml':f.endsWith('.png')?'image/png':f.endsWith('.json')?'application/json':f.endsWith('.mjs')?'application/javascript':'text/html');res.end(readFileSync(join(root,f)))}catch{res.statusCode=404;res.end()}});
await new Promise(r=>server.listen(0,'127.0.0.1',r));
const browser=await chromium.launch({executablePath:process.env.CHROMIUM_PATH,args:['--no-sandbox','--disable-dev-shm-usage']});
try{
 for(const [width,height,dark,reduced] of [[390,844,false,false],[320,568,true,false],[430,932,true,true]]){
  const p=await browser.newPage({viewport:{width,height},hasTouch:true,isMobile:true,colorScheme:dark?'dark':'light',reducedMotion:reduced?'reduce':'no-preference'});
  await p.addInitScript(()=>{window.__motionExits=[];document.addEventListener('transitionrun',e=>{if(e.target instanceof HTMLDialogElement&&!e.target.open&&['opacity','translate','scale','display','overlay'].includes(e.propertyName))window.__motionExits.push({id:e.target.id,property:e.propertyName,time:performance.now()})},true)});
  const errors=[];p.on('pageerror',e=>errors.push(e.message));await p.goto('http://127.0.0.1:'+server.address().port+'/app');
  await p.locator('#libraryDialog').waitFor();
  assert.equal(await p.evaluate(()=>document.querySelectorAll('dialog:not([data-motion-kind])').length),0,'all dialogs classified');
  const info=id=>p.locator(id).evaluate(d=>({open:d.open,kind:d.dataset.motionKind,opacity:getComputedStyle(d).opacity,display:getComputedStyle(d).display,pointer:getComputedStyle(d).pointerEvents,animations:[...d.getAnimations(),...(d.id==='sourceSheet'?d.querySelector('.source-card').getAnimations():[])].map(a=>({name:a.animationName??a.transitionProperty,state:a.playState,duration:a.effect?.getTiming().duration}))}));
  async function settle(id){await p.waitForFunction(id=>document.querySelector(id).getAnimations().filter(a=>a.effect?.target===document.querySelector(id)).every(a=>a.playState==='finished'||a.playState==='idle'),id)}
  async function opened(id,kind){const a=await info(id);assert.equal(a.open,true,id);assert.equal(a.kind,kind);if(reduced)assert.equal(a.animations.length,0,id);else assert.ok(a.animations.some(x=>x.state==='running'&&Number(x.duration)>0),JSON.stringify(a));await settle(id);assert.equal(await p.locator(id).evaluate(d=>getComputedStyle(d).opacity),'1',id)}
  async function closed(id){const a=await info(id);assert.equal(a.open,false,id+' logical dismiss');if(reduced)assert.equal(a.animations.length,0,id);else {assert.equal(a.pointer,'none',id+' no input interception');if(!a.animations.some(x=>x.state==='running')){await p.waitForTimeout(40);assert.ok(await p.evaluate(id=>window.__motionExits.some(e=>e.id===id.slice(1)&&performance.now()-e.time<1200),id),JSON.stringify(a))}}await p.locator(id).waitFor({state:'hidden'})}
  // Real anchored menu from the collection. A native close must release focus and pointer handling immediately.
  await p.locator('#libraryMore').click();await opened('#libraryMenu','popover');
  await p.evaluate(()=>backAction());await closed('#libraryMenu');
  await p.locator('#emptyFolderNew').click();await opened('#sourceSheet','sheet');
  await p.locator('#sourceNewFolder').click();await opened('#newFolderDialog','alert');
  await p.locator('#cancelNewFolder').click();await closed('#newFolderDialog');
  await p.locator('#emptyFolderNew').click();await opened('#sourceSheet','sheet');await p.locator('#sourceScan').click();await opened('#scanDialog','immersive');await p.locator('#closeScan').click();await closed('#scanDialog');
  // Navigate to the existing fictitious preview, then test the editor surfaces.
  await p.locator('#libraryMore').click();await p.locator('#menuSample').click();await p.locator('#editorTop').waitFor();await p.locator('#libraryDialog').waitFor({state:'hidden'});
  await p.locator('#editorBack').click();await opened('#appConfirm','alert');await p.locator('#confirmCancel').click();await closed('#appConfirm');
  await p.locator('#saveEditor').click();await opened('#saveDialog','sheet');await p.locator('#cancelSave').click();await closed('#saveDialog');
  await p.locator('[data-dock-step="0"]').click();await p.waitForFunction(()=>Math.abs(targetHeight()-document.querySelector('#settingsSheet').getBoundingClientRect().height)<1);
  await p.locator('#purposePresetPicker').click();await opened('#choiceDialog','popover');
  await p.locator('#choiceClose').click();await closed('#choiceDialog');
  await p.locator('#datePicker').click();await opened('#calendarDialog','picker');
  await p.locator('#calendarNext').click();
  const cal=await p.locator('#calendarDays').evaluate(d=>d.getAnimations().length);assert.equal(cal>0,!reduced,'calendar next animation');
  await p.locator('#calendarClose').click();await closed('#calendarDialog');
  await p.locator('[data-dock-step="0"]').click();await p.waitForFunction(()=>document.querySelector('#settingsSheet').inert);
  await p.locator('#expand').click();await opened('#fullPreview','immersive');
  await p.locator('#closeFull').click();await closed('#fullPreview');
  await p.locator('#cropOpen').click();await opened('#cropDialog','immersive');
  await p.locator('#cropCancel').click();await closed('#cropDialog');
  await p.locator('#editorMore').click();await opened('#editorMenu','popover');
  await p.evaluate(()=>backAction());await closed('#editorMenu');
  // Press feedback doesn't alter layout or dispatch extra actions.
  const box=await p.locator('#expand').boundingBox();await p.mouse.move(box.x+box.width/2,box.y+box.height/2);await p.mouse.down();
  await p.waitForTimeout(110);
  const pressed=await p.locator('#expand').evaluate(b=>({marked:b.hasAttribute('data-motion-pressed'),matrix:getComputedStyle(b).transform}));
  assert.equal(pressed.marked,!reduced);if(!reduced)assert.match(pressed.matrix,/matrix\(0\.9/);else assert.equal(pressed.matrix,'none');
  await p.mouse.move(box.x-80,box.y+box.height/2);await p.mouse.up();await p.waitForTimeout(250);
  assert.equal(await p.locator('#expand').evaluate(b=>b.hasAttribute('data-motion-pressed')),false);
  // New document, three synthetic images to test real touch, resisted boundary and optional motion.
  const images=await p.evaluate(()=>['#00694f','#8754af','#3464af'].map(color=>{const c=document.createElement('canvas');c.width=800;c.height=500;const x=c.getContext('2d');x.fillStyle=color;x.fillRect(0,0,800,500);return c.toDataURL().split(',')[1]}));
  await p.locator('#photos').setInputFiles(images.map((s,i)=>({name:'sample'+i+'.png',mimeType:'image/png',buffer:Buffer.from(s,'base64')})));
  await p.waitForFunction(()=>hasImage&&!busy&&pageTotal()===3);
  const cdp=await p.context().newCDPSession(p),b=await p.locator('#preview').boundingBox(),xy={x:Math.round(b.x+b.width/2),y:Math.round(b.y+b.height/2)};
  await cdp.send('Input.dispatchTouchEvent',{type:'touchStart',touchPoints:[xy]});await cdp.send('Input.dispatchTouchEvent',{type:'touchMove',touchPoints:[{x:xy.x-80,y:xy.y}]});
  assert.equal(await p.evaluate(()=>pagePosition()),1,'no page change before release');
  const pan=await p.locator('#preview').evaluate(c=>parseFloat(c.style.translate)||0);if(reduced)assert.equal(pan,0);else assert.ok(Math.abs(pan+80)<3,'one-to-one tracking: '+pan);
  await cdp.send('Input.dispatchTouchEvent',{type:'touchEnd',touchPoints:[]});await p.waitForFunction(()=>!busy&&pagePosition()===2);
  await p.waitForFunction(()=>!document.querySelector('#preview').style.translate);
  assert.deepEqual(errors,[]);
  console.log('PASS 24 classified dialogs, real open/close, anchored options, calendar, press/release, multi-page interactive swipe and reduced motion',width,height,dark,reduced);
  await p.close();
 }
}finally{await browser.close();await new Promise(r=>server.close(r))}
