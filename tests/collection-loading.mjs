import {chromium} from 'playwright';
import assert from 'node:assert/strict';
import {createServer} from 'node:http';
import {readFileSync} from 'node:fs';
import {join} from 'node:path';
const base=process.cwd();
const server=createServer((req,res)=>{try{const u=new URL(req.url,'http://localhost'),f=u.pathname==='/app'?'index.html':u.pathname.slice(1);res.setHeader('Content-Type',f.endsWith('.svg')?'image/svg+xml':f.endsWith('.png')?'image/png':f.endsWith('.mjs')?'application/javascript':f.endsWith('.json')?'application/json':'text/html');let b=readFileSync(join(base,f));if(f==='index.html'){const source=b.toString().replace('showLibrary();\n</script>',`
 const dbReal=dbOp;window.collectionTest={reads:0,delay:${Number(u.searchParams.get('delay'))||0},getDelay:0,fail:${u.searchParams.has('fail')}};
 dbOp=async(mode,method,arg)=>{if(method==='getAll'&&mode==='readonly'){collectionTest.reads++;if(collectionTest.delay)await new Promise(r=>setTimeout(r,collectionTest.delay));if(collectionTest.fail)throw Error('Synthetic read failure.')}if(method==='get'&&collectionTest.getDelay)await new Promise(r=>setTimeout(r,collectionTest.getDelay));return dbReal(mode,method,arg)};
 showLibrary();
 </script>`);b=Buffer.from(source)}res.end(b)}catch{res.statusCode=404;res.end()}});
await new Promise(r=>server.listen(0,'127.0.0.1',r));
const browser=await chromium.launch({executablePath:process.env.CHROMIUM_PATH,args:['--no-sandbox','--disable-dev-shm-usage']});
const url='http://127.0.0.1:'+server.address().port+'/app';
try{
 for(const [w,h,theme,reduced] of [[320,568,'light',false],[390,844,'dark',false],[430,932,'dark',true]]){
  const p=await browser.newPage({viewport:{width:w,height:h},isMobile:true,hasTouch:true,colorScheme:theme,reducedMotion:reduced?'reduce':'no-preference'});const errs=[];p.on('pageerror',e=>errs.push(e.message));
  await p.goto(url+'?delay=800');
  await p.locator('#libraryLoadState').waitFor();assert.equal(await p.locator('#libraryLoadMessage').textContent(),'Memuat koleksi…');assert.equal(await p.locator('#libraryEmpty').isVisible(),false);assert.equal(await p.locator('#savedList').getAttribute('aria-busy'),'true');assert.equal(await p.locator('#librarySearch').isDisabled(),true);
  const geometry=await p.evaluate(()=>{const el=$('libraryLoadState').getBoundingClientRect(),b=$('libraryLoadMessage').getBoundingClientRect();return {mid:el.y+el.height/2,label:b.y+b.height/2,h:innerHeight,hasAnim:getComputedStyle($('libraryLoadState').querySelector('.radial-spinner')).animationName}});assert.ok(Math.abs(geometry.mid-geometry.label)<50);assert.equal(geometry.hasAnim,reduced?'none':'operationSpin');
  await p.screenshot({path:'/tmp/collection-loading-'+w+'.png'});
  await p.locator('#libraryEmpty').waitFor();assert.equal(await p.locator('#libraryLoadState').isVisible(),false);assert.equal(await p.locator('#savedList').getAttribute('aria-busy'),'false');
  // Seed only synthetic files; real persisted records and folder navigation.
  await p.evaluate(async()=>{const f={id:'folder-a',kind:'folder',name:'Identitas sintetis',created:1};await dbOp('readwrite','add',f);const c=document.createElement('canvas');c.width=1000;c.height=650;c.getContext('2d').fillRect(10,10,200,150);const b=await canvasBlob(c,'image/png');for(let i=0;i<8;i++)await dbOp('readwrite','add',{id:'doc-'+i,kind:'doc',folder:f.id,name:'Contoh '+i,created:i+2,updated:i+2,revision:'v1-'+i,pages:[b],size:b.size});await listLibrary()});
  await p.locator('.folder-card').waitFor();const reads=await p.evaluate(()=>collectionTest.reads);
  await p.locator('#librarySearch').click();await p.locator('#librarySearchInput').fill('Contoh');await p.locator('#librarySearchInput').fill('Identitas');await p.locator('#librarySearchCancel').click();await p.locator('.folder-card').click();
  assert.equal(await p.evaluate(()=>collectionTest.reads),reads,'search/folder should not read all records');assert.equal(await p.locator('.saved-item').count(),8);
  // A real committed mutation should not reload the whole collection after it commits.
  await p.evaluate(async()=>{const [r]=await selectedRecords(['doc-0']);await mutateDocs([r],[revised(r,{name:'Contoh baru'})])});
  await p.locator('.saved-item').filter({hasText:'Contoh baru'}).waitFor();assert.equal(await p.evaluate(()=>collectionTest.reads),reads);assert.equal(await p.locator('#libraryLoadState').isVisible(),false);
  // Background refresh is coalesced; old rows remain visible while storage is slow.
  await p.evaluate(()=>{collectionTest.delay=600;void listLibrary({refresh:true,render:false});void listLibrary({refresh:true,render:false});void listLibrary({refresh:true,render:false})});
  assert.equal(await p.locator('.saved-item').count(),8);assert.equal(await p.locator('#libraryLoadState').isVisible(),false);await p.waitForFunction(()=>!collectionRead);assert.equal(await p.evaluate(()=>collectionTest.reads),reads+1);
  // Failure retains real rows, retry remains usable.
  await p.evaluate(async()=>{collectionTest.fail=true;await listLibrary({refresh:true,render:false})});await p.locator('#libraryLoadRetry').waitFor();assert.equal(await p.locator('.saved-item').count(),8);await p.evaluate(()=>collectionTest.fail=false);await p.locator('#libraryLoadRetry').click();await p.locator('#libraryLoadState').waitFor({state:'hidden'});
  // A fresh startup failure must never present a false empty collection.
  await p.goto(url+'?delay=500&fail=1');await p.locator('#libraryLoadRetry').waitFor();assert.equal(await p.locator('#libraryEmpty').isVisible(),false);assert.match(await p.locator('#libraryLoadMessage').textContent(),/tidak dapat dimuat/);await p.evaluate(()=>{collectionTest.fail=false;collectionTest.getDelay=550});await p.locator('#libraryLoadRetry').click();await p.locator('.folder-card').waitFor();await p.locator('.folder-card').click();
  await p.locator('.lib-icon[data-thumb-loading=true]').first().waitFor();await p.locator('.lib-icon[data-ready=true]').first().waitFor();assert.equal(await p.locator('.lib-icon[data-ready=true][data-thumb-loading=true]').count(),0);assert.equal(await p.locator('#libraryLoadState').isVisible(),false);
  const beforeSave=await p.evaluate(()=>collectionTest.reads);
  await p.locator('#libraryMore').click();await p.locator('#menuSample').click();await p.locator('#editorTop').waitFor();await p.locator('#saveEditor').click();
  await p.locator('#saveFolder:not(:disabled)').waitFor();assert.equal(await p.locator('#saveFolder').inputValue(),'folder-a');assert.equal(await p.evaluate(()=>collectionTest.reads),beforeSave,'warm save destination uses the current metadata');
  await p.locator('#cancelSave').click();
  assert.deepEqual(errs,[]);console.log('PASS cold load, actual empty, retry, cached search/navigation, atomic mutation, coalesced refresh, thumbnail indicator',w,theme,reduced);await p.close();
 }
}finally{await browser.close();await new Promise(r=>server.close(r))}
