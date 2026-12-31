# Tanda Privasi

Watermark untuk dokumen privasi: KTP, KK, paspor, ijazah, dan dokumen pribadi lain. Editor lokal di [watermark.askstudio.web.id](https://watermark.askstudio.web.id), file tetap di perangkat dan tidak diunggah ke server.

**Repo ini adalah sumber kebenaran.** Perbaikan dilakukan di repo ini, lalu isi repo inilah yang dideploy ke Cloudflare. Jangan mengedit salinan lokal di luar repo lalu mendeploynya.

## Fitur

Fitur aplikasi tidak berubah oleh desain; gaya UI/UX saja yang mengadopsi style Apple apps (latar bersih, kartu radius besar, tombol pill biru, segmented control, switch, slider, material blur, pilihan tema Terang/Gelap/Ikuti sistem yang tersimpan di perangkat (default ikuti sistem), satu aksi Pilih dokumen yang membuka action sheet gaya iOS berisi pilihan File atau Foto, foto bisa banyak sekaligus (maks. 20 foto, 25 MB per foto, total 100 MB) yang dinavigasi seperti halaman, watermark sama untuk semua, unduh per foto atau semua sebagai PDF/ZIP, animasi spring yang bisa diinterupsi). Tidak ada status bar iPhone, Dynamic Island, bingkai HP, layar koleksi, tab Dokumen/Pengaturan, avatar, atau search/filter, karena itu bukan fitur aplikasi ini. Semua ikon adalah vektor SVG garis dengan stroke seragam dan ujung membulat; logo brand tetap stamp-mark asli.

- Unggah JPG, PNG, WebP, dan PDF maks 25 MB, PDF maks 20 halaman, navigasi halaman PDF.
- Pratinjau sebelum/sesudah dan pratinjau penuh.
- Watermark berisi tujuan penggunaan, penerima opsional, dan tanggal, dengan opsi huruf kapital.
- Tampilan watermark: opasitas, ukuran teks, kemiringan, kerapatan, warna tinta.
- Format hasil PNG/JPG per halaman dan PDF semua halaman, reset tampilan.
- Contoh ilustrasi, hapus file, info privasi. Editor lokal tanpa upload.

## Struktur

- `index.html`: antarmuka editor dan pipeline PDF.js serta unduhan.
- `worker.js`: Cloudflare Worker yang menyajikan aset dari KV namespace `tanda-privasi-assets`.
- `manifest.webmanifest`: manifest PWA Tanda Privasi.
- `wrangler.toml`: konfigurasi Worker `watermark-ktp`, binding KV, dan custom domain. Tanpa secret.
- `scripts/deploy.mjs`: deploy `index.html` dan manifest dari repo ini ke KV.
- `RISET-APPLE-DESIGN.md`: riset Apple design.
- `android/`: konfigurasi dan kode sumber APK sideload, lihat `android/README.md`.

## Deploy dari repo ini

1. Perbaiki kode di repo ini dan push ke `main`.
2. Deploy aset dari isi repo: `CLOUDFLARE_ACCOUNT_ID=... CLOUDFLARE_API_TOKEN=... node scripts/deploy.mjs`
3. Bila `worker.js` berubah: `npx wrangler deploy` memakai `wrangler.toml` di repo ini.
4. Verifikasi https://watermark.askstudio.web.id

Ikon PNG stamp-mark dan vendor PDF.js sudah tersimpan di KV dan tidak ditimpa script deploy. Token Cloudflare, keystore APK, kata sandi, dan file APK tidak disimpan di repo ini.

## APK Android

APK adalah WebView native yang membuka situs ini layar penuh, mendukung file picker dan unduhan blob ke folder Downloads. Cara build dan instal sideload ada di `android/README.md`.
