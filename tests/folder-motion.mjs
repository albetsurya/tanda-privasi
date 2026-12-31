import {chromium} from 'playwright';
import assert from 'node:assert/strict';
import {createServer} from 'node:http';
import {readFileSync} from 'node:fs';
import {join} from 'node:path';
const root=process.env.TANDA_TEST_SITE||process.cwd();
const server=createServer((req,res)=>{try{const p=new URL(req.url,'http://localhost').pathname,f=p==='/app'?'index.html':p.slice(1);res.setHeader('Content-Type',f.endsWith('.svg')?'image/svg+xml':f.endsWith('.png')?'image/png':f.endsWith('.mjs')?'application/javascript':'text/html');res.end(readFileSync(join(root,f)))}catch{res.statusCode=404;res.end()}});
await new Promise(r=>server.listen(0,'127.0.0.1',r));const browser=await chromium.launch({executablePath:process.env.CHROMIUM_PATH,args:['--no-sandbox','--disable-dev-shm-usage']});
try{for(const [w,h,reduced] of [[320,568,false],[390,844,false],[430,932,true]]){
 const p=await browser.newPage({viewport:{width:w,height:h},isMobile:true,hasTouch:true,reducedMotion:reduced?'reduce':'no-preference'});
 const errors=[];p.on('pageerror',e=>errors.push(e.message));await p.goto('http://127.0.0.1:'+server.address().port+'/app');
 await p.locator('#folderNew').click();await p.locator('#sourceNewFolder').click();await p.locator('#folderName').fill('Identitas');await p.locator('#createFolder').click();
 await p.locator('#libraryDialog[data-level=folder]').waitFor();assert.equal(await p.locator('#libraryTitle').textContent(),'Identitas');
 const isMoving=()=>p.locator('#libraryEmpty').evaluate(el=>el.getAnimations().some(a=>a.playState==='running'));
 if(!reduced)assert.ok(await isMoving(),'new folder transition');else assert.equal(await isMoving(),false);
 await p.locator('#libraryBack').click();await p.locator('#libraryDialog[data-level=root]').waitFor();await p.getByRole('button',{name:'Identitas 0 dokumen'}).click();await p.locator('#libraryDialog[data-level=folder]').waitFor();
 if(!reduced)assert.ok(await isMoving(),'open folder transition');else assert.equal(await isMoving(),false);
 await p.locator('#libraryEmpty').evaluate(el=>Promise.all(el.getAnimations().map(a=>a.finished.catch(()=>{}))));
 // Small deliberate drag preview cancels and the user remains in the folder.
 await p.mouse.move(15,h*.4);await p.mouse.down();await p.mouse.move(42,h*.4,{steps:4});await p.waitForTimeout(180);await p.mouse.up();assert.equal(await p.locator('#libraryDialog').getAttribute('data-level'),'folder');
 await p.locator('#libraryEmpty').evaluate(el=>Promise.all(el.getAnimations().map(a=>a.finished.catch(()=>{}))));
 // Longer edge drag follows the pointer, then navigates back.
 await p.mouse.move(15,h*.4);await p.mouse.down();await p.mouse.move(145,h*.4,{steps:10});
 if(!reduced){const translate=await p.locator('#libraryEmpty').evaluate(el=>el.style.transform);assert.match(translate,/translateX\(/)}
 await p.mouse.up();await p.locator('#libraryDialog[data-level=root]').waitFor();await p.getByRole('button',{name:'Identitas 0 dokumen'}).waitFor();assert.deepEqual(errors,[]);
 console.log('PASS create/open forward motion, cancelled drag, interactive edge back, reduced motion',w,h,reduced);await p.close();
}}finally{await browser.close();await new Promise(r=>server.close(r))}
