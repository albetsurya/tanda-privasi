import {readFile,writeFile} from 'node:fs/promises';
import {createHash} from 'node:crypto';
import {pathToFileURL} from 'node:url';
const root=new URL('../',import.meta.url), metadata=new URL('downloads/android.json',root), html=new URL('index.html',root);
export function validateManifest(d){
 if(!d||d.packageId!=='web.id.askstudio.tandaprivasi'||typeof d.version!=='string'||!/^\d+\.\d+\.\d+$/.test(d.version)||!Number.isSafeInteger(d.versionCode)||d.versionCode<1||!Number.isSafeInteger(d.sizeBytes)||d.sizeBytes<1||d.sizeBytes>100*1024*1024||typeof d.sha256!=='string'||!/^[0-9a-f]{64}$/i.test(d.sha256))throw Error('Metadata APK tidak valid.');
 const u=new URL(d.url);if(u.origin!=='https://downloads.askstudio.web.id'||u.username||u.password||u.pathname!=='/markvacy/'+d.version+'/Markvacy.apk'||u.search||u.hash)throw Error('URL APK harus immutable pada CDN resmi.');
 return d;
}
export async function verifyCDNApk(d){
 validateManifest(d);const r=await fetch(d.url,{redirect:'error',cache:'no-store',signal:AbortSignal.timeout(30000)});if(!r.ok)throw Error('APK CDN tidak dapat diakses: '+r.status);
 const bytes=Buffer.from(await r.arrayBuffer());if(bytes.length!==d.sizeBytes||createHash('sha256').update(bytes).digest('hex')!==d.sha256.toLowerCase())throw Error('Ukuran atau SHA-256 APK tidak sesuai.');
 return bytes.length;
}
export function readRevision(source){
 const m=source.match(/<meta name="markvacy-web-revision" content="(\d{14})">/);if(!m)throw Error('Revision web tidak ditemukan.');return m[1];
}
async function prepare(){
 const prev=JSON.parse(await readFile(metadata,'utf8')),arg=process.argv[2],next=arg?JSON.parse(await readFile(arg,'utf8')):{...prev};
 validateManifest(next);if(next.versionCode<prev.versionCode||(next.versionCode===prev.versionCode&&(next.version!==prev.version||next.sha256!==prev.sha256||next.sizeBytes!==prev.sizeBytes)))throw Error('VersionCode tidak dapat mundur atau mengganti APK pada versi yang sama.');
 await verifyCDNApk(next);
 const revision=new Date().toISOString().replace(/\D/g,'').slice(0,14);if(prev.webRevision&&revision<=prev.webRevision)throw Error('Revision web harus meningkat; coba lagi.');
 const source=await readFile(html,'utf8'),prior=readRevision(source);if(prior!==prev.webRevision)throw Error('Revision HTML dan metadata sebelumnya berbeda.');
 next.webRevision=revision;await writeFile(html,source.replace('content="'+prior+'"','content="'+revision+'"'));await writeFile(metadata,JSON.stringify(next,null,2)+'\n');
 console.log('Release prepared:',next.version,next.versionCode,revision,'- verify signature, test, commit, then deploy metadata last.');
}
if(process.argv[1]&&pathToFileURL(process.argv[1]).href===import.meta.url)await prepare();
