import {chromium} from 'playwright';
import assert from 'node:assert/strict';
import {createServer} from 'node:http';
import {readFileSync} from 'node:fs';
import {join} from 'node:path';
const root=process.env.TANDA_TEST_SITE||process.cwd();
const server=createServer((q,r)=>{try{const p=new URL(q.url,'http://localhost').pathname,f=p==='/app'?'index.html':p.slice(1);r.setHeader('Content-Type',f.endsWith('.mjs')?'application/javascript':f.endsWith('.json')?'application/json':f.endsWith('.svg')?'image/svg+xml':f.endsWith('.png')?'image/png':'text/html');r.end(readFileSync(join(root,f)))}catch{r.statusCode=404;r.end()}});
await new Promise(r=>server.listen(0,'127.0.0.1',r));
const browser=await chromium.launch({executablePath:process.env.CHROMIUM_PATH,args:['--no-sandbox','--disable-dev-shm-usage']});
try{
 for(const [width,height,kind,dark] of [[320,568,'photos',false],[390,844,'photos',true],[430,932,'pdf',false],[768,1024,'photos',false]]){
  const page=await browser.newPage({viewport:{width,height},hasTouch:true,isMobile:width<761,colorScheme:dark?'dark':'light',reducedMotion:'no-preference'});
  const errors=[],outgoing=[];page.on('pageerror',e=>errors.push(e.message));page.on('request',r=>{if(r.method()!=='GET')outgoing.push(r.url())});await page.goto('http://127.0.0.1:'+server.address().port+'/app');
  const fixtures=await page.evaluate(async()=>{
   const imgs=[],pages=[];for(const col of ['#bd3333','#218050','#3459b0','#9b7735','#7551ad']){
    const c=document.createElement('canvas');c.width=1000;c.height=625;const x=c.getContext('2d');x.fillStyle=col;x.fillRect(0,0,c.width,c.height);x.fillStyle='#fff';x.fillRect(35,35,200,28);imgs.push(c.toDataURL('image/png').split(',')[1]);
    const b=await canvasBlob(c,'image/jpeg',.92);pages.push({bytes:new Uint8Array(await b.arrayBuffer()),width:800,height:500,pxw:1000,pxh:625});
   }
   return {imgs,pdf:[...new Uint8Array(await rasterPdf(pages).arrayBuffer())]};
  });
  if(kind==='pdf')await page.locator('#file').setInputFiles({name:'synthetic.pdf',mimeType:'application/pdf',buffer:Buffer.from(fixtures.pdf)});
  else await page.locator('#photos').setInputFiles(fixtures.imgs.map((x,i)=>({name:'sample'+i+'.png',mimeType:'image/png',buffer:Buffer.from(x,'base64')})));
  await page.waitForFunction(()=>hasImage&&!busy&&pageTotal()===5);await page.evaluate(()=>{watermarkEnabled=false;render()});
  await page.waitForFunction(()=>carouselCache.has(1)&&carouselCache.has(2));await page.waitForTimeout(400);
  const b=await page.evaluate(()=>{const rect=id=>{const r=$(id).getBoundingClientRect();return {x:r.x+r.width/2,y:r.y+r.height/2,w:r.width,h:r.height}};const stage=document.querySelector('.stage').getBoundingClientRect();return {crop:rect('cropOpen'),expand:rect('expand'),pager:rect('pdfPages'),center:stage.x+stage.width/2,overflow:document.documentElement.scrollWidth>innerWidth}});
  assert.ok(Math.abs(b.pager.x-b.center)<2,JSON.stringify(b));if(width<761){assert.ok(Math.abs(b.center-width/2)<2&&b.expand.x+b.expand.w/2<=width-10,JSON.stringify(b))}assert.equal(b.expand.w,44);assert.equal(b.expand.h,44);assert.ok(!b.overflow);
  if(kind==='photos'){assert.ok(Math.abs((b.center-b.crop.x)-(b.expand.x-b.center))<2,JSON.stringify(b));assert.equal(b.crop.w,b.expand.w);assert.ok(Math.abs(b.crop.y-b.expand.y)<1&&Math.abs(b.crop.y-b.pager.y)<1,JSON.stringify(b))}
  const cdp=await page.context().newCDPSession(page),center=async id=>{const r=await page.locator(id).boundingBox();return {x:Math.round(r.x+r.width/2),y:Math.round(r.y+r.height/2)}};
  const waitPage=n=>page.waitForFunction(n=>pagePosition()===n&&!busy&&!pageSpring,n);
  const press=xy=>cdp.send('Input.dispatchTouchEvent',{type:'touchStart',touchPoints:[xy]});
  const move=(xy,delta)=>cdp.send('Input.dispatchTouchEvent',{type:'touchMove',touchPoints:[{x:xy.x+delta,y:xy.y}]});
  const release=cancel=>cdp.send('Input.dispatchTouchEvent',{type:cancel?'touchCancel':'touchEnd',touchPoints:[]});
  const pixel=id=>page.locator(id).evaluate(c=>[...c.getContext('2d').getImageData(Math.floor(c.width/2),Math.floor(c.height/2),1,1).data.slice(0,3)]);
  const rgb=await pixel('#preview');assert.ok(rgb[0]>rgb[1]*2);
  const xy=await center('#preview'),amount=Math.min(160,Math.round(width*.42));
  await press(xy);await move(xy,-amount);
  const sideSel='.stage .carousel-pane[data-side="1"] canvas';
  await page.locator(sideSel).waitFor({state:'visible'});
  assert.equal(await page.evaluate(()=>pagePosition()),1,'page index changes only on release');
  const actual=await page.evaluate(()=>{const f=carouselSurfaces.get(canvas),a=f.stage.getBoundingClientRect(),b=f.panes[1].canvas.getBoundingClientRect();const tools=$('canvasTools').getBoundingClientRect(),pager=$('pdfPages').getBoundingClientRect();return {overlap:Math.min(a.right,b.right)-Math.max(a.left,b.left),pan:f.offset,ready:f.panes[1].ready,stageWidth:a.width,toolsWidth:tools.width,center:pager.left+pager.width/2}});
  assert.ok(actual.ready&&actual.overlap>20&&Math.abs(actual.pan+amount)<3,JSON.stringify(actual));if(width<761)assert.ok(Math.abs(actual.center-width/2)<2&&actual.stageWidth<=width-30&&actual.toolsWidth<=width-30,JSON.stringify(actual));
  const adjacent=await pixel(sideSel);assert.ok(adjacent[1]>adjacent[0]*1.8,'actual adjacent image not a blank placeholder');
  await page.screenshot({path:'/tmp/carousel-drag-'+width+'.png'});
  await release(false);await waitPage(2);assert.ok((await pixel('#preview'))[1]>100);assert.equal(await page.locator('.stage .carousel-pane:visible').count(),0);
  await page.waitForFunction(()=>carouselCache.has(3));const x2=await center('#preview');
  await press(x2);await move(x2,-amount);await move(x2,-5);await release(false);await waitPage(2);
  await press(x2);await move(x2,-amount);await release(true);await waitPage(2);
  await page.locator('#pageNext').click();await waitPage(3);assert.ok((await pixel('#preview'))[2]>120);
  assert.ok(await page.evaluate(()=>carouselCache.size<=3), 'bounded adjacent preview cache');
  await page.locator('#expand').click();await page.locator('#fullPreview').waitFor();await page.waitForTimeout(350);
  const x3=await center('#fullCanvas');await press(x3);await move(x3,amount);await page.locator('#fullFrame .carousel-pane[data-side="-1"] canvas').waitFor({state:'visible'});
  const adjFull=await pixel('#fullFrame .carousel-pane[data-side="-1"] canvas');assert.ok(adjFull[1]>adjFull[0]*1.8);
  await release(false);await waitPage(2);assert.ok((await pixel('#fullCanvas'))[1]>100);await page.locator('#closeFull').click();
  await page.waitForTimeout(200);await page.screenshot({path:'/tmp/carousel-layout-'+width+'.png'});
  // Rest remains deterministic even at the final boundary and under reduced-motion preference.
  await page.emulateMedia({reducedMotion:'reduce'});await page.locator('#pageNext').click();await waitPage(3);
  assert.equal(await page.locator('.carousel-pane:visible').count(),0);
  assert.deepEqual(errors,[]);assert.deepEqual(outgoing,[]);
  console.log('PASS real adjacent document during drag, spring commit/reverse/cancel, centered controls, full preview, bounded cache',width,height,kind,dark);
  await page.close();
 }
}finally{await browser.close();await new Promise(r=>server.close(r))}
