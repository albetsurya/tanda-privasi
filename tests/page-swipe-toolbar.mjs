import {chromium} from 'playwright';
import assert from 'node:assert/strict';
import {createServer} from 'node:http';
import {readFileSync} from 'node:fs';
import {join} from 'node:path';
const root=process.env.TANDA_TEST_SITE||process.cwd();
const server=createServer((req,res)=>{try{const p=new URL(req.url,'http://localhost').pathname,f=p==='/app'?'index.html':p.slice(1);res.setHeader('Content-Type',f.endsWith('.svg')?'image/svg+xml':f.endsWith('.png')?'image/png':f.endsWith('.mjs')?'application/javascript':f.endsWith('.json')?'application/json':'text/html');res.end(readFileSync(join(root,f)))}catch{res.statusCode=404;res.end()}});
await new Promise(r=>server.listen(0,'127.0.0.1',r));
const browser=await chromium.launch({executablePath:process.env.CHROMIUM_PATH,args:['--no-sandbox','--disable-dev-shm-usage']});
try{
 for(const [width,height,type,dark] of [[320,568,'photos',false],[390,844,'photos',true],[430,932,'pdf',false]]){
  const p=await browser.newPage({viewport:{width,height},hasTouch:true,isMobile:true,colorScheme:dark?'dark':'light',reducedMotion:'reduce'});
  const err=[];p.on('pageerror',e=>err.push(e.message));await p.goto('http://127.0.0.1:'+server.address().port+'/app');await p.locator('#libraryDialog').waitFor();
  const items=await p.evaluate(async()=>{
   const pages=[],imgs=[];
   for(const color of ['#c45a3c','#315e92','#227b65']){
    const c=document.createElement('canvas');c.width=800;c.height=500;const ctx=c.getContext('2d');ctx.fillStyle=color;ctx.fillRect(0,0,800,500);ctx.fillStyle='white';ctx.fillRect(50,50,700,45);imgs.push(c.toDataURL('image/png').split(',')[1]);
    const blob=await canvasBlob(c,'image/jpeg',.82);pages.push({bytes:new Uint8Array(await blob.arrayBuffer()),width:800,height:500,pxw:800,pxh:500});
   }
   const pdf=rasterPdf(pages);return {imgs,pdf:[...new Uint8Array(await pdf.arrayBuffer())]};
  });
  if(type==='pdf')await p.locator('#file').setInputFiles({name:'synthetic.pdf',mimeType:'application/pdf',buffer:Buffer.from(items.pdf)});
  else await p.locator('#photos').setInputFiles(items.imgs.map((x,i)=>({name:'page'+i+'.png',mimeType:'image/png',buffer:Buffer.from(x,'base64')})));
  await p.waitForFunction(()=>hasImage&&!busy&&pageTotal()===3);await p.locator('#canvasTools').waitFor();
  const cdp=await p.context().newCDPSession(p);
  const waitPage=n=>p.waitForFunction(n=>!busy&&pagePosition()===n,n);
  async function flick(id,dx,dy=0,{hold=false,cancel=false}={}){
   const b=await p.locator(id).boundingBox();const x=Math.round(b.x+b.width/2),y=Math.round(b.y+b.height/2);
   await cdp.send('Input.dispatchTouchEvent',{type:'touchStart',touchPoints:[{x,y}]});
   if(hold)await p.waitForTimeout(360);
   if(dx||dy){for(let i=1;i<=4;i++)await cdp.send('Input.dispatchTouchEvent',{type:'touchMove',touchPoints:[{x:x+Math.round(dx*i/4),y:y+Math.round(dy*i/4)}]})}
   await cdp.send('Input.dispatchTouchEvent',{type:cancel?'touchCancel':'touchEnd',touchPoints:[]});
  }
  await flick('#preview',-85);await waitPage(2);await flick('#preview',-85);await waitPage(3);
  await flick('#preview',-85);await waitPage(3);await flick('#preview',0,75);await waitPage(3);
  await flick('#preview',78,0,{cancel:true});await waitPage(3);
  await flick('#preview',85);await waitPage(2);await flick('#preview',85);await waitPage(1);await flick('#preview',85);await waitPage(1);
  // Original long-press and a short tap must not advance.
  await flick('#preview',0,0,{hold:true});await waitPage(1);assert.equal(await p.evaluate(()=>before),false);
  await flick('#preview',10,0);await waitPage(1);
  const toolRects=await p.evaluate(()=>{const stage=document.querySelector('.stage').getBoundingClientRect(),tools=$('canvasTools').getBoundingClientRect(),crop=$('cropOpen').getBoundingClientRect(),preview=$('expand').getBoundingClientRect();return {stage:stage.bottom,tools:tools.top,crop:crop.width,preview:preview.width,previewTop:preview.top,cropTop:crop.top,overflow:document.documentElement.scrollWidth>innerWidth}});
  assert.ok(toolRects.tools>=toolRects.stage-.5&&toolRects.preview>=44&&toolRects.previewTop>=toolRects.tools-.5&&!toolRects.overflow,JSON.stringify(toolRects));if(type==='photos')assert.ok(toolRects.crop>=44&&toolRects.cropTop>=toolRects.tools-.5);
  await p.locator('#expand').click();await p.locator('#fullPreview').waitFor();const old=await p.locator('#fullCanvas').evaluate(c=>c.toDataURL());
  await flick('#fullCanvas',-90);await waitPage(2);assert.notEqual(await p.locator('#fullCanvas').evaluate(c=>c.toDataURL()),old);
  assert.match(await p.locator('#fullPageLabel').textContent(),/2 dari 3/);
  await p.locator('#fullZoom').click();await flick('#fullCanvas',-80);await waitPage(2);await p.locator('#fullZoom').click();
  await p.locator('#fullPageNext').click();await waitPage(3);
  await p.locator('#closeFull').click();assert.match(await p.locator('#pageLabel').textContent(),/3 dari 3/);
  await p.locator('#preview').focus();await p.keyboard.press('ArrowLeft');await waitPage(2);
  await p.evaluate(()=>{watermarkEnabled=false;render()});await flick('#preview',-85);await waitPage(3);
  assert.match(await p.locator('#compareHint').textContent(),/Geser kiri/);
  await p.screenshot({path:'/tmp/markvacy-page-'+width+'.png'});
  assert.deepEqual(err,[]);console.log('PASS 3-page '+type+' swipe/hold/cancel/zoom/keyboard + compact toolbar',width,height,dark);await p.close();
 }
}finally{await browser.close();await new Promise(r=>server.close(r))}
