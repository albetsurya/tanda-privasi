import {chromium} from 'playwright';
import assert from 'node:assert/strict';
import {createServer} from 'node:http';
import {readFileSync,mkdirSync} from 'node:fs';
import {join} from 'node:path';
const root=process.env.TANDA_TEST_SITE||process.cwd();
const server=createServer((req,res)=>{try{const p=new URL(req.url,'http://localhost').pathname,f=p==='/'?'landing.html':p==='/app'?'index.html':p.slice(1);res.setHeader('Content-Type',f.endsWith('.json')?'application/json':f.endsWith('.svg')?'image/svg+xml':f.endsWith('.png')?'image/png':f.endsWith('.mjs')?'application/javascript':'text/html');res.end(readFileSync(join(root,f)))}catch{res.statusCode=404;res.end()}});
await new Promise(r=>server.listen(0,'127.0.0.1',r));const browser=await chromium.launch({executablePath:process.env.CHROMIUM_PATH,args:['--no-sandbox','--disable-dev-shm-usage']});
const dir=process.env.TANDA_QA_SCREENSHOTS;if(dir)mkdirSync(dir,{recursive:true});
const release={version:'1.0.6',versionCode:6,sizeBytes:140000,packageId:'web.id.askstudio.tandaprivasi',sha256:'a'.repeat(64),url:'https://downloads.askstudio.web.id/markvacy/1.0.6/Markvacy.apk'};
try{
 for(const [w,h,dark,native] of [[320,568,false,false],[390,844,false,true],[430,932,true,true],[1440,900,true,false]]){
 const p=await browser.newPage({viewport:{width:w,height:h},isMobile:w<761,hasTouch:w<761,colorScheme:dark?'dark':'light',reducedMotion:'reduce'});const errors=[];p.on('pageerror',e=>errors.push(e.message));
 if(native)await p.addInitScript(()=>{window.openedUpdate=null;window.AndroidBridge={getAppVersion:()=>'1.0.5',openAppUpdate:u=>(window.openedUpdate=u,true)}});
 await p.route('**/downloads/android.json',route=>route.fulfill({contentType:'application/json',body:JSON.stringify(release)}));
 await p.goto('http://127.0.0.1:'+server.address().port+'/app');await p.locator('#libraryDialog').waitFor();
 if(native){await p.locator('#apkUpdateBanner').waitFor();await p.locator('#apkUpdateBannerButton').click();await p.locator('#apkUpdateAction').waitFor();assert.equal(await p.evaluate(()=>window.openedUpdate),null);await p.locator('#apkUpdateAction').click();assert.equal(await p.evaluate(()=>window.openedUpdate),release.url);await p.locator('#apkUpdateClose').click()}else assert.equal(await p.locator('#apkUpdateBanner').isVisible(),false);
 const style=async id=>{await p.mouse.move(0,0);return p.locator(id).evaluate(e=>{const c=getComputedStyle(e);return {color:c.color,bg:c.backgroundColor,radius:c.borderTopLeftRadius,weight:c.fontWeight,height:e.getBoundingClientRect().height,width:e.getBoundingClientRect().width}})};
 const ref=await style('#emptyFolderNew');
 const check=async id=>{const s=await style(id);assert.equal(s.bg,ref.bg,id);assert.equal(s.color,ref.color,id);assert.equal(s.radius,ref.radius,id);assert.equal(s.weight,ref.weight,id);assert.ok(s.height>=43&&s.width>=44,id)};
 const fixture=await p.evaluate(()=>{const c=document.createElement('canvas');c.width=960;c.height=600;const x=c.getContext('2d');x.fillStyle='#ddd';x.fillRect(0,0,960,600);x.fillStyle='#222';x.fillText('SYNTHETIC',100,100);return c.toDataURL().split(',')[1]});
 const img={name:'test.png',mimeType:'image/png',buffer:Buffer.from(fixture,'base64')};
 await p.locator('#emptyFolderNew').click();await p.locator('#sourceScan').click();await check('#takeScan');await p.locator('#scanGallery').setInputFiles(img);await p.locator('#scanTransform').waitFor();await check('#scanTransform');if(dir)await p.screenshot({path:join(dir,w+'-scanner.png')});
 await p.locator('#scanTransform').click();await p.locator('#scanAdd').waitFor();await check('#scanAdd');await p.locator('#scanAdd').click();await p.locator('#scanFinish').waitFor();await check('#scanFinish');assert.notEqual((await style('#takeScan')).bg,ref.bg);await p.locator('#scanFinish').click();await p.locator('#editorTop').waitFor();await check('#saveEditor');await check('#download');
 await p.locator('#cropOpen').click();await check('#cropApply');await p.locator('#cropCancel').click();
 await p.locator('#saveEditor').click();await p.locator('#confirmSave:not(:disabled)').waitFor();await check('#confirmSave');if(dir)await p.screenshot({path:join(dir,w+'-save.png')});await p.locator('#cancelSave').click();
 assert.ok(await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));assert.deepEqual(errors,[]);console.log('PASS shared capsule, scanner action hierarchy, editor save/crop/export, update banner and explicit tap',w,h,dark,native);await p.close();
 }
 for(const [version,meta,status] of [['1.0.6',release,/sudah versi terbaru/],['1.0.7',release,/sudah versi terbaru/],['1.0.5',{...release,url:'https://example.com/Markvacy.apk'},/Tidak dapat memeriksa/],[null,release,/belum dapat dibaca/]]){
 const p=await browser.newPage();await p.addInitScript(v=>{window.AndroidBridge=v?{getAppVersion:()=>v}:{}},version);await p.route('**/downloads/android.json',r=>r.fulfill({contentType:'application/json',body:JSON.stringify(meta)}));await p.goto('http://127.0.0.1:'+server.address().port+'/app');await p.locator('#libraryMore').click();await p.locator('#menuAppUpdate').click();await p.waitForFunction(()=>!document.querySelector('#apkUpdateStatus').textContent.includes('Memeriksa'));assert.match(await p.locator('#apkUpdateStatus').textContent(),status);assert.equal(await p.locator('#apkUpdateAction').isVisible(),version===null);console.log('PASS current/newer/invalid/legacy release state',version,status.source);await p.close()
 }
}finally{await browser.close();await new Promise(r=>server.close(r))}
