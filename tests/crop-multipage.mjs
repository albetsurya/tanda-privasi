import {chromium} from 'playwright';
import assert from 'node:assert/strict';
import {createServer} from 'node:http';
import {readFileSync} from 'node:fs';
import {join} from 'node:path';
const root=process.env.TANDA_TEST_SITE||process.cwd();
const server=createServer((req,res)=>{try{const p=new URL(req.url,'http://localhost').pathname,f=p==='/app'?'index.html':p.slice(1);res.setHeader('Content-Type',f.endsWith('.svg')?'image/svg+xml':f.endsWith('.png')?'image/png':f.endsWith('.mjs')?'application/javascript':'text/html');res.end(readFileSync(join(root,f)))}catch{res.statusCode=404;res.end()}});
await new Promise(r=>server.listen(0,'127.0.0.1',r));
const browser=await chromium.launch({executablePath:process.env.CHROMIUM_PATH,args:['--no-sandbox','--disable-dev-shm-usage']});
const dims=b=>[b.readUInt32BE(16),b.readUInt32BE(20)];
try{const p=await browser.newPage({viewport:{width:390,height:844},isMobile:true,hasTouch:true,reducedMotion:'reduce',acceptDownloads:true});p.on('dialog',d=>d.accept());await p.goto('http://127.0.0.1:'+server.address().port+'/app');
 const getFixture=async(w,h,col)=>({name:'sample-'+w+'.png',mimeType:'image/png',buffer:Buffer.from(await p.evaluate(([w,h,col])=>{const c=document.createElement('canvas');c.width=w;c.height=h;const ctx=c.getContext('2d');ctx.fillStyle=col;ctx.fillRect(0,0,w,h);ctx.fillStyle='#fff';ctx.fillRect(w*.15,h*.15,w*.7,h*.7);return c.toDataURL().split(',')[1]},[w,h,col]),'base64')});
 await p.locator('#photos').setInputFiles([await getFixture(960,600,'#356'),await getFixture(640,880,'#244')]);await p.locator('#editorTop').waitFor();
 // save immutable originals first.
 await p.locator('#saveEditor').click();await p.locator('#confirmSave:not(:disabled)').waitFor();await p.locator('#saveNewFolder').fill('Asli');await p.locator('#saveName').fill('Dua foto asli');await p.locator('#confirmSave').click();await p.locator('#saveDialog').waitFor({state:'hidden'});
 await p.locator('#cropOpen').click();await p.locator('#cropDialog').waitFor();await p.locator('[data-crop-corner="nw"]').focus();for(let i=0;i<10;i++){await p.keyboard.press('ArrowRight');await p.keyboard.press('ArrowDown')}await p.locator('#cropApply').click();await p.locator('#cropDialog').waitFor({state:'hidden'});
 const first=await p.evaluate(()=>[preview.width,preview.height]);assert.ok(first[0]<960&&first[1]<600);
 await p.locator('#pageNext').click();await p.waitForFunction(()=>photoIndex===1&&!busy);assert.deepEqual(await p.evaluate(()=>[preview.width,preview.height]),[640,880]);
 await p.locator('[data-dock-step="2"]').click();await p.locator('#formatPicker').click();await p.getByRole('button',{name:'ZIP (semua foto/halaman, PNG)',exact:true}).click();
 const download=p.waitForEvent('download');await p.locator('#download').click();const zip=readFileSync(await (await download).path());
 let off=0,out=[];while(zip.readUInt32LE(off)===0x04034b50){const len=zip.readUInt32LE(off+18),name=zip.readUInt16LE(off+26),extra=zip.readUInt16LE(off+28),pos=off+30+name+extra;out.push(dims(zip.subarray(pos,pos+len)));off=pos+len}
 assert.deepEqual(out,[first,[640,880]]);
 await p.locator('#formatPicker').click();await p.getByRole('button',{name:'PDF (semua halaman/foto)',exact:true}).click();const pd=p.waitForEvent('download');await p.locator('#download').click();const pdf=readFileSync(await (await pd).path()).toString('latin1');assert.match(pdf,/\/Count 2/);assert.ok(pdf.includes('/MediaBox [0 0 '+(first[0]*.75).toFixed(3)+' '+(first[1]*.75).toFixed(3)+']'));
 // Stored original source remains unchanged after crop/export.
 const beforeDB=await p.evaluate(async()=>{const docs=(await dbOp('readonly','getAll')).filter(x=>x.kind==='doc');const a=await decodePhoto(docs[0].pages[0]);return [docs.length,a.width,a.height,docs[0].baked]});assert.deepEqual(beforeDB,[1,960,600,false]);
 await p.locator('#pagePrev').click();await p.waitForFunction(()=>photoIndex===0&&!busy);assert.deepEqual(await p.evaluate(()=>[preview.width,preview.height]),first);console.log('PASS per-photo crop isolation, cropped ZIP/PDF geometry, immutable saved original');await p.close();
}finally{await browser.close();await new Promise(r=>server.close(r))}
