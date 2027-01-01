# Rencana update Markvacy — 1 Januari 2027

Status: disetujui. Progress simpan/ekspor konsisten, toast kontekstual, reuse sumber setelah buka ulang dan halaman tak berubah sudah diterapkan; perbaikan lain masih backlog. Detail temuan: [audit iOS](AUDIT-IOS-2027-01-01.md).

## A0. Progress simpan/ekspor — selesai
- Penghitung fase kerja yang selesai, bukan perkiraan waktu palsu, label fase/halaman aktual, indikator aktivitas pada sisa track yang bergerak terus tanpa jeda kosong dan transisi fill 220 ms; sukses terlihat sekitar 340 ms sebelum dialog atau bar menghilang.
- Batal aman sampai commit, error dapat dicoba lagi, reduced motion dihormati. Ekspor singkat tetap tanpa flash.

## A. Penyempurnaan pengalaman iOS
1. Kontras dark mode, terutama CTA OCR. Semantik warna terang/gelap, kontras teks/icon/disabled/fokus.
2. Kompres PDF: picker ukuran bergaya iOS, baris 44×44 minimum, progres dan hasil jelas.
3. Atur halaman: thumbnail terpilih, area sentuh 44×44, toolbar konteks satu/banyak halaman, kurangi kepadatan; style rail minimum 44 px.
4. Konsistensi dialog, topbar, posisi tutup/simpan, tipografi, padding, detent sesuai konten, dan animasi pada editor, scanner, OCR, sensor, PDF.
5. Zoom dan navigasi: pinch-to-zoom/pan/double tap, swipe-back yang mengikuti jari, tanpa konflik tekan-tahan preview/geser crop; alternatif keyboard dan kontrol eksplisit.
6. Motion dan aksesibilitas: token spring, transisi push/pop yang dapat diinterupsi, feedback sentuh serta haptik jika didukung dan diizinkan, reduced motion, pembesaran teks, TalkBack/VoiceOver, light/dark/system.

## B. Performa simpan dan ekspor (prioritas bersama A)
### B0: profil sebelum refactor
Ukur dengan performance.mark/measure hanya timing lokal, tanpa telemetri dokumen: decode/render PDF, encode sumber/hasil, raster watermark, CRC/assembly ZIP/PDF, enkripsi, IndexedDB transaction, memory/long tasks. Fixture sintetis foto 12 MP, 1/5/20 halaman PDF, dokumen terkunci, ekspor PNG/JPG/PDF/ZIP, penyimpanan hampir penuh. Median/p95 dan ukuran file, peak memory bila tersedia, respon UI dan cancel. Ulang di Android fisik kelas menengah dan browser desktop/Safari; baseline belum diukur.

### B1: hilangkan pekerjaan berulang (JavaScript/native browser codec)
**Sudah diterapkan sebagian:** gunakan sumber PNG terverifikasi dari dokumen tersimpan, skip decode/encode halaman yang resep dan geometri identik, dan gunakan canvas sumber halaman aktif yang sudah dinormalisasi; reuse PNG sumber setelah save sukses dalam cache RAM maksimal 32 MB, dibersihkan saat keluar/mengganti dokumen, tidak digunakan untuk sesi terkunci. Hasil watermark tetap dirender dan diencode sesuai resep. Benchmark awal: [PERFORMANCE.md](PERFORMANCE.md).
- storeDocument saat ini decode halaman dan encode PNG sumber; jika watermark/crop aktif, encode PNG hasil kedua. Reuse blob sumber yang sudah dinormalisasi dan dipastikan sama, reuse hasil halaman dengan identitas revisi+resep yang identik; cache sementara terbatas, invalidasi perubahan crop/teks/filter/halaman/lock, tidak pernah menyimpan rahasia di cache persisten.
- pageSource saat ini decode ulang; cache sesi dengan batas bytes/piksel; jangan encode ulang hanya karena rename/move bila perubahan metadata saja.
- openSaveDialog dan transaksi save saat ini getAll records termasuk nilai dokumen. Profil lalu pisahkan metadata ringan/counter kuota dari payload; skema migrasi atomic, backwards/recovery-compatible; CAS revisi dan batas koleksi tetap berlaku.
- Untuk ekspor dari record yang sudah dirasterisasi dan resep/format identik, reuse payload asli jika bisa mempertahankan kontrak format, resolusi, watermark, dan keamanan. Jangan kehilangan source/recipe, orientasi, atau mengubah kualitas diam-diam.

### B2: worker & memori
- Worker + OffscreenCanvas/convertToBlob dengan snapshot pengaturan, fallback aman di browser/WebView tidak kompatibel. Kerja berat decode/render yang kompatibel, watermark, kompresi, CRC ZIP/assembly PDF dijalankan off-main-thread. Gunakan transferable ImageBitmap/ArrayBuffer bila sesuai; concurrency awal 1–2 sesuai memory. File tidak meninggalkan perangkat.
- Progres fase/halaman aktual, cancel sampai commit atomic. Jaga scroll/animasi fluid; tidak mengklaim progres palsu. Format cepat JPG, PNG lossless, PDF/ZIP; kualitas awal identik; opsi kualitas eksplisit. Cleanup canvas/buffer/job ketika selesai, keluar, pembatalan, atau relock.
- PDF tidak dikompresi berkali-kali tanpa perlu; ukur encoder dulu untuk target ukuran, kualitas minimum dan pesan target tidak tercapai tetap berlaku.

### B3: keputusan Rust/WASM berbasis bukti
Tetap JavaScript + browser native codec untuk B1–B2. Rust bukan solusi default untuk encode canvas/IndexedDB/I/O; penerapan Rust-WASM hanya jika profiling masih menunjukkan kernel CPU intensif (perspective warp, filter piksel, CRC/kompresi custom) sebagai bottleneck, dan prototipe worker memberikan peningkatan terukur pada target device tanpa menambah beban startup/memori berlebihan. Benchmark A/B yang sama, termasuk biaya transfer/instansiasi WASM. Jangan membuat backend/server untuk memproses identitas. Fallback JS tetap tersedia. Jangan rewrite app.

### Gate rilis
- Target awal (bukan janji): turunkan median simpan/ekspor paling sedikit 30% dibanding baseline pada dokumen 5/20 halaman; p95 tidak regresi, tidak ada long task >50 ms pada jalur UI selama kerja worker bila dapat dihindari; tidak ada regresi kualitas, resolusi, format, crop, editable source, PDF page sizes, enkripsi, OCR, batas kuota/CAS, atau pembatalan.
- File lokal saja, tanpa upload/telemetri isi. Seluruh regresi existing + tes benchmark sintetis; verifikasi perangkat fisik Android, Safari. Jangan promosikan metadata APK kandidat baru sebelum startup, kamera, share dan update fisik terverifikasi. Publik unduh APK melalui CDN, jangan GitHub.
- Urutan: baseline → B1 → B2 → audit ulang → hanya jika diperlukan B3; A dapat diuji per kelompok tanpa mengganggu editor.
