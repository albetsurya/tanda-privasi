import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {join} from 'node:path';
import vm from 'node:vm';
const root=process.env.TANDA_TEST_SITE||process.cwd(),java=readFileSync(join(root,'android/src/web/id/askstudio/watermark/MainActivity.java'),'utf8');
assert.match(java,/public boolean beginDownloadV3\(/);
assert.match(java,/public boolean finishDownloadV3\(/);
assert.match(java,/if\(!part\.tracked\)reportDownload\(true/);
assert.match(java,/part\.out\.flush\(\);part\.out\.close\(\)/);
assert.match(java,/if\(getContentResolver\(\)\.update\(part\.uri,values,null,null\)!=1\)/);
const src=java.match(/private static final String HOOK =([\s\S]*?)\n\s*static boolean imageOnly/)[1];
const hook=[...src.matchAll(/"(?:\\.|[^"\\])*"/g)].map(x=>JSON.parse(x[0])).join('');
async function exercise({begin=true,failChunk=0,finish=true,readFail=false}={}){
 const calls=[],updates=[];let seq=0;
 const bridge={
  beginDownloadV3(id,name,mime,size){calls.push(['begin',name,mime,size]);return begin},
  downloadChunk(id,b64){calls.push(['chunk',Buffer.from(b64,'base64').length]);return ++seq!==failChunk},
  finishDownloadV3(){calls.push(['finish']);return finish},failDownload(){calls.push(['abort'])}
 };
 const context={Blob,URL:{createObjectURL:()=>'blob:test',revokeObjectURL:()=>{}},window:{},document:{addEventListener:()=>{}},AndroidBridge:bridge,Date,Math,Uint8Array,String,fetch:globalThis.fetch,btoa,setTimeout:fn=>setTimeout(fn,0)};
 vm.runInNewContext(hook,context);
 const blob=readFail?{type:'application/pdf',size:600000,slice:()=>({arrayBuffer:()=>Promise.reject(Error('read failure'))})}:new Blob([new Uint8Array(600000)],{type:'application/pdf'});
 let result,error;try{result=await context.window.__wmSendBlobWithProgress(blob,'test.pdf',p=>{updates.push([p.bytes,p.total,p.phase]);calls.push(['progress',p.phase,p.bytes]);});}catch(e){error=e.message;}
 return {calls,updates,result:result?JSON.parse(JSON.stringify(result)):null,error};
}
const success=await exercise();
assert.deepEqual(success.result,{success:true,bytes:600000,total:600000});
assert.deepEqual(success.updates,[[0,600000,'preparing'],[262144,600000,'writing'],[524288,600000,'writing'],[600000,600000,'writing'],[600000,600000,'finalizing']]);
assert.deepEqual(success.calls,[['progress','preparing',0],['begin','test.pdf','application/pdf',600000],['chunk',262144],['progress','writing',262144],['chunk',262144],['progress','writing',524288],['chunk',75712],['progress','writing',600000],['progress','finalizing',600000],['finish']]);
const denied=await exercise({begin:false});assert.equal(denied.result,null);assert.match(denied.error,/menyiapkan/);assert.equal(denied.calls.length,2);
const write=await exercise({failChunk:2});assert.equal(write.result,null);assert.match(write.error,/menulis/);assert.equal(write.updates.at(-1)[0],262144);assert.deepEqual(write.calls.at(-1),['abort']);
const publish=await exercise({finish:false});assert.equal(publish.result,null);assert.match(publish.error,/menyimpan/);assert.deepEqual(publish.calls.at(-1),['abort']);
const read=await exercise({readFail:true});assert.equal(read.result,null);assert.equal(read.error,'read failure');assert.deepEqual(read.calls.at(-1),['abort']);
console.log('PASS tracked native export hook: acknowledged chunks, final publication, failures abort without false success; source contract (no physical Android runtime)');

