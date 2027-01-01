import {chromium} from 'playwright';
import assert from 'node:assert/strict';
import {createServer} from 'node:http';
import {readFileSync} from 'node:fs';
import {join} from 'node:path';
const root=process.env.TANDA_TEST_SITE||process.cwd();
const server=createServer((req,res)=>{try{const p=new URL(req.url,'http://localhost').pathname,f=p==='/app'?'index.html':p.slice(1);res.setHeader('Content-Type',f.endsWith('.svg')?'image/svg+xml':f.endsWith('.json')?'application/json':f.endsWith('.mjs')?'application/javascript':'text/html');res.end(readFileSync(join(root,f)))}catch{res.statusCode=404;res.end()}});
await new Promise(r=>server.listen(0,'127.0.0.1',r));
const browser=await chromium.launch({executablePath:process.env.CHROMIUM_PATH,args:['--no-sandbox','--disable-dev-shm-usage']});
const url='http://127.0.0.1:'+server.address().port+'/app';
const seed=async p=>{
 await p.evaluate(async()=>{
  const c=document.createElement('canvas');c.width=320;c.height=220;c.getContext('2d').fillRect(0,0,320,220);const b=await canvasBlob(c,'image/png');
  for(let j=0;j<4;j++){await dbOp('readwrite','add',{kind:'folder',id:'f'+j,name:['A Kosong','B Satu','C Dua','D Banyak'][j],created:Date.now()});for(let i=0;i<(j===3?5:j);i++)await dbOp('readwrite','add',{kind:'doc',id:'d'+j+i,folder:'f'+j,name:'Uji '+j+i,created:Date.now(),pages:[b],size:b.size,baked:false})}
 });
 await p.reload();await p.locator('.folder-card').first().waitFor();
};
try{
 for(const [w,h,theme,reduced] of [[390,844,'dark',false],[320,568,'light',false],[430,932,'light',true]]){
  const p=await browser.newPage({viewport:{width:w,height:h},isMobile:true,hasTouch:true,colorScheme:theme,reducedMotion:reduced?'reduce':'no-preference'});
  const errors=[];p.on('pageerror',e=>errors.push(e.message));await p.goto(url);await p.locator('#libraryDialog').waitFor();await seed(p);
  const cards=p.locator('.folder-card');assert.equal(await cards.count(),4);
  assert.deepEqual(await cards.evaluateAll(cs=>cs.map(c=>c.querySelectorAll('.folder-paper').length)),[0,1,2,3]);
  if(!reduced)assert.ok(await p.evaluate(()=>{const c=document.querySelectorAll('.folder-card')[1];if(!c.hasAttribute('data-arriving'))animateFolderArt();return c.querySelector('.folder-paper').getAnimations().some(a=>a.playState==='running'||a.pending)}),'folder artwork arrives with collection');
  const info=id=>p.locator(id).evaluate(d=>({open:d.open,animations:[...d.getAnimations(),...(d.id==='sourceSheet'?d.querySelector('.source-card').getAnimations():[])].filter(a=>a.playState==='running').length,height:d.offsetHeight,children:d.children.length,opacity:getComputedStyle(d).opacity,visibility:getComputedStyle(d).visibility,rect:d.getBoundingClientRect().toJSON()}));
  async function settle(id){await p.waitForFunction(id=>{const d=document.querySelector(id);return [...d.getAnimations(),...(d.id==='sourceSheet'?d.querySelector('.source-card').getAnimations():[])].every(a=>a.playState!=='running')},id)}
  async function active(id){const d=await info(id);assert.equal(d.open,true);assert.equal(d.animations>0,!reduced,JSON.stringify(d));assert.equal(d.opacity,'1','surface stays opaque while moving');if(id==='#sourceSheet')assert.equal(await p.locator('#sourceSheet .source-card').evaluate(e=>getComputedStyle(e).opacity),'1','anchored create menu does not fade');await settle(id)}
  async function exit(id,close){const before=await info(id);await close();const d=await info(id);assert.equal(d.open,false);if(!reduced){assert.equal(d.visibility,'visible','not hidden during exit');assert.ok(d.animations>0,'real exit '+id);assert.ok(Math.abs(d.height-before.height)<3,'preserves measured layout '+id+' '+d.height+' / '+before.height)}await p.locator(id).waitFor({state:'hidden'})}
  // Source sheet, PDF form, and scanner from their actual workspace entry points.
  await settle('#libraryDialog');const fab=await p.locator('#folderNew').boundingBox();await p.locator('#folderNew').click();await active('#sourceSheet');const sh=await info('#sourceSheet');assert.ok(sh.rect.bottom>h-30,'sheet anchored at bottom');
  const closeFab=await p.locator('#sourceCancel').boundingBox();assert.ok(Math.abs(fab.x-closeFab.x)<2&&Math.abs(fab.y-closeFab.y)<2&&fab.width===closeFab.width,'close FAB matches original '+JSON.stringify({fab,closeFab}));
  await p.waitForFunction(()=>document.querySelector('#sourceCancel svg').getAnimations().every(a=>a.playState!=='running'));
  assert.match(await p.locator('#sourceCancel svg').evaluate(e=>getComputedStyle(e).transform),/matrix\(0\.707/);
  assert.equal(await p.locator('#folderNew').getAttribute('aria-expanded'),'true');if(w===390)await p.screenshot({path:'/tmp/markvacy-fab-open.png'});
  await exit('#sourceSheet',()=>p.locator('#sourceCancel').click());await p.waitForFunction(()=>document.querySelector('#folderNew').getAttribute('aria-expanded')==='false');assert.equal(await p.locator('#folderNew').getAttribute('aria-expanded'),'false');
  await p.locator('#rootPdf').click();await active('#docForm');assert.equal(await p.locator('#docForm').getAttribute('data-motion-kind'),'sheet');const count=await p.locator('#docFields input').count();assert.ok(count>1);
  await exit('#docForm',()=>p.locator('#docFormCancel').click());
  await p.locator('#rootScan').click();await active('#scanDialog');await exit('#scanDialog',()=>p.locator('#closeScan').click());
  await p.locator('#libraryMore').click();await active('#libraryMenu');const anchor=await p.locator('#libraryMore').boundingBox(),menu=await p.locator('#libraryMenu').boundingBox();
  assert.ok(menu.x+menu.width<=w-8&&menu.y>=anchor.y+anchor.height-2,'popover aligned below trigger');
  await exit('#libraryMenu',()=>p.evaluate(()=>backAction()));
  await p.locator('#libraryMore').click();await p.evaluate(()=>{backAction();$('libraryMore').click()});await p.waitForFunction(()=>document.querySelector('#libraryMenu').open);await settle('#libraryMenu');assert.equal(await p.locator('#libraryMore').getAttribute('aria-expanded'),'true');await exit('#libraryMenu',()=>p.evaluate(()=>backAction()));
  // Real touch hold on a nonempty folder: no system selection, exact row stays selected.
  const filled=cards.nth(1);await filled.scrollIntoViewIfNeeded();const b=await filled.boundingBox();const cdp=await p.context().newCDPSession(p);const point={x:Math.round(b.x+b.width/2),y:Math.round(b.y+b.height/2)};
  await cdp.send('Input.dispatchTouchEvent',{type:'touchStart',touchPoints:[point]});await p.waitForTimeout(w===390?1550:520);
  assert.equal(await filled.getAttribute('aria-pressed'),'true');assert.ok(await p.locator('#selectionDock').isVisible());
  assert.equal(await filled.evaluate(e=>getComputedStyle(e.querySelector('strong')).userSelect),'none');assert.equal(await p.evaluate(()=>getSelection().toString()),'');
  if(!reduced)assert.notEqual(await filled.locator('.folder-paper').evaluate(e=>getComputedStyle(e).translate),'0px');
  await cdp.send('Input.dispatchTouchEvent',{type:'touchEnd',touchPoints:[]});
  assert.equal(await p.locator('#libraryDialog').getAttribute('data-level'),'root');assert.equal(await filled.getAttribute('aria-pressed'),'true','release keeps selection');
  assert.ok(await p.locator('#selectionDock [data-action=delete]').isDisabled(),'nonempty folder protected');
  await p.locator('#selectAll').click();assert.equal(await p.locator('#libraryTitle').textContent(),'4 folder dipilih');
  assert.ok(await p.locator('#selectionDock [data-action=rename]').isDisabled());
  await p.locator('#selectAll').click();assert.equal(await p.locator('#libraryTitle').textContent(),'0 folder dipilih');
  await p.locator('.folder-card[data-id=f1]').click();assert.equal(await p.locator('.folder-card[data-id=f1]').getAttribute('aria-pressed'),'true');
  if(w===390)await p.screenshot({path:'/tmp/markvacy-folder-selected.png'});
  await p.locator('#selectionDock [data-action=rename]').click();await p.locator('#docField-name').fill('B Arsip Baru');await p.locator('#docFormConfirm').click();
  await p.getByRole('button',{name:'B Arsip Baru 1 dokumen'}).waitFor();assert.equal(await p.evaluate(async()=> (await dbOp('readonly','get','f1')).name),'B Arsip Baru');
  await p.locator('#libraryMore').click();await p.locator('#menuSelect').click();await cards.first().click();assert.ok(await p.locator('#selectionDock [data-action=delete]').isEnabled());
  await p.locator('#selectionDock [data-action=delete]').click();await p.locator('#confirmAction').click();await p.waitForFunction(()=>document.querySelectorAll('.folder-card').length===3);
  assert.equal(await p.evaluate(()=>dbOp('readonly','get','f0')),undefined);assert.ok(await p.evaluate(()=>dbOp('readonly','get','d10')));
  await p.getByRole('button',{name:'B Arsip Baru 1 dokumen'}).click();await p.locator('#libraryDialog[data-level=folder]').waitFor();if(!reduced)assert.ok(await p.locator('.folder-flight').count()>0,'decorative art travels as folder opens');
  await p.locator('#libraryBack').click();await p.locator('#libraryDialog[data-level=root]').waitFor();assert.equal(await p.locator('.folder-flight').count(),0);
  await p.locator('#libraryMore').click();await p.locator('#menuLayout').click();await p.locator('input[name=layout][value=grid]').check();await p.locator('#docFormConfirm').click();await p.locator('#savedList[data-layout=grid]').waitFor();
  assert.equal(await p.locator('#savedList').evaluate(e=>getComputedStyle(e).gridTemplateColumns.split(' ').length),2);
  await p.waitForTimeout(450);
  const geometry=await cards.evaluateAll(cs=>cs.map(c=>{const v=c.querySelector('.folder-visual'),r=v.getBoundingClientRect(),backTop=r.top+r.height*.28;return {count:v.dataset.papers,overflow:getComputedStyle(v).overflow,papers:[...v.querySelectorAll('.folder-paper')].map(e=>({top:e.getBoundingClientRect().top,left:e.getBoundingClientRect().left,right:e.getBoundingClientRect().right,visible:e.getBoundingClientRect().top<backTop-4})),x:r.left,right:r.right}}));
  for(const g of geometry){assert.equal(g.overflow,'visible');for(const paper of g.papers){assert.ok(paper.visible,'paper protrudes above folder back');assert.ok(paper.left>=g.x-2&&paper.right<=g.right+2,'paper fits horizontally')}}
  if(w===390)await p.screenshot({path:'/tmp/markvacy-paper-grid.png'});
  assert.ok(await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));assert.deepEqual(errors,[]);
  console.log('PASS workspace source, PDF, scan, popover geometry at entry and exit, folder artwork, true long-press selection, multi-select, rename and protected delete, grid, reduced motion',w,h,theme,reduced);
  await p.close();
 }
 // Exercise the explicit compatibility exit path in a browser without discrete top-layer detection.
 const p=await browser.newPage({viewport:{width:390,height:844},hasTouch:true,isMobile:true});
 await p.addInitScript(()=>{const supports=CSS.supports.bind(CSS);CSS.supports=(a,b)=>a==='transition-behavior'?false:supports(a,b)});
 await p.goto(url);await p.locator('#folderNew').click();await p.waitForTimeout(370);await p.locator('#sourceCancel').click();
 assert.ok(await p.locator('#sourceSheet').evaluate(d=>d.hasAttribute('data-legacy-closing')&&d.open));await p.locator('#sourceSheet').waitFor({state:'hidden'});
 await p.locator('#rootScan').click();await p.waitForTimeout(370);await p.locator('#closeScan').click();assert.ok(await p.locator('#scanDialog').evaluate(d=>d.hasAttribute('data-legacy-closing')&&d.open));await p.locator('#scanDialog').waitFor({state:'hidden'});
 console.log('PASS simulated old WebView explicit sheet and scan dismiss animation');await p.close();
}finally{await browser.close();await new Promise(r=>server.close(r))}
