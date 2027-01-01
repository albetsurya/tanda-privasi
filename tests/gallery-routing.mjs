import {chromium} from 'playwright';
import assert from 'node:assert/strict';
import {createServer} from 'node:http';
import {readFileSync} from 'node:fs';
import {join} from 'node:path';
const root=process.env.TANDA_TEST_SITE||process.cwd();
const server=createServer((req,res)=>{try{const p=new URL(req.url,'http://localhost').pathname,f=p==='/app'?'index.html':p.slice(1);res.setHeader('Content-Type',f.endsWith('.svg')?'image/svg+xml':f.endsWith('.png')?'image/png':f.endsWith('.mjs')?'application/javascript':'text/html');res.end(readFileSync(join(root,f)))}catch{res.statusCode=404;res.end()}});
await new Promise(r=>server.listen(0,'127.0.0.1',r));
const browser=await chromium.launch({executablePath:process.env.CHROMIUM_PATH,args:['--no-sandbox','--disable-dev-shm-usage']});
try{
 for(const mode of ['native','old','web']){
  const p=await browser.newPage({viewport:{width:390,height:844},hasTouch:true,isMobile:true});
  if(mode!=='web')await p.addInitScript(mode=>{window.routes=[];window.AndroidBridge=mode==='native'?{getAppVersion:()=>'1.0.16',setNextImportSource:s=>window.routes.push(s)}:{getAppVersion:()=>'1.0.15'}},mode);
  const errors=[];p.on('pageerror',e=>errors.push(e.message));await p.goto('http://127.0.0.1:'+server.address().port+'/app');await p.locator('#libraryDialog').waitFor();
  async function openSource(button,id,hint){
   await p.locator('#emptyFolderNew').click();
   const event=p.waitForEvent('filechooser');
   await p.locator(button).click();
   const chooser=await event;
   const input=chooser.element();
   assert.equal(await input.getAttribute('id'),id);
   assert.equal(chooser.isMultiple(),id==='photos');
   if(mode==='native')assert.equal(await p.evaluate(()=>routes.at(-1)),hint);
   await chooser.setFiles([]);
  }
  await openSource('#sourcePhotos','photos','photo');
  await openSource('#sourceFile','file','document');
  await p.locator('#emptyFolderNew').click();
  await p.locator('#sourceScan').click();
  await p.locator('#scanDialog').waitFor();
  const event=p.waitForEvent('filechooser');
  await p.locator('#chooseScan').click();
  const chooser=await event;
  assert.equal(await chooser.element().getAttribute('id'),'scanGallery');
  assert.equal(chooser.isMultiple(),false);
  if(mode==='native')assert.deepEqual(await p.evaluate(()=>routes),['photo','document','photo']);
  await chooser.setFiles([]);
  assert.deepEqual(errors,[]);
  console.log('PASS gallery/document/scanner input routes: '+mode);
  await p.close();
 }
}finally{await browser.close();await new Promise(r=>server.close(r))}
