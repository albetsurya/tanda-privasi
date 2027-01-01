// Deploy aset dari repo ini ke KV tanda-privasi-assets yang dibaca worker.js.
// Butuh env: CLOUDFLARE_ACCOUNT_ID dan CLOUDFLARE_API_TOKEN (jangan simpan di repo).
// Ikon PNG dan vendor PDF.js sudah ada di KV dan tidak ditimpa script ini.
import { readFile } from "node:fs/promises";
import { createHash } from "node:crypto";
import { verifyCDNApk,readRevision } from "./prepare-release.mjs";

const account = process.env.CLOUDFLARE_ACCOUNT_ID;
const token = process.env.CLOUDFLARE_API_TOKEN;
const namespace = "ad577eddd287449984c20c069f13103e";
if (!account || !token) throw new Error("Set CLOUDFLARE_ACCOUNT_ID dan CLOUDFLARE_API_TOKEN");

const assets = [
  ["/", "landing.html", "text/html; charset=utf-8"],
  ["/app", "index.html", "text/html; charset=utf-8"],
  ["/app/", "index.html", "text/html; charset=utf-8"],
  ["/index.html", "index.html", "text/html; charset=utf-8"],
  ["/ocr-cache-sw.js", "ocr-cache-sw.js", "application/javascript; charset=utf-8"],
  ["/manifest.webmanifest", "manifest.webmanifest", "application/manifest+json; charset=utf-8"],
  ["/icons/privio.svg", "icons/privio.svg", "image/svg+xml"],
  ["/icons/privio-180.png", "icons/privio-180.png", "image/png"],
  ["/icons/privio-192.png", "icons/privio-192.png", "image/png"],
  ["/icons/privio-512.png", "icons/privio-512.png", "image/png"],
  ["/icons/privio-maskable-512.png", "icons/privio-maskable-512.png", "image/png"],
  ["/downloads/android.json", "downloads/android.json", "application/json; charset=utf-8"],
  ["/downloads/native-android.json", "downloads/native-android.json", "application/json; charset=utf-8"],
];

async function put(key, value) {
  const res = await fetch(
    `https://api.cloudflare.com/client/v4/accounts/${account}/storage/kv/namespaces/${namespace}/values/${encodeURIComponent(key)}`,
    { method: "PUT", headers: { authorization: `Bearer ${token}` }, body: value },
  );
  if (!res.ok) throw new Error(`KV put ${key} gagal: ${res.status} ${await res.text()}`);
}

// Gate: web revision and APK are one release contract; no public pointer before assets.
const localRelease=JSON.parse(await readFile(new URL("../downloads/android.json",import.meta.url),"utf8"));
const localApp=await readFile(new URL("../index.html",import.meta.url),"utf8");
if(readRevision(localApp)!==localRelease.webRevision)throw Error("Revision HTML dan metadata berbeda. Jalankan node scripts/prepare-release.mjs.");
await verifyCDNApk(localRelease);
const nativeMetadata=JSON.parse(await readFile(new URL("../downloads/native-android.json",import.meta.url),"utf8"));
const nativeResponse=await fetch("https://downloads.askstudio.web.id/markvacy/native/update.json",{cache:"no-store",signal:AbortSignal.timeout(15000)});
if(!nativeResponse.ok)throw Error("Gagal memeriksa rilis Native.");
const nativeCurrent=await nativeResponse.json();
for(const field of ["packageName","version","versionCode","url","sha256","size"]){if(nativeMetadata[field]!==nativeCurrent[field])throw Error("Metadata Native tertinggal; sinkronkan dengan feed resmi sebelum deploy.");}
const liveResponse=await fetch("https://markvacy.askstudio.web.id/downloads/android.json",{cache:"no-store",signal:AbortSignal.timeout(15000)});
if(!liveResponse.ok)throw Error("Gagal memeriksa rilis publik.");
const liveRelease=await liveResponse.json();
if(localRelease.versionCode<liveRelease.versionCode)throw Error("VersionCode tidak boleh mundur.");
if(localRelease.versionCode===liveRelease.versionCode&&(localRelease.sha256!==liveRelease.sha256||localRelease.version!==liveRelease.version))throw Error("APK immutable tidak boleh diganti.");
if(liveRelease.webRevision&&localRelease.webRevision<liveRelease.webRevision)throw Error("Revision web tidak boleh mundur.");
if(liveRelease.webRevision===localRelease.webRevision){
 const results=await Promise.all([fetch("https://markvacy.askstudio.web.id/app",{cache:"no-store"}),fetch("https://markvacy.askstudio.web.id/",{cache:"no-store"})]);
 const local=[localApp,await readFile(new URL("../landing.html",import.meta.url),"utf8")];
 for(let i=0;i<results.length;i++)if(!results[i].ok||await results[i].text()!==local[i])throw Error("HTML berubah tanpa revision baru. Jalankan node scripts/prepare-release.mjs.");
}

// Stage public OCR models before exposing HTML that references them.
const ocr = JSON.parse(await readFile(new URL("../ocr-assets.json", import.meta.url), "utf8"));
for (const asset of ocr) {
  const bytes = await readFile(new URL(".." + asset.path, import.meta.url));
  if (bytes.length !== asset.bytes || createHash("sha256").update(bytes).digest("hex") !== asset.sha256)
    throw new Error("OCR asset integrity mismatch: " + asset.path);
  // 180,000 raw bytes is divisible by 3, so joined base64 chunks decode exactly.
  const chunkSize = 180000;
  const chunks = Math.ceil(bytes.length / chunkSize);
  for (let i = 0; i < chunks; i++) await put(asset.path + ":" + i, bytes.subarray(i * chunkSize, (i + 1) * chunkSize).toString("base64"));
  await put(asset.path + ":meta", JSON.stringify({ type: asset.type, chunks }));
  console.log("deployed OCR", asset.path, bytes.length, "bytes");
}
for (const [route, file, type] of assets) {
  const bytes = await readFile(new URL(`../${file}`, import.meta.url));
  await put(`${route}:0`, bytes.toString("base64"));
  await put(`${route}:meta`, JSON.stringify({ type, chunks: 1 }));
  console.log("deployed", route, "dari", file, bytes.length, "bytes");
}
console.log("Selesai. Worker dideploy terpisah: npx wrangler deploy");
