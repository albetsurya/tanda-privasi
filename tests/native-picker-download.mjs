import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {join} from 'node:path';
import vm from 'node:vm';

const root=process.env.TANDA_TEST_SITE||process.cwd(),java=readFileSync(join(root,'android/src/web/id/askstudio/watermark/MainActivity.java'),'utf8'),manifest=readFileSync(join(root,'android/AndroidManifest.xml'),'utf8');
assert.match(java,/Intent picker=new Intent\(MediaStore\.ACTION_PICK_IMAGES\);picker\.setType\("image\/\*"/);
assert.match(java,/MediaStore\.getPickImagesMaxLimit\(\)/);
assert.match(java,/MediaStore\.EXTRA_PICK_IMAGES_MAX/);
const photoBranch=java.slice(java.indexOf('private boolean launchImagePicker'),java.indexOf('private File captureDirectory'));
assert.match(photoBranch,/new Intent\(Intent.ACTION_PICK\)/);
assert.match(photoBranch,/setDataAndType\(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,"image\/\*"\)/);
assert.doesNotMatch(photoBranch,/new Intent\(Intent\.ACTION_(GET_CONTENT|OPEN_DOCUMENT)\)|documentChooser\(/);
assert.match(java,/String source=consumeImportSource\(\)/);
assert.match(java,/boolean image="photo"\.equals\(source\)\|\|"camera"\.equals\(source\)/);
assert.match(java,/nextImportSource=null;/);
assert.match(java,/elapsedRealtime\(\)-nextImportSourceAt<=3000/);
assert.match(java,/if\(image&&capture\)/);
assert.match(java,/else if\(image\)\{\s*if\(!launchImagePicker\(multiple\)/);
assert.match(java,/else if\(!startChooser\(documentChooser\(false,backup,multiple\)/);
assert.match(java,/MediaStore\.ACTION_IMAGE_CAPTURE/);
assert.match(java,/MediaStore\.EXTRA_OUTPUT,captureUri/);
assert.match(manifest,/MainActivity\$CaptureProvider"[^>]*android:exported="false"[^>]*android:grantUriPermissions="true"/);
assert.match(java,/web\.postDelayed\(deliver,100\)/);
assert.match(java,/delivered\.compareAndSet\(false,true\)/);
assert.match(java,/part\.bytes!=part\.expected/);
assert.match(java,/part\.out\.flush\(\);part\.out\.close\(\)/);
assert.match(java,/getContentResolver\(\)\.update\(part\.uri,values,null,null\)!=1/);
assert.match(java,/markvacyNativeDownloadResult\(result\)/);
assert.match(java,/if\(!"true"\.equals\(result\)\)toast\(fallback\)/);
assert.match(java,/quiet\?NotificationManager\.IMPORTANCE_LOW:NotificationManager\.IMPORTANCE_DEFAULT/);
assert.match(java,/if\(sessions\.remove\(id,part\)\)/);
const src=java.match(/private static final String HOOK =([\s\S]*?)\n\s*static boolean imageOnly/)[1];
const hook=[...src.matchAll(/"(?:\\.|[^"\\])*"/g)].map(x=>JSON.parse(x[0])).join('');
async function exercise({begin=true,failChunk=0,readFail=false}={}){
 const calls=[];let seq=0;const bridge={
  beginDownloadV2(id,name,mime,size){calls.push(['begin',name,mime,size]);return begin},
  downloadChunk(id,b64){calls.push(['chunk',Buffer.from(b64,'base64').length]);return ++seq!==failChunk},
  finishDownload(){calls.push(['finish'])},failDownload(id,msg){calls.push(['error',msg])},failDownloadBeforeStart(name){calls.push(['read-error',name])}
 };
 const context={Blob,URL:{createObjectURL:()=>'blob:test',revokeObjectURL:()=>{}},window:{},document:{addEventListener:()=>{}},AndroidBridge:bridge,Date,Math,Uint8Array,String,fetch:globalThis.fetch,btoa, setTimeout:fn=>setTimeout(fn,0)};
 vm.runInNewContext(hook,context);
 const blob=readFail?{type:'application/pdf',size:600000,arrayBuffer:()=>Promise.reject(Error('read failure'))}:new Blob([new Uint8Array(600000)],{type:'application/pdf'});
 context.window.__wmSendBlob(blob,'test.pdf');
 await new Promise(r=>setTimeout(r,70));return calls;
}
assert.deepEqual(await exercise(),[['begin','test.pdf','application/pdf',600000],['chunk',262144],['chunk',262144],['chunk',75712],['finish']]);
assert.deepEqual(await exercise({begin:false}),[['begin','test.pdf','application/pdf',600000]]);
assert.deepEqual(await exercise({failChunk:2}),[['begin','test.pdf','application/pdf',600000],['chunk',262144],['chunk',262144]]);
assert.deepEqual(await exercise({readFail:true}),[['begin','test.pdf','application/pdf',600000],['error','read failure']]);
console.log('PASS native picker source contract + real injected download JS hook: image picker/mixed SAF/camera separation, once-only delivery/failure and actual byte accounting (physical Android runtime not exercised)');
