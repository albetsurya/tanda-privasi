import {chromium} from 'playwright';
import assert from 'node:assert/strict';
import {createServer} from 'node:http';
import {readFileSync} from 'node:fs';
import {join} from 'node:path';
const root=process.env.TANDA_TEST_SITE||process.cwd();
const server=createServer((req,res)=>{try{const p=new URL(req.url,'http://localhost').pathname,f=p==='/app'?'index.html':p.slice(1);res.setHeader('Content-Type',f.endsWith('.json')?'application/json':f.endsWith('.svg')?'image/svg+xml':f.endsWith('.png')?'image/png':f.endsWith('.mjs')?'application/javascript':'text/html');res.end(readFileSync(join(root,f)))}catch{res.statusCode=404;res.end()}});
await new Promise(r=>server.listen(0,'127.0.0.1',r));const browser=await chromium.launch({executablePath:process.env.CHROMIUM_PATH,args:['--no-sandbox','--disable-dev-shm-usage']});
const release={version:'1.0.9',versionCode:9,sizeBytes:140000,packageId:'web.id.askstudio.tandaprivasi',sha256:'a'.repeat(64),url:'https://downloads.askstudio.web.id/markvacy/1.0.9/Markvacy.apk'};
try{for(const [w,theme] of [[320,'light'],[390,'dark'],[1440,'light']]){
 const p=await browser.newPage({viewport:{width:w,height:844},colorScheme:theme,reducedMotion:'reduce',isMobile:w<761,hasTouch:w<761});const errors=[];p.on('pageerror',e=>errors.push(e.message));
 await p.addInitScript(()=>{window.transfer={status:'idle'};window.calls=[];window.allowed=false;window.AndroidBridge={
 getAppVersion:()=>'1.0.8',getSystemTheme:()=>window.matchMedia('(prefers-color-scheme:dark)').matches?'dark':'light',
 getAppUpdateState:()=>JSON.stringify(window.transfer),openAppUpdate:()=>{window.calls.push('browser');return false},
 downloadAppUpdate:(url,hash,total,code)=>{window.calls.push(['download',url,hash,total,code]);window.transfer={status:'downloading',received:0,total,version:'1.0.9'};return true},
 cancelAppUpdate:()=>{window.calls.push('cancel');window.transfer.status='cancelled';window.transfer.message='Unduhan dibatalkan.'},
 installAppUpdate:()=>{window.calls.push('install');if(!window.allowed)window.transfer.status='permission'}
 }});
 await p.route('**/downloads/android.json',route=>route.fulfill({contentType:'application/json',body:JSON.stringify(release)}));
 await p.goto('http://127.0.0.1:'+server.address().port+'/app');await p.locator('#apkUpdateBannerButton').click();await p.getByRole('button',{name:'Unduh pembaruan'}).click();await p.locator('#apkTransferProgress').waitFor();
 assert.deepEqual(await p.evaluate(()=>window.calls),[['download',release.url,release.sha256,release.sizeBytes,release.versionCode]]);
 await p.evaluate(()=>window.transfer.received=35000);await p.waitForFunction(()=>document.querySelector('#apkTransferDetail').textContent.endsWith(' · 25%'));if(w===390)await p.screenshot({path:'/tmp/markvacy-inapp-update.png'});
 await p.locator('#apkTransferCancel').click();await p.getByRole('button',{name:'Unduh ulang'}).waitFor();assert.match(await p.locator('#apkUpdateStatus').textContent(),/dibatalkan/);
 await p.getByRole('button',{name:'Unduh ulang'}).click();await p.evaluate(()=>{window.transfer.status='verifying';window.transfer.received=window.transfer.total});await p.waitForFunction(()=>document.querySelector('#apkUpdateStatus').textContent.includes('Memverifikasi'));assert.equal(await p.locator('#apkTransferCancel').isVisible(),false);
 await p.evaluate(()=>window.transfer.status='ready');await p.getByRole('button',{name:'Pasang pembaruan'}).waitFor();assert.ok(!(await p.evaluate(()=>window.calls.includes('install'))),'no silent install');
 await p.getByRole('button',{name:'Pasang pembaruan'}).click();await p.getByRole('button',{name:'Izinkan instalasi'}).waitFor();
 await p.evaluate(()=>{window.allowed=true;window.transfer.status='ready'});await p.getByRole('button',{name:'Pasang pembaruan'}).click();assert.equal(await p.evaluate(()=>window.calls.filter(c=>c==='install').length),2);assert.equal(await p.evaluate(()=>window.calls.includes('browser')),false);
 await p.locator('#apkUpdateClose').click();await p.locator('#libraryMore').click();await p.locator('#menuAppUpdate').click();await p.getByRole('button',{name:'Pasang pembaruan'}).waitFor();
 assert.deepEqual(errors,[]);console.log('PASS in-app download progress, cancellation, verification, install permission, explicit confirmation, no browser',w,theme);await p.close();
}}finally{await browser.close();await new Promise(r=>server.close(r))}
