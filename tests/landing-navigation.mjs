import {chromium} from 'playwright';
import assert from 'node:assert/strict';
import {createServer} from 'node:http';
import {readFileSync,mkdirSync} from 'node:fs';
import {join} from 'node:path';
const root=process.env.TANDA_TEST_SITE||process.cwd();
const server=createServer((req,res)=>{try{const p=new URL(req.url,'http://localhost').pathname,f=p==='/'?'landing.html':p==='/app'?'index.html':p.slice(1);res.setHeader('Content-Type',f.endsWith('.json')?'application/json':f.endsWith('.svg')?'image/svg+xml':f.endsWith('.png')?'image/png':f.endsWith('.mjs')?'application/javascript':'text/html');res.end(readFileSync(join(root,f)))}catch{res.statusCode=404;res.end()}});
await new Promise(r=>server.listen(0,'127.0.0.1',r));
const browser=await chromium.launch({executablePath:process.env.CHROMIUM_PATH,args:['--no-sandbox','--disable-dev-shm-usage']});const base='http://127.0.0.1:'+server.address().port;
const shots=process.env.TANDA_QA_SCREENSHOTS;if(shots)mkdirSync(shots,{recursive:true});
try{for(const [w,h,dark] of [[320,568,false],[390,844,false],[430,932,true],[1440,900,false]]){
 const p=await browser.newPage({viewport:{width:w,height:h},isMobile:w<760,hasTouch:w<760,colorScheme:dark?'dark':'light',reducedMotion:'reduce'});const errors=[];p.on('pageerror',e=>errors.push(e.message));await p.goto(base);
 await p.getByRole('link',{name:'Unduh Markvacy untuk Android'}).waitFor();assert.equal(await p.locator('h1').textContent(),'Markvacy');
 assert.equal(await p.getByRole('link',{name:'Lihat layanan ASK Studio'}).getAttribute('href'),'https://askstudio.web.id/?utm_source=markvacy&utm_medium=referral&utm_campaign=product_footer');
 if(shots)await p.screenshot({path:join(shots,w+'-landing.png'),fullPage:true});
 await p.getByRole('link',{name:'Buka di browser'}).click();await p.locator('#libraryDialog').waitFor();await p.locator('#libraryBrand').click();await p.waitForURL(base+'/');await p.getByRole('link',{name:'Buka di browser'}).click();await p.locator('#libraryDialog').waitFor();
 await p.locator('#libraryMore').click();await p.locator('#menuLanding').click();await p.waitForURL(base+'/');await p.getByRole('link',{name:'Buka di browser'}).click();await p.locator('#libraryDialog').waitFor();
 await p.locator('#libraryMore').click();await p.locator('#menuSample').click();await p.locator('#editorTop').waitFor();await p.locator('#editorMore').click();
 let nativeDialogs=[];p.on('dialog',d=>{nativeDialogs.push(d.message());d.dismiss()});await p.locator('#menuEditorLanding').click();await p.locator('#confirmCancel').click();assert.equal(new URL(p.url()).pathname,'/app');await p.locator('#menuEditorLanding').click();await p.locator('#confirmAction').click();await p.waitForURL(base+'/');assert.deepEqual(nativeDialogs,[]);
 assert.deepEqual(errors,[]);console.log('PASS landing direct APK, ASK Studio CTA, workspace logo/menu back, unsaved confirmation',w,h,dark);await p.close();
}
const p=await browser.newPage({viewport:{width:390,height:844},isMobile:true});await p.addInitScript(()=>{window.AndroidBridge={}});await p.goto(base+'/app');await p.locator('#libraryDialog').waitFor();assert.equal(await p.locator('#libraryBrand').getAttribute('href'),null);await p.locator('#libraryMore').click();assert.equal(await p.locator('#menuLanding').isVisible(),false);console.log('PASS native WebView hides landing navigation');await p.close();
}finally{await browser.close();await new Promise(r=>server.close(r))}
