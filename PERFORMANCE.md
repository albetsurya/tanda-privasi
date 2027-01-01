# Benchmark awal simpan Markvacy — 1 Januari 2027

Fixture sintetis JPG 4000×3000 (12 MP), satu halaman, watermark, simpan lalu ubah tujuan dan simpan pada ID yang sama. Chromium headless, tiga browser context independen, viewport mobile, reduced motion. Pengukuran fungsi penyimpanan aktual (tidak termasuk dwell UI). Ini pengukuran cloud awal, bukan benchmark Android fisik. Tidak ada dokumen pribadi atau upload. Jalankan `TANDA_TEST_SITE="$PWD" CHROMIUM_PATH=/path/to/chromium node scripts/benchmark-save.mjs`; `BENCH_HTML` dapat memilih HTML baseline lokal.

| Pengukuran | Sebelum (ms, 3x) | Sesudah (ms, 3x) | Median |
|---|---:|---:|---|
| Simpan pertama | 1888, 917, 1012 | 1470, 1028, 1283 | 1012 → 1283; belum terbukti lebih cepat, beban mesin bervariasi |
| Simpan ulang setelah edit watermark | 1411, 1183, 1118 | 555, 671, 492 | 1183 → 555 (~53% lebih singkat) |
| Decode halaman aktif, pertama | 352, 72, 81 | 0, 0, 0 | sumber canvas sudah tersedia |
| Encode PNG sumber saat simpan ulang | 2 kali encode (sumber + hasil) | 1 kali (hasil) | source hash sama |

Profil menunjukkan encode PNG adalah beban dominan. Source cache hanya menggunakan blob yang sudah dinormalisasi setelah save berhasil; batas 32 MB, dibersihkan saat mengganti/menutup dokumen, tidak diisi pada sesi terkunci. Tidak mengubah kualitas, crop, ukuran, format, kuota, enkripsi, dan source/edit recipe. Langkah berikutnya: profiling 1/5/20 halaman pada perangkat aktual, pemrosesan off-main-thread dengan Worker/OffscreenCanvas, optimasi metadata IndexedDB, lalu evaluasi WASM jika diperlukan. Jangan mengklaim target 30% secara umum sebelum benchmark lebih luas.
