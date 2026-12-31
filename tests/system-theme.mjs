import {chromium} from 'playwright';
import assert from 'node:assert/strict';
import {createServer} from 'node:http';
import {readFileSync} from 'node:fs';
import {join} from 'node:path';
const root=process.env.TANDA_TEST_SITE||process.cwd();
const server=createServer((req,res)=>{try{const p=new URL(req.url,'http://localhost').pathname,f=p==='/app'?'index.html':p.slice(1);res.setHeader('Content-Type',f.endsWith('.json')?'application/json':f.endsWith('.svg')?'image/svg+xml':f.endsWith('.png')?'image/png':f.endsWith('.mjs')?'application/javascript':'text/html');res.end(readFileSync(join(root,f)))}catch{res.statusCode=404;res.end()}});
await new Promise(r=>server.listen(0,'127.0.0.1',r));const browser=await chromium.launch({executablePath:process.env.CHROMIUM_PATH,args:['--no-sandbox','--disable-dev-shm-usage']});
try{for(const [width,native] of [[320,false],[390,true],[430,true],[1440,false]]){
 const p=await browser.newPage({viewport:{width,height:844},isMobile:width<761,hasTouch:width<761,reducedMotion:'reduce',colorScheme:'light'});const errors=[];p.on('pageerror',e=>errors.push(e.message));
 if(native)await p.addInitScript(()=>{window.deviceTheme='dark';window.AndroidBridge={getAppVersion:()=>'1.0.7',getSystemTheme:()=>window.deviceTheme}});
 await p.route('**/downloads/android.json',route=>route.fulfill({status:404}));
 const url='http://127.0.0.1:'+server.address().port+'/app';await p.goto(url);await p.locator('#libraryDialog').waitFor();
 const eff=()=>p.locator('html').getAttribute('data-effective-theme'),pref=()=>p.locator('html').getAttribute('data-theme');
 assert.equal(await pref(),'system');assert.equal(await eff(),native?'dark':'light');
 const change=async(mode)=>{if(native)await p.evaluate(m=>{window.deviceTheme=m;window.__markvacyRefreshSystemTheme()},mode);else await p.emulateMedia({colorScheme:mode})};
 await change('dark');await p.waitForFunction(()=>document.documentElement.dataset.effectiveTheme==='dark');assert.equal(await p.locator('html').evaluate(e=>getComputedStyle(e).colorScheme),'dark');assert.equal(await p.locator('#libraryDialog').evaluate(e=>getComputedStyle(e).backgroundColor),'rgb(18, 21, 22)');
 await p.locator('#libraryMore').click();await p.locator('#menuTheme').click();await p.locator('[data-theme-choice="light"]').click();assert.equal(await pref(),'light');assert.equal(await eff(),'light');await change('dark');assert.equal(await eff(),'light');
 await p.locator('[data-theme-choice="dark"]').click();await change('light');assert.equal(await eff(),'dark');
 await p.locator('[data-theme-choice="system"]').click();await p.waitForFunction(()=>document.documentElement.dataset.effectiveTheme==='light');assert.equal(await pref(),'system');assert.equal(await p.locator('[data-theme-choice="system"]').getAttribute('aria-pressed'),'true');
 await p.locator('#closeTheme').click();await p.locator('#libraryMore').click();await p.locator('#menuSample').click();await p.locator('#editorTop').waitFor();if(width<761)await p.locator('[data-dock-step="0"]').click();await p.locator('#purpose').fill('DOKUMEN SINTETIS');const pixels=await p.locator('#preview').evaluate(c=>c.toDataURL());await change('dark');await p.waitForFunction(()=>document.documentElement.dataset.effectiveTheme==='dark');assert.equal(await p.locator('#purpose').inputValue(),'DOKUMEN SINTETIS');assert.equal(await p.locator('#preview').evaluate(c=>c.toDataURL()),pixels);
 if(native){await p.evaluate(()=>{window.deviceTheme='light';window.dispatchEvent(new Event('focus'))});await p.waitForFunction(()=>document.documentElement.dataset.effectiveTheme==='light')}
 assert.equal(await p.evaluate(()=>localStorage.getItem('tanda-privasi-theme')),'system');assert.deepEqual(errors,[]);console.log('PASS system theme source, real change callback, manual override, no editor reload',width,native);await p.close();
}
 // Older AndroidBridge must safely fall back to the browser query.
 const p=await browser.newPage({colorScheme:'dark'});await p.addInitScript(()=>{window.AndroidBridge={getAppVersion:()=>'1.0.6'}});await p.route('**/downloads/android.json',r=>r.fulfill({status:404}));await p.goto('http://127.0.0.1:'+server.address().port+'/app');assert.equal(await p.locator('html').getAttribute('data-effective-theme'),'dark');console.log('PASS legacy bridge falls back to browser media query');await p.close()
}finally{await browser.close();await new Promise(r=>server.close(r))}
