# Benchmark awal simpan Markvacy — 1 Januari 2027

Fixture sintetis JPG 4000×3000 (12 MP), satu halaman, watermark, simpan lalu ubah tujuan dan simpan pada ID yang sama. Chromium headless, tiga browser context independen, viewport mobile, reduced motion. Pengukuran fungsi penyimpanan aktual (tidak termasuk dwell UI). Ini pengukuran cloud awal, bukan benchmark Android fisik. Tidak ada dokumen pribadi atau upload. Jalankan `TANDA_TEST_SITE="$PWD" CHROMIUM_PATH=/path/to/chromium node scripts/benchmark-save.mjs`; `BENCH_HTML` dapat memilih HTML baseline lokal.

| Pengukuran | Sebelum (ms, 3x) | Sesudah (ms, 3x) | Median |
|---|---:|---:|---|
| Simpan pertama | 1888, 917, 1012 | 1470, 1028, 1283 | 1012 → 1283; belum terbukti lebih cepat, beban mesin bervariasi |
| Simpan ulang setelah edit watermark | 1411, 1183, 1118 | 555, 671, 492 | 1183 → 555 (~53% lebih singkat) |
| Decode halaman aktif, pertama | 352, 72, 81 | 0, 0, 0 | sumber canvas sudah tersedia |
| Encode PNG sumber saat simpan ulang | 2 kali encode (sumber + hasil) | 1 kali (hasil) | source hash sama |

Profil menunjukkan encode PNG adalah beban dominan. Source cache hanya menggunakan blob yang sudah dinormalisasi setelah save berhasil; batas 32 MB, dibersihkan saat mengganti/menutup dokumen, tidak diisi pada sesi terkunci. Tidak mengubah kualitas, crop, ukuran, format, kuota, enkripsi, dan source/edit recipe. Langkah berikutnya: profiling 1/5/20 halaman pada perangkat aktual, pemrosesan off-main-thread dengan Worker/OffscreenCanvas, optimasi metadata IndexedDB, lalu evaluasi WASM jika diperlukan. Jangan mengklaim target 30% secara umum sebelum benchmark lebih luas.

## Reopen dan perubahan kecil (pengujian tambahan)

Fixture sintetis PNG padat 4000×3000 (sumber 22,28 MB, hasil 23,05 MB), Chromium cloud, tiga percobaan masing-masing. Dokumen ditutup lalu dibuka ulang, tujuan watermark diedit, kemudian simpan perubahan metadata tanpa mengubah piksel. Waktu fungsi penyimpanan aktual, tanpa waktu tampilan dialog.

| Alur | Sebelum (ms) | Sesudah (ms) | Median |
|---|---:|---:|---|
| Ubah watermark setelah dibuka kembali | 2934, 3301, 3582 | 1763, 1679, 1737 | 3301 → 1737 (47,4% lebih singkat) |
| Simpan metadata saja setelah buka ulang | 3174, 3390, 3561 | 130, 117, 138 | 3390 → 130 (96,2% lebih singkat) |
| Buka catatan lama, validasi sumber | 547, 510, 483 | 803, 795, 616 | 510 → 795 (tambahan validasi satu kali) |

Sumber lama PNG diverifikasi bentuk/ukuran/opacity saat decode. Catatan internal baru ditandai agar halaman yang resep dan geometri tidak berubah dapat dipakai ulang tanpa decode/encode. Hasil perubahan watermark tetap memerlukan encode PNG; tidak ada perubahan ke kualitas lossy. Metadata saja tidak membutuhkan encoding. Penanda dihapus saat pengelolaan halaman, kunci atau pemulihan yang tidak terjamin. Sesi terkunci tidak menggunakan cache reuse. Hash sumber dan halaman tidak berubah pada pengujian.

Reproduksi: `TANDA_TEST_SITE="$PWD" CHROMIUM_PATH=/path/to/chromium node scripts/benchmark-reopen-save.mjs`. Angka cloud tidak menjamin waktu pada HP pengguna; uji Android fisik masih diperlukan.

### Import feedback and duplicate decode avoidance
The import dialog appears before file reading, including the native picker return handoff when supported. The pending bar shows activity while the real step is in progress; photo validation counts actual decoded pictures, and PDF imports show the first-page preparation phase. The first validated photo is reused for preview, avoiding its second decode. Saved-document opening, scanner image decoding and append-pages processing also use the same modal. No document content is sent to a server. Android export success is reported by the native writer rather than duplicated by the web export-preparation toast.
