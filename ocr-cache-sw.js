// Cache only pinned public OCR runtime files, never documents, API calls or the app shell.
const CACHE='markvacy-ocr-v6.0.1-4.1.0';
const OCR_PATHS=new Set(['/vendor/ocr/tesseract.min.js','/vendor/ocr/worker.min.js','/vendor/ocr/tesseract-core-lstm.wasm.js','/vendor/ocr/eng.traineddata.gz','/vendor/ocr/ind.traineddata.gz']);
self.addEventListener('install',()=>self.skipWaiting());
self.addEventListener('activate',event=>event.waitUntil(self.clients.claim()));
self.addEventListener('fetch',event=>{
 const url=new URL(event.request.url);
 if(event.request.method!=='GET'||url.origin!==self.location.origin||url.search||!OCR_PATHS.has(url.pathname))return;
 event.respondWith((async()=>{let cache=null;try{cache=await caches.open(CACHE);const hit=await cache.match(url.pathname);if(hit)return hit}catch{}const response=await fetch(event.request);if(response.ok&&cache)try{await cache.put(url.pathname,response.clone())}catch{}return response})());
});
