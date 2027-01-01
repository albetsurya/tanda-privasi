import {chromium} from 'playwright';
import {createServer} from 'node:http';
import {readFileSync} from 'node:fs';
import {join} from 'node:path';
import assert from 'node:assert/strict';
const baseline=process.env.MARKVACY_BASELINE,root=process.cwd();
const server=createServer((req,res)=>{try{const u=new URL(req.url,'http://localhost').pathname,f=u==='/app'||u==='/base'?'index.html':u.slice(1);res.setHeader('Content-Type',f.endsWith('.svg')?'image/svg+xml':f.endsWith('.json')?'application/json':f.endsWith('.mjs')?'application/javascript':'text/html');res.end(readFileSync(u==='/base'&&baseline?baseline:join(root,f)))}catch{res.statusCode=404;res.end()}});
await new Promise(r=>server.listen(0,'127.0.0.1',r));
const url='http://127.0.0.1:'+server.address().port;
const browser=await chromium.launch({executablePath:process.env.CHROMIUM_PATH,args:['--no-sandbox','--disable-dev-shm-usage']});
async function setup(path,theme='dark',native=true,reduced=false,rate=1){
 const p=await browser.newPage({viewport:{width:411,height:857},deviceScaleFactor:2.625,isMobile:true,hasTouch:true,colorScheme:theme,reducedMotion:reduced?'reduce':'no-preference'});
 if(native)await p.addInitScript(()=>{window.AndroidBridge={getAppVersion:()=> '1.0.16',getSystemTheme:()=>matchMedia('(prefers-color-scheme: dark)').matches?'dark':'light'}});
 const errors=[];p.on('pageerror',e=>errors.push(e.message));
 const cdp=await p.context().newCDPSession(p);await cdp.send('Performance.enable');await cdp.send('Emulation.setCPUThrottlingRate',{rate});
 await p.goto(url+path);await p.locator('#libraryDialog').waitFor();await p.evaluate(async()=>{await dbOp('readwrite','add',{kind:'folder',id:'sample',name:'Folder contoh',created:Date.now()});await listLibrary()});
 await p.locator('.folder-card').waitFor();await p.waitForTimeout(700);return {p,cdp,errors};
}
const metrics=async c=>Object.fromEntries((await c.send('Performance.getMetrics')).metrics.map(x=>[x.name,x.value]));
async function measure(p,cdp,action){
 const before=await metrics(cdp);
 const gaps=await p.evaluate(action=>new Promise(resolve=>{const gaps=[],start=performance.now();let last=start;function tick(t){if(t>last)gaps.push(t-last);last=t;t-start<650?requestAnimationFrame(tick):resolve(gaps)}requestAnimationFrame(tick);document.querySelector(action).click()}),action);
 const after=await metrics(cdp);gaps.sort((a,b)=>a-b);return {n:gaps.length,p95:+gaps[Math.floor((gaps.length-1)*.95)].toFixed(1),max:+gaps.at(-1).toFixed(1),over25:gaps.filter(x=>x>25).length,layout:after.LayoutCount-before.LayoutCount,taskMs:Math.round((after.TaskDuration-before.TaskDuration)*1000)};
}
try{
 // Same device geometry, same seeded synthetic collection, same CPU throttle.
 for(const [label,path] of [...(baseline?[['baseline','/base']]:[]),['candidate','/app']]){
  const {p,cdp,errors}=await setup(path,'dark',true,false,4);
  const samples=[];for(let i=0;i<4;i++){samples.push({open:await measure(p,cdp,'#libraryMore'),close:await measure(p,cdp,'#closeLibraryMenu')});}
  assert.deepEqual(errors,[]);console.log(JSON.stringify({label,cpuThrottle:4,samples}));await p.close();
 }
 for(const [theme,native,reduced] of [['dark',true,false],['light',true,false],['dark',true,true],['light',false,false]]){
  const {p,errors}=await setup('/app',theme,native,reduced);
  await p.locator('#libraryMore').click();
  const data=await p.locator('#libraryMenu').evaluate(d=>({open:d.open,native:d.dataset.nativeMotion||'',transition:getComputedStyle(d).transitionProperty,animations:d.getAnimations().map(a=>a.effect?.getKeyframes().map(k=>Object.keys(k))),modal:d.matches(':modal'),parent:d.parentElement.id,inert:$('savedList').inert}));
  if(native){assert.equal(data.modal,false);assert.equal(data.parent,'libraryDialog');assert.equal(data.inert,true);assert.equal(await p.locator('.inline-popover-shield').count(),1)}
  else{assert.equal(data.modal,true);assert.equal(data.inert,false)}
  if(native&&!reduced){assert.equal(data.transition,'none');assert.equal(data.native,'enter');assert.ok(data.animations.some(a=>a.every(k=>k.includes('transform'))));}
  if(reduced||!native)assert.equal(data.native,'');
  await p.waitForTimeout(300);assert.ok(await p.locator('#menuLayout').isVisible());
  await p.screenshot({path:'/tmp/mv-popover-'+theme+'-'+native+'-'+reduced+'.png'});
  if(native){await p.locator('#menuSample').focus();await p.keyboard.press('Tab');assert.equal(await p.evaluate(()=>document.activeElement.id),'menuSelect');}
  await p.mouse.click(5,500);await p.locator('#libraryMenu').waitFor({state:'hidden'});assert.equal(await p.locator('#libraryMore').getAttribute('aria-expanded'),'false');assert.equal(await p.locator('.inline-popover-shield').count(),0);assert.equal(await p.locator('#savedList').evaluate(e=>e.inert),false);
  if(native){
   await p.locator('#libraryMore').click();await p.waitForTimeout(300);const add=await p.locator('#folderNew').boundingBox();await p.mouse.click(add.x+add.width/2,add.y+add.height/2);await p.locator('#libraryMenu').waitFor({state:'hidden'});assert.equal(await p.locator('#sourceSheet').evaluate(d=>d.open),false);
  }
  await p.locator('#libraryMore').click();await p.keyboard.press('Escape');await p.locator('#libraryMenu').waitFor({state:'hidden'});
  await p.locator('#libraryMore').click();await p.locator('#menuTheme').click();await p.locator('#themeDialog').waitFor();if(native)assert.equal(await p.locator('#themeDialog').evaluate(d=>d.matches(':modal')),false);await p.locator('#closeTheme').click();await p.locator('#themeDialog').waitFor({state:'hidden'});
  await p.locator('#libraryMore').click();await p.locator('#menuSample').click();await p.locator('#editorTop').waitFor();await p.locator('#libraryDialog').waitFor({state:'hidden'});await p.locator('#editorMore').click();await p.locator('#editorMenu').waitFor();if(native)assert.equal(await p.locator('#editorMenu').evaluate(d=>d.matches(':modal')),false);await p.evaluate(()=>window.__tandaCloseTop());await p.locator('#editorMenu').waitFor({state:'hidden'});
  await p.locator('[data-dock-step="1"]').click();await p.locator('[data-style-choice="angle"]').click();await p.locator('#densityPicker').click();
  await p.locator('#choiceDialog[data-positioned]').waitFor();await p.getByRole('button',{name:'Rapat',exact:true}).click();assert.equal(await p.locator('#density').inputValue(),'dense');
  assert.deepEqual(errors,[]);assert.ok(await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));
  console.log('PASS popover anchor, focus, outside, Escape, native back, action, theme',theme,native,reduced);await p.close();
 }
}finally{await browser.close();await new Promise(r=>server.close(r))}
