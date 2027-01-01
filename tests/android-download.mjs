import {chromium} from 'playwright';
import assert from 'node:assert/strict';
import {createServer} from 'node:http';
import {readFileSync} from 'node:fs';
import {join} from 'node:path';
const root=process.env.TANDA_TEST_SITE||process.cwd();
const meta=JSON.parse(readFileSync(join(root,'downloads/native-android.json')));
const server=createServer((req,res)=>{try{const p=new URL(req.url,'http://localhost').pathname,f=p==='/'?'landing.html':p.slice(1);res.setHeader('Content-Type',f.endsWith('.json')?'application/json':f.endsWith('.svg')?'image/svg+xml':f.endsWith('.png')?'image/png':'text/html');res.end(readFileSync(join(root,f)))}catch{res.statusCode=404;res.end()}});
await new Promise(r=>server.listen(0,'127.0.0.1',r));
const browser=await chromium.launch({executablePath:process.env.CHROMIUM_PATH,args:['--no-sandbox','--disable-dev-shm-usage']});
try{
 for(const [width,height,dark] of [[320,568,false],[390,844,false],[430,932,true],[1440,900,false]]){
  const p=await browser.newPage({viewport:{width,height},isMobile:width<760,colorScheme:dark?'dark':'light',reducedMotion:'reduce'});const errors=[];p.on('pageerror',e=>errors.push(e.message));await p.goto('http://127.0.0.1:'+server.address().port);
  const link=p.getByRole('link',{name:'Unduh Markvacy untuk Android'});await link.waitFor();
  assert.equal(await link.getAttribute('href'),meta.url);assert.equal(new URL(meta.url).origin,'https://downloads.askstudio.web.id');
  assert.ok((await link.textContent()).includes("Markvacy · APK "+meta.version));assert.doesNotMatch(await p.locator('#android-download').innerText(),/beta|github|Tanda Privasi/i);assert.ok(await p.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));await p.getByText('Verifikasi APK',{exact:true}).click();assert.match(await p.locator('.security-details code').textContent(),new RegExp(meta.sha256));assert.deepEqual(errors,[]);assert.ok(await p.getByRole('link',{name:'Unduh versi lama 1.0.18 (WebView)'}).isVisible());assert.match(await p.locator('#android-download .release-note').first().textContent(),/aplikasi terpisah/);
  console.log('PASS direct Android download, version, no Beta badge, checksum, responsive landing',width,height,dark);await p.close()
 }
 const p=await browser.newPage();await p.route('**/downloads/native-android.json',route=>route.fulfill({contentType:'application/json',body:JSON.stringify({...meta,url:'https://github.com/other/Markvacy.apk'})}));await p.goto('http://127.0.0.1:'+server.address().port);await p.waitForTimeout(300);assert.equal(await p.getByRole('link',{name:'Unduh Markvacy untuk Android'}).count(),0);console.log('PASS unexpected download host rejected');await p.close();
}finally{await browser.close();await new Promise(r=>server.close(r))}
