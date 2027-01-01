import {chromium} from 'playwright';
import {createServer} from 'node:http';
import {readFileSync} from 'node:fs';
import {join} from 'node:path';
import assert from 'node:assert/strict';
const root=process.cwd(),baseline=process.env.MARKVACY_BASELINE;
const server=createServer((req,res)=>{try{const p=new URL(req.url,'http://localhost').pathname,f=p==='/app'||p==='/base'?'index.html':p.slice(1);res.setHeader('Content-Type',f.endsWith('.svg')?'image/svg+xml':f.endsWith('.json')?'application/json':f.endsWith('.mjs')?'application/javascript':'text/html');res.end(readFileSync(p==='/base'&&baseline?baseline:join(root,f)))}catch{res.statusCode=404;res.end()}});
await new Promise(r=>server.listen(0,'127.0.0.1',r));const url='http://127.0.0.1:'+server.address().port;
const browser=await chromium.launch({executablePath:process.env.CHROMIUM_PATH,args:['--no-sandbox','--disable-dev-shm-usage']});
const summarize=values=>{const a=[...values].sort((a,b)=>a-b);return {frames:a.length,p95:+(a[Math.floor((a.length-1)*.95)]||0).toFixed(1),over25:a.filter(n=>n>25).length,max:+(a.at(-1)||0).toFixed(1)}};
async function setup(path,rate,fallback=false){
 const p=await browser.newPage({viewport:{width:390,height:844},isMobile:true,hasTouch:true,colorScheme:'dark'});
 if(fallback)await p.addInitScript(()=>{Object.defineProperty(window,'OffscreenCanvas',{value:undefined,configurable:true})});
 const cdp=await p.context().newCDPSession(p);await cdp.send('Performance.enable');await cdp.send('Emulation.setCPUThrottlingRate',{rate});
 const errors=[];p.on('pageerror',e=>errors.push(e.message));await p.goto(url+path);await p.locator('#libraryDialog').waitFor();
 await p.evaluate(async()=>{const c=document.createElement('canvas');c.width=2000;c.height=1500;const x=c.getContext('2d');x.fillStyle='#eee';x.fillRect(0,0,2000,1500);x.font='80px sans-serif';for(let i=0;i<16;i++)x.fillText('SYNTHETIC PAGE '+i,40,100+i*80);const b=await canvasBlob(c,'image/png');for(let j=0;j<8;j++){await dbOp('readwrite','add',{kind:'folder',id:'f'+j,name:'Folder '+j,created:Date.now()});for(let i=0;i<(j===0?12:3);i++)await dbOp('readwrite','add',{kind:'doc',id:'d'+j+'-'+i,folder:'f'+j,name:'Uji '+j+' '+i,created:Date.now(),pages:[b],size:b.size,baked:false})}});
 await p.reload();await p.locator('.folder-card').first().waitFor();await p.waitForTimeout(750);
 return {p,cdp,errors};
}
const metricMap=async c=>Object.fromEntries((await c.send('Performance.getMetrics')).metrics.map(x=>[x.name,x.value]));
async function measure(p,cdp,action,ms=700){
 const before=await metricMap(cdp);
 const frames=await p.evaluate(async ({action,ms})=>{const frames=[];let start=performance.now(),last=start;return new Promise(resolve=>{function f(t){const gap=t-last;if(gap>0)frames.push(gap);last=t;if(t-start<ms)requestAnimationFrame(f);else resolve(frames)}requestAnimationFrame(f);document.querySelector(action).click()})},{action,ms});
 const after=await metricMap(cdp);return {...summarize(frames),layout:after.LayoutCount-before.LayoutCount,recalc:after.RecalcStyleCount-before.RecalcStyleCount,taskMs:Math.round((after.TaskDuration-before.TaskDuration)*1000)};
}
try{
 for(const [label,path] of [...(baseline?[['baseline','/base']]:[]),['candidate','/app']]){
  const {p,cdp,errors}=await setup(path,4);
  const samples={};
  for(const [key,action] of [['add-open','#folderNew'],['add-close','#sourceCancel'],['pdf-open','#rootPdf'],['pdf-close','#docFormCancel'],['scan-open','#rootScan'],['scan-close','#closeScan'],['menu-open','#libraryMore'],['menu-close','#closeLibraryMenu'],['folder-open','.folder-card[data-id="f0"]']])samples[key]=await measure(p,cdp,action);
  await p.waitForFunction(()=>document.querySelectorAll('.lib-icon[data-ready=true]').length>=2);
  if(label==='candidate'){assert.ok(await p.evaluate(()=>!!thumbWorker&&!thumbWorkerUnavailable),'thumbnail worker actually ran')}
  samples['folder-back']=await measure(p,cdp,'#libraryBack');
  await p.locator('#libraryMore').click();await p.locator('#menuSample').click();await p.locator('#editorTop').waitFor();await p.locator('#libraryDialog').waitFor({state:'hidden'});
  for(const [key,action] of [['inspector-open','[data-dock-step="0"]'],['inspector-close','[data-dock-step="0"]']])samples[key]=await measure(p,cdp,action,850);
  assert.equal(await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),true);assert.deepEqual(errors,[]);
  console.log(JSON.stringify({label,cpuThrottle:4,samples}));
  await p.close();
 }
 const {p,errors}=await setup('/app',1,true);
 await p.locator('.folder-card[data-id="f0"]').click();
 await p.waitForFunction(()=>document.querySelectorAll('.lib-icon[data-ready=true]').length>=2);
 assert.ok(await p.evaluate(()=>thumbWorker===null),'old WebView thumbnail fallback');
 assert.deepEqual(errors,[]);await p.close();
 console.log('PASS thumbnail fallback with OffscreenCanvas unavailable');
}finally{await browser.close();await new Promise(r=>server.close(r))}
