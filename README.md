# Markvacy

Watermark untuk dokumen privasi: KTP, KK, paspor, ijazah, dan dokumen pribadi lain. Landing page di [markvacy.askstudio.web.id](https://markvacy.askstudio.web.id), editor lokal di [markvacy.askstudio.web.id/app](https://markvacy.askstudio.web.id/app), file tetap di perangkat dan tidak diunggah ke server.

**Alamat lama tetap aktif:** [watermark.askstudio.web.id/app](https://watermark.askstudio.web.id/app). Data IndexedDB terisolasi per origin, jadi dokumen lama tidak otomatis berpindah. APK lama masih membuka alamat lama; jangan alihkan origin tersebut atau ubah package ID.

**Repo ini adalah sumber kebenaran.** Perbaikan dilakukan di repo ini, lalu isi repo inilah yang dideploy ke Cloudflare. Jangan mengedit salinan lokal di luar repo lalu mendeploynya.

## Fitur

Antarmuka Apple-inspired: layar awal dengan ilustrasi dokumen bertumpuk, kanvas dominan, toolbar bawah floating (Isi, Tampilan, Hasil), tindakan tambah/unduh, serta sheet yang mengikuti gerakan pointer dan dapat dibalik di tengah animasi. Tema terang, gelap, dan sistem disimpan lokal. Koleksi dokumen disimpan lokal di perangkat; tidak ada upload ke server.

- Unggah JPG, PNG, WebP, dan PDF maks 25 MB, PDF maks 20 halaman, navigasi halaman PDF.
- Pratinjau sebelum/sesudah dan pratinjau penuh.
- Watermark berisi tujuan penggunaan, penerima opsional, dan tanggal, dengan opsi huruf kapital.
- Tampilan watermark: opasitas, ukuran teks, kemiringan, kerapatan, warna tinta.
- Format hasil PNG/JPG per halaman dan PDF semua halaman, reset tampilan.
- Contoh ilustrasi, hapus file, info privasi. Editor lokal tanpa upload.

## Struktur

- `landing.html`: halaman produk dan link APK resmi.
- `downloads/android.json`: informasi rilis APK publik dan checksum.
- `index.html`: antarmuka editor dan pipeline PDF.js serta unduhan.
- `worker.js`: Cloudflare Worker yang menyajikan aset dari KV namespace `tanda-privasi-assets`.
- `manifest.webmanifest`: manifest PWA Markvacy.
- `wrangler.toml`: konfigurasi Worker `watermark-ktp`, binding KV, dan custom domain. Tanpa secret.
- `scripts/deploy.mjs`: deploy `index.html` dan manifest dari repo ini ke KV.
- `RISET-APPLE-DESIGN.md`: riset Apple design.
- `android/`: konfigurasi dan kode sumber APK sideload, lihat `android/README.md`.

## Deploy dari repo ini

1. Perbaiki kode di repo ini dan push ke `main`.
2. Deploy aset dari isi repo: `CLOUDFLARE_ACCOUNT_ID=... CLOUDFLARE_API_TOKEN=... node scripts/deploy.mjs`
3. Bila `worker.js` berubah: `npx wrangler deploy` memakai `wrangler.toml` di repo ini.
4. Verifikasi https://markvacy.askstudio.web.id dan https://watermark.askstudio.web.id/app

Ikon PNG stamp-mark dan vendor PDF.js sudah tersimpan di KV dan tidak ditimpa script deploy. Token Cloudflare, keystore APK, kata sandi, dan file APK tidak disimpan di repo ini.

## APK Android

APK Beta 1.0.4-beta.1 adalah WebView native yang membuka /app layar penuh, mendukung file picker dan unduhan blob ke folder Downloads. Cara build dan instal sideload ada di `android/README.md`.


## Mode scan dan Dokumen Saya
- Scan dari foto lokal, koreksi perspektif 4 sudut (manual), rotasi, filter warna/jelas/abu-abu/hitam-putih, maksimal 20 halaman. Gunakan PDF untuk ekspor multi-halaman, watermark opsional.
- IndexedDB menyimpan salinan tanpa watermark hanya atas tindakan eksplisit Simpan asli. Folder dapat berisi beberapa dokumen. Buka asli untuk membuat salinan dengan tujuan/tanggal berbeda. PDF disimpan sebagai salinan raster, bukan file PDF asli dengan tanda tangan digital.
- Tidak ada transmisi file ke server. Koleksi tidak disinkronkan atau dienkripsi oleh aplikasi; terpisah per browser/WebView dan dapat hilang jika data aplikasi dibersihkan. Simpan hanya pada perangkat pribadi. Batas koleksi 250 MB dan 100 MB per dokumen.
- Kamera melalui input capture pada browser yang mendukung; wrapper Android Beta lama mendukung galeri, belum diverifikasi kamera fisik.
- Android source label dan ikon baru sudah disiapkan. APK 1.0.4-beta.1 yang tersedia masih membawa nama dan ikon Tanda Privasi Beta; update installer memerlukan build dan penandatanganan ulang dengan signing key yang sama.
- QA: tests/save-path.mjs, tests/scanner-library.mjs dan tests/ui-smoke.mjs dengan Playwright + Chrome pada fixture sintetis.

- Editor memiliki tombol Simpan langsung. Pilih folder yang ada atau buat folder baru, simpan asli tanpa watermark atau salinan berwatermark sebagai record terpisah. Breadcrumb menunjukkan Dokumen Saya > Folder > Nama file. Menyimpan hasil tidak menimpa sumber.

- Navigasi kontekstual: koleksi → folder → editor; tombol + membuka impor, scan, atau buat folder; folder aktif dipilih otomatis ketika menyimpan. Back Android/web mundur per level, menanyakan perubahan yang belum disimpan, dan koleksi dapat dicari secara lokal tanpa jaringan. tests/navigation.mjs mencakup empat viewport.

- Menu titik tiga adalah popover glass yang mengikuti posisi tombol, dengan outside tap, Escape/Back, dan fokus kembali. Search berubah menjadi field pada topbar, langsung difokuskan, dengan aksi hapus teks dan Batal. tests/popover-search.mjs menguji empat viewport.
