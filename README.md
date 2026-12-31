# Tanda Privasi

Watermark untuk dokumen privasi: KTP, KK, paspor, ijazah, dan dokumen pribadi lain. Editor lokal di [watermark.askstudio.web.id](https://watermark.askstudio.web.id), file tetap di perangkat dan tidak diunggah ke server.

Repo ini adalah rumah pengembangan independen Tanda Privasi: antarmuka web, Cloudflare Worker, riset desain, dan konfigurasi APK Android dikembangkan di sini, terpisah dari repo ASK Studio.

## Fitur

- Unggah JPG, PNG, WebP, dan PDF maks 25 MB, PDF maks 20 halaman.
- Watermark berisi tujuan, penerima opsional, dan tanggal, dengan opsi kapital, kerapatan, ukuran, rotasi, opasitas, dan warna.
- Watermark digeser mengikuti jari dengan momentum dan spring, sheet pengaturan material blur, kontrol gaya iOS, dark mode mengikuti sistem.
- Unduh PNG/JPG per halaman dan PDF semua halaman.

## Struktur

- `index.html`: antarmuka editor hasil deploy, termasuk pipeline PDF.js dan unduhan.
- `worker.js`: Cloudflare Worker yang menyajikan aset dari KV namespace `tanda-privasi-assets` pada custom domain `watermark.askstudio.web.id`.
- `RISET-APPLE-DESIGN.md`: riset Apple design yang diterapkan, termasuk gesture 1:1, momentum, spring, materials, dan tipografi.
- `android/`: konfigurasi dan kode sumber APK sideload Tanda Privasi, lihat `android/README.md`.

## Deploy ke Cloudflare

Situs live berjalan sebagai Cloudflare Worker `watermark-ktp` dengan custom domain `watermark.askstudio.web.id`. Aset `index.html`, ikon stamp-mark, manifest, dan vendor PDF.js disimpan di KV namespace `tanda-privasi-assets`, lalu `worker.js` menyajikannya. Untuk memperbarui, unggah `index.html` baru ke KV dan deploy `worker.js` ke Worker yang sama. Ikon berasal dari logo situs `icons/stamp-mark.svg`.

## APK Android

APK adalah WebView native yang membuka situs ini layar penuh, mendukung file picker dan unduhan blob ke folder Downloads. Cara build dan instal sideload ada di `android/README.md`. Keystore tanda tangan, kata sandi, dan file APK hasil build tidak disimpan di repo ini.
