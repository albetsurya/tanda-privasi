import {chromium} from 'playwright';
import assert from 'node:assert/strict';
import {createServer} from 'node:http';
import {readFileSync} from 'node:fs';
import {join} from 'node:path';
const root=process.env.TANDA_TEST_SITE||process.cwd();
const server=createServer((req,res)=>{try{const p=new URL(req.url,'http://localhost').pathname,f=p==='/app'?'index.html':p.slice(1);res.setHeader('Content-Type',f.endsWith('.json')?'application/json':f.endsWith('.svg')?'image/svg+xml':f.endsWith('.png')?'image/png':f.endsWith('.mjs')?'application/javascript':'text/html');res.end(readFileSync(join(root,f)))}catch{res.statusCode=404;res.end()}});
await new Promise(r=>server.listen(0,'127.0.0.1',r));const browser=await chromium.launch({executablePath:process.env.CHROMIUM_PATH,args:['--no-sandbox','--disable-dev-shm-usage']});
try{for(const [w,start] of [[320,'dark'],[390,'light'],[430,'dark']]){
 const p=await browser.newPage({viewport:{width:w,height:844},isMobile:true,hasTouch:true,reducedMotion:'reduce',colorScheme:'light'});const errors=[];p.on('pageerror',e=>errors.push(e.message));
 await p.addInitScript(theme=>{window.themeCalls=[];window.systemTheme=theme;window.AndroidBridge={getAppVersion:()=>'1.0.9',getSystemTheme:()=>window.systemTheme,setSystemBarsTheme:(choice,surface)=>window.themeCalls.push({choice,surface,resolved:choice==='system'?window.systemTheme:choice})}},start);
 await p.route('**/downloads/android.json',route=>route.fulfill({status:404}));await p.goto('http://127.0.0.1:'+server.address().port+'/app');await p.locator('#libraryDialog').waitFor();
 const bar=async(choice,surface,mode)=>{await p.waitForFunction(([c,s,m])=>{const x=window.themeCalls.at(-1);return x&&x.choice===c&&x.surface===s&&x.resolved===m},[choice,surface,mode]);assert.equal(await p.locator('#themeColor').getAttribute('content'),mode==='dark'?(surface==='collection'?'#121516':'#101313'):(surface==='collection'?'#f2f5f6':'#f2f5f5'))};
 assert.deepEqual(await p.evaluate(()=>window.themeCalls[0]),{choice:'system',surface:'collection',resolved:start},'sends native theme before app UI initialization');await bar('system','collection',start);
 await p.locator('#libraryMore').click();await p.locator('#menuTheme').click();await p.locator('[data-theme-choice="dark"]').click();await bar('dark','collection','dark');await p.locator('#closeTheme').click();
 // Persist manual mode across cold page load, including first head bridge call.
 await p.reload();await p.locator('#libraryDialog').waitFor();assert.deepEqual(await p.evaluate(()=>window.themeCalls[0]),{choice:'dark',surface:'collection',resolved:'dark'});await bar('dark','collection','dark');
 await p.locator('#libraryMore').click();await p.locator('#menuSample').click();await p.locator('#editorTop').waitFor();await bar('dark','workspace','dark');
 await p.locator('#editorBack').click();if(await p.locator('#appConfirm').isVisible())await p.locator('#confirmAction').click();await p.locator('#libraryDialog').waitFor();await bar('dark','collection','dark');
 await p.locator('#libraryMore').click();await p.locator('#menuTheme').click();await p.locator('[data-theme-choice="system"]').click();await p.locator('#closeTheme').click();await p.evaluate(()=>{window.systemTheme='light';window.__markvacyRefreshSystemTheme()});await bar('system','collection','light');
 await p.locator('#libraryMore').click();await p.locator('#menuTheme').click();await p.locator('[data-theme-choice="light"]').click();await p.locator('#closeTheme').click();await p.evaluate(()=>{window.systemTheme='dark';window.__markvacyRefreshSystemTheme()});await bar('light','collection','light');assert.deepEqual(errors,[]);console.log('PASS startup theme call, persisted manual choice, collection/editor surfaces, system and manual icon theme',w,start);await p.close()
}}finally{await browser.close();await new Promise(r=>server.close(r))}
