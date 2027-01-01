export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    if (request.method !== 'GET' && request.method !== 'HEAD') return new Response('Metode tidak didukung', {status:405, headers:{'allow':'GET, HEAD'}});
    const appRoute = ['/app','/app/','/index.html'].includes(url.pathname);
    const metaRaw = await env.ASSETS.get(url.pathname + ':meta');
    if (!metaRaw) return new Response('Tidak ditemukan', { status: 404, headers: { 'content-type': 'text/plain; charset=utf-8' } });
    const meta = JSON.parse(metaRaw);
    let b64 = '';
    for (let i = 0; i < meta.chunks; i++) b64 += await env.ASSETS.get(url.pathname + ':' + i);
    const bin = atob(b64);
    const bytes = new Uint8Array(bin.length);
    for (let i = 0; i < bin.length; i++) bytes[i] = bin.charCodeAt(i);
    const isHtml = meta.type.startsWith('text/html');
    return new Response(bytes, { headers: {
      'content-type': meta.type,
      'cache-control': url.pathname === '/downloads/android.json' ? 'no-store, max-age=0, must-revalidate' : (isHtml || url.pathname === '/ocr-cache-sw.js') ? 'public, max-age=0, must-revalidate' : 'public, max-age=86400',
      'content-security-policy': "default-src 'none'; script-src 'self' 'unsafe-inline' 'wasm-unsafe-eval'; worker-src 'self' blob:; style-src 'unsafe-inline'; img-src 'self' data: blob:; media-src 'self' blob:; font-src data: blob:; manifest-src 'self'; connect-src 'self'; form-action 'none'; base-uri 'none'; object-src 'none'; frame-ancestors 'none'",
      'permissions-policy': appRoute ? 'camera=(self), microphone=(), geolocation=()' : 'camera=(), microphone=(), geolocation=()',
      'referrer-policy': 'no-referrer',
      'x-content-type-options': 'nosniff'
    }});
  }
};
