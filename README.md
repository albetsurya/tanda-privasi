# Markvacy

Scanner dan pengelola dokumen pribadi yang bekerja di perangkat. [Landing](https://markvacy.askstudio.web.id) · [Editor](https://markvacy.askstudio.web.id/app). Dokumen tidak diunggah ke server Markvacy. Tidak ada akun atau paywall.

**Alamat lama tetap aktif:** https://watermark.askstudio.web.id/app. IndexedDB terisolasi per origin; APK membuka alamat lama agar dokumen lama tetap tersedia. Jangan mengubah origin atau package ID.

## Fitur
- Scanner dengan deteksi tepi konservatif, koreksi perspektif manual, loupe dekat jari, rotasi, filter dan miniatur hasil. Auto-capture kamera jika tersedia dan stabil; fallback impor foto. Mode ID depan-belakang menghasilkan satu halaman A4.
- Folder List/Grid, thumbnail, pencarian, tekan lama langsung memilih, aksi konteks, salin/pindah, nama, tag, favorit, Baru dihapus.
- Editor menyimpan perubahan pada ID yang sama atau sebagai file baru. Tombol Simpan nonaktif tanpa perubahan. Progres simpan dan ekspor menggunakan dialog yang konsisten, fase kerja aktual, aktivitas saat menunggu, pembatalan sebelum commit dan toast konfirmasi di bawah topbar. Sumber PNG terverifikasi pada dokumen yang dibuka kembali dan halaman yang tidak berubah dapat digunakan ulang tanpa encoding berulang. Sumber yang sudah berhasil disimpan dapat digunakan ulang dalam RAM terbatas selama editor terbuka; tidak dipersistenkan otomatis. Watermark preset/teks, tanggal, warna, font dan gaya; tahan gambar untuk membandingkan sebelum watermark, lepas untuk melihat hasil. Keyboard: tahan Spasi atau Enter untuk toggle; Escape keluar. Seleksi teks/gambar bawaan diblokir hanya di permukaan preview; editor input dan OCR tetap selektabel. Tap di luar sheet/popover/dialog membatalkan lapisan teratas, dengan konfirmasi untuk perubahan belum disimpan dan perlindungan saat penyimpanan aktif. Crop sumber tidak merusak foto asli.
- Alat PDF: tambah/susun/putar/hapus/pisahkan halaman, gabung, ekspor dan kompres target 200 KB, 500 KB atau 1 MB (jika target tidak tercapai tanpa mengurangi keterbacaan, aplikasi memberi tahu).
- OCR lokal Indonesia/Inggris, ekstraksi/copy, pencarian isi dokumen dan PDF searchable. Model publik sekitar 6,7 MB diunduh saat awal penggunaan; lihat [OCR.md](OCR.md). Dokumen dan isi OCR tidak dikirim ke server.
- Sensor permanen menghasilkan salinan raster tanpa sumber sensitif yang bisa dibuka kembali, kunci AES-GCM/PBKDF2 per dokumen, buka sementara di memori, cadangan terenkripsi dan pemulihan sebagai salinan baru. Opsional biometrik kuat Android 11+ pada kandidat APK, belum diuji perangkat fisik.
- Data lokal tidak sinkron. Dokumen hanya dienkripsi jika Kunci aktif; gunakan cadangan sebelum menghapus data aplikasi. Salinan raster tidak mempertahankan formulir/tanda tangan digital PDF asli. Batas 25 MB per impor, 20 halaman, 100 MB per dokumen, 250 MB koleksi.

## Build dan deploy

Repo adalah sumber kebenaran. Perubahan berada pada branch `feat/ios-workspace-landing-android-beta` selama pengembangan. `landing.html` adalah landing, `index.html` workspace, `worker.js` menyajikan aset dari KV, `wrangler.toml` konfigurasi Cloudflare.

1. Staging aset OCR yang dipin: `python3 scripts/fetch-ocr-assets.py`.
2. Jalankan `node scripts/prepare-release.mjs` untuk revision web baru (berikan file metadata APK baru hanya setelah verifikasi installer dan CDN). Commit revision dan manifest. Gunakan environment deployment yang sudah ada dan jalankan `node scripts/deploy.mjs`, dengan manifest rilis dipublikasikan terakhir. Aset OCR dan APK diverifikasi SHA-256 sebelum upload.
3. Jika worker berubah, deploy `worker.js` dengan `wrangler.toml`. Izin kamera hanya untuk origin aplikasi; mikrofon dan lokasi diblokir. Endpoint aset tidak menerima POST.
4. Verifikasi kedua domain, gunakan file uji sintetis.

Vendor PDF.js sebelumnya sudah tersedia di KV. Jangan memasukkan token, keystore, file APK atau data pengguna dalam repo.

## APK

APK resmi didistribusikan lewat Cloudflare R2 CDN, bukan GitHub. Metadata publik `downloads/android.json` menyediakan 1.0.13 sebagai pembaruan opsional atas permintaan pemilik. Uji startup, kamera, Sharesheet dan biometrik di perangkat fisik masih diperlukan. Pembaruan native menggunakan CDN langsung di APK 1.0.8+, sedangkan update tampilan menggunakan revision dan Muat ulang dalam aplikasi. Rilis wajib mengikuti prosedur di android/README.md. Instal di atas versi lama tanpa uninstall dan jangan hapus data. Lihat `android/README.md` untuk build dan metadata.

## QA

Browser Playwright dan Chrome memakai dokumen sintetis; tes mencakup alur scanner, editor, koleksi, gesture, PDF, kompresi, OCR aktual/offline, enkripsi, serta bridge Android mock dan static guard. Pengujian browser bukan pengujian hardware Android.
