import {chromium} from 'playwright';
import assert from 'node:assert/strict';
import {createServer} from 'node:http';
import {readFileSync} from 'node:fs';
import {join} from 'node:path';
const root=process.env.TANDA_TEST_SITE||process.cwd();
const server=createServer((req,res)=>{try{const p=new URL(req.url,'http://localhost').pathname,f=p==='/app'?'index.html':p.slice(1);res.setHeader('Content-Type',f.endsWith('.svg')?'image/svg+xml':f.endsWith('.png')?'image/png':'text/html');res.end(readFileSync(join(root,f)))}catch{res.statusCode=404;res.end()}});
await new Promise(r=>server.listen(0,'127.0.0.1',r));
const browser=await chromium.launch({executablePath:process.env.CHROMIUM_PATH,args:['--no-sandbox','--disable-dev-shm-usage']});
try{for(const [width,height,theme,count] of [[320,568,'light',5],[390,844,'dark',20]]){
 const p=await browser.newPage({viewport:{width,height},isMobile:true,hasTouch:true,colorScheme:theme,reducedMotion:'reduce'}),errors=[];
 p.on('pageerror',e=>errors.push(e.message));await p.goto('http://127.0.0.1:'+server.address().port+'/app');
 const large=await p.evaluate(async count=>{
  const canvas=document.createElement('canvas');canvas.width=2400;canvas.height=1600;const x=canvas.getContext('2d');x.fillStyle='#333';x.fillRect(0,0,2400,1600);x.fillStyle='#eee';x.fillRect(130,130,2140,1340);x.font='80px sans-serif';x.fillStyle='#111';x.fillText('SYNTHETIC DOCUMENT',220,300);const f=new Uint8Array(await(await canvasBlob(canvas,'image/png')).arrayBuffer());
  canvas.width=320;canvas.height=240;x.fillStyle='#eee';x.fillRect(0,0,320,240);x.fillStyle='#333';x.fillText('TEST',10,60);const page=await canvasBlob(canvas,'image/png'),pages=Array(count).fill(page),sz=Array.from({length:count},()=>[240,180]);await dbOp('readwrite','add',{kind:'folder',id:'testfolder',name:'Progress fixture',created:Date.now()});await dbOp('readwrite','add',{kind:'doc',id:'testdoc',folder:'testfolder',name:'Synthetic pages',created:Date.now(),revision:'initial',pages,pageSizes:sz,size:page.size*count,baked:false});return Array.from(f)
 },count);
 await p.reload();
 await p.evaluate(()=>{window.trace=[];const meter=updateWorkMeter,read=ptRead,mutate=mutateDocs,enc=canvasBlob,decode=decodePhoto;updateWorkMeter=(...args)=>{meter(...args);if(args[0].id==='importProgress')trace.push({done:args[0].value,total:args[0].max,status:args[3]})};ptRead=async(...args)=>{await new Promise(r=>setTimeout(r,200));return read(...args)};mutateDocs=async(...args)=>{await new Promise(r=>setTimeout(r,350));return mutate(...args)};window.failEncode=false;canvasBlob=async(...args)=>{await new Promise(r=>setTimeout(r,220));if(failEncode)throw Error('Synthetic encoding failure');return enc(...args)};decodePhoto=async(...args)=>{await new Promise(r=>setTimeout(r,220));return decode(...args)}});
 const open=()=>p.locator('#importDialog').waitFor(),closed=()=>p.locator('#importDialog').waitFor({state:'hidden'});
 await p.locator('#folderNew').click();await p.locator('#sourceScan').click();await p.locator('#scanGallery').setInputFiles({name:'synthetic.png',mimeType:'image/png',buffer:Buffer.from(large)});await p.locator('#scanTransform:not(:disabled)').waitFor();
 await p.evaluate(()=>trace=[]);
 await p.locator('#scanTransform').click();await open();
 assert.match(await p.locator('#importWorkTitle').textContent(),/perspektif/);
 assert.equal(await p.locator('#closeScan').isDisabled(),true);
 assert.equal(await p.evaluate(()=>window.__tandaCloseTop()),true);
 await closed();await p.locator('#scanAdd:not(:disabled)').waitFor();
 const perspective=await p.evaluate(()=>trace);
 assert.ok(perspective.some(x=>x.done>1&&x.done<=2&&/perspektif/.test(x.status)),'real row checkpoint');
 assert.deepEqual([perspective[0].done,perspective.at(-1).done,perspective.at(-1).total],[0,3,3]);
 assert.ok(perspective.every((x,i)=>!i||x.done>=perspective[i-1].done),'monotonic progress');
 assert.equal(await p.locator('#cropOverlay').isVisible(),false);
 await p.evaluate(()=>{trace=[];failEncode=true});await p.locator('#scanAdd').click();await open();await closed();await p.locator('#scanAdd:not(:disabled)').waitFor();
 assert.match(await p.locator('#scanHint').textContent(),/Synthetic encoding failure/);
 assert.equal(await p.evaluate(()=>scanPages.length),0);
 assert.notEqual(await p.evaluate(()=>trace.at(-1).done),await p.evaluate(()=>trace.at(-1).total));
 await p.evaluate(()=>{trace=[];failEncode=false});await p.locator('#scanAdd').click();await open();await closed();await p.locator('#scanFinish:not(:disabled)').waitFor();assert.equal(await p.evaluate(()=>scanPages.length),1);
 await p.locator('#closeScan').click();await p.locator('#confirmAction').click();await p.locator('#scanDialog').waitFor({state:'hidden'});
 await p.getByRole('button',{name:'Progress fixture 1 dokumen'}).click();
 const openManager=async()=>{await p.getByRole('button',{name:'Edit Synthetic pages',exact:true}).click({button:'right'});await p.locator('#docActionsList [data-action=pages]').click();await p.locator('#pageToolsDialog').waitFor();await closed()};
 await openManager();
 await p.evaluate(()=>trace=[]);await p.getByRole('button',{name:'Putar 90° halaman 1',exact:true}).click();await open();assert.equal(await p.locator('#ptClose').isDisabled(),true);await closed();await p.waitForFunction(()=>!ptBusy);assert.deepEqual(await p.evaluate(()=>[...new Set(trace.map(x=>x.done))]),[0,1,2,3]);assert.equal(await p.evaluate(()=>ptDirty),true);
 await p.evaluate(()=>trace=[]);await p.locator('#ptSave').click();await open();await p.waitForFunction(()=>document.getElementById('importProgress').value===2);
 assert.equal(await p.evaluate(async()=> (await dbOp('readonly','get','testdoc')).revision),'initial');await p.screenshot({path:'/tmp/scan-page-progress-'+theme+'.png'});await closed();await p.locator('#pageToolsDialog').waitFor({state:'hidden'});
 assert.equal(await p.evaluate(async()=> (await dbOp('readonly','get','testdoc')).pages.length),count);
 assert.deepEqual(await p.evaluate(()=>[...new Set(trace.map(x=>x.done))]),[0,1,2,3]);
 await openManager();await p.getByRole('checkbox',{name:'Pilih halaman 1',exact:true}).check();await p.getByRole('checkbox',{name:'Pilih halaman 2',exact:true}).check();await p.evaluate(()=>trace=[]);await p.locator('#ptSplit').click();await p.locator('#confirmAction').click();await open();await closed();await p.waitForFunction(()=>!ptBusy);
 assert.equal(await p.evaluate(async()=> (await dbOp('readonly','getAll')).filter(x=>x.kind==='doc').length),2);assert.deepEqual(await p.evaluate(()=>[...new Set(trace.map(x=>x.done))]),[0,1,2,3]);assert.equal(await p.evaluate(async()=> (await dbOp('readonly','get','testdoc')).pages.length),count);
 assert.deepEqual(errors,[]);console.log('PASS real scanner perspective, retry, phase progress and atomic page save/split',width,theme,count);await p.close()
}}finally{await browser.close();await new Promise(r=>server.close(r))}
