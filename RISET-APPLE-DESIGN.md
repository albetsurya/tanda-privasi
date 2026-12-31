# Riset Apple Design untuk Watermark KTP

Sumber utama: skill apple-design Emil Kowalski (aiforui.dev/skills/apple-design), prinsip WWDC Designing Fluid Interfaces, dan Apple Human Interface Guidelines.

## Temuan terpenting
1. Gesture 1:1 dan respons pointer-down. Elemen mengikuti jari persis dari titik pegang, dan umpan balik visual mulai saat ditekan, bukan saat dilepas.
2. Momentum projection. Saat dilepas, kecepatan jari diproyeksikan dengan decelerationRate 0.998, lalu elemen mendarat di target terdekat dari titik proyeksi, bukan titik lepas.
3. Interruptible. Setiap transisi bisa ditangkap dan dibalik di tengah jalan, animasi selalu mulai dari nilai yang sedang tampil, kecepatan diteruskan, tidak di-reset nol.
4. Spring, bukan durasi tetap. Parameter damping dan response. Sheet damping 0.8 response 0.3, pindah posisi damping 1.0 response 0.4, rotasi damping 0.8 response 0.4. Bounce hanya bila gesture membawa momentum.
5. Materials dan depth. Lapisan fungsional memakai material tembus cahaya dengan blur dan saturasi, teks vibrancy, bayangan lembut berlapis, hierarki lewat kedalaman bukan garis keras.
6. Typography. SF system font, skala semantik Large Title 34, Title 28/22/20, Headline 17 semibold, Body 17, tracking rapat untuk teks besar.
7. Layout. Margin 16/20, grid 4/8, target sentuh minimum 44x44, safe area, radius besar kontinu 12 sampai 28.
8. Warna semantik dan dark mode. Latar berjenjang, aksen sistem, sheet gelap lebih terang satu tingkat untuk kedalaman.
9. Kontrol iOS. Segmented control, switch, slider, sheet bawah dengan grabber yang bisa ditarik, grouped list inset.
10. Accessibility. Kontras, target besar, label jelas, hormati reduced motion, teks bisa membesar tanpa hierarki runtuh.

## Penerapan ke Watermark KTP
- Pratinjau dokumen jadi fokus penuh, chrome editor melayang sebagai material blur di atasnya, sesuai deference.
- Watermark digeser 1:1 dari titik pegang, dilepas dengan momentum dan spring, bisa ditangkap lagi di tengah gerak.
- Sheet pengaturan bawah ditarik dengan spring damping 0.8, flick menentukan snap terbuka atau tertutup lewat proyeksi momentum.
- Kontrol gaya iOS: segmented untuk mode, switch kapital, slider ukuran rotasi opasitas, pilihan warna sebagai swatch.
- Tombol merespons pointer-down dengan skala halus, transisi interruptible.
- Dark mode mengikuti sistem, material dan warna semantik menyesuaikan.
- Tipografi sistem, hierarki Large Title ke Footnote, margin 16/20, target 44.

## Batas prototipe
PDF dirender halaman pertama saja di prototipe ini. Versi live mendukung sampai 20 halaman, jadi pemasangan nanti perlu mempertahankan pipeline PDF yang sudah ada dan mengganti lapisan UI/UX-nya saja.

## Cara memasang nanti
Ganti lapisan UI editor di repo watermark.askstudio.web.id dengan prototipe app/index.html ini, pertahankan pipeline PDF 20 halaman dan unduhan blob yang sudah ada, deploy Cloudflare setelah persetujuan, lalu APK WebView otomatis mengikuti karena memuat situs live. Naikkan versi APK hanya bila ikon atau nama berubah.

## Referensi visual tambahan (31 Des 2026)
Contoh dua layar iPhone dari pengguna: latar putih bersih, status bar 9:41 dan Dynamic Island, avatar bulat kiri atas, search/filter lingkaran putih kanan atas, kartu bertumpuk miring radius besar bayangan lembut, judul semibold tengah, subjudul abu kecil, tombol pill biru, tab bar melayang pill putih blur, tombol tambah lingkaran hitam kanan bawah, kartu koleksi radius sangat besar dengan kolase dan lapisan blur berwarna serta tombol tambah putih, avatar bertumpuk. Bahasa visual ini diterapkan ke beranda, dokumen, editor, dan pengaturan Tanda Privasi.

## Mobile editor tanpa title header (31 Des 2026)

Sumber: skill apple-design Emil Kowalski (aiforui.dev/skills/apple-design) dan pola Apple HIG untuk navigation bar, toolbar, materials, safe area, dan SF Symbols.

Kesimpulan riset:
- Large title cocok untuk layar top-level yang berorientasi daftar/koleksi dan menyusut menjadi inline title saat scroll. Editor utilitas yang padat justru memakai inline title atau tanpa title agar ruang pertama dipakai konten, bukan chrome.
- Prinsip deference: konten adalah fokus, chrome mundur. Navigation/toolbar iOS modern melayang sebagai material blur di atas konten, bukan blok header besar yang mendorong konten ke bawah.
- Toolbar bawah adalah rumah aksi utama di mobile karena dekat jempol dan menghormati safe area bawah. Aksi sekunder cukup ikon standar 44x44 dengan label aksesibilitas, tanpa teks yang mengulang konteks aplikasi.
- Safe area atas/bawah tetap dihormati, margin konten 16, grid 8, target sentuh minimum 44, tipografi semantik sistem, warna semantik dan dark mode berjenjang.
- Ikon mengikuti bahasa SF Symbols: garis konsisten, ujung membulat, kesejajaran optik, satu bobot stroke. Logo brand tetap stamp-mark asli.
- Motion apple-design: respons sejak pointer-down, transisi spring yang bisa diinterupsi dari nilai tampil, momentum hanya untuk gesture, materials blur, dan reduced motion dihormati.

Penerapan ke Tanda Privasi mobile/Android WebView:
- Teks header dihapus di mobile: nama brand, label "Diproses di perangkat", label tombol Privasi, intro title halaman "Jaga dokumen privasimu", subjudul intro, judul seksi Pratinjau, judul wizard, dan footer tidak ditampilkan.
- Yang tersisa di atas hanya logo stamp-mark kecil dan satu tombol ikon kunci standar 44x44 dalam toolbar material blur melayang. Nama aplikasi tetap ada di title dokumen, manifest, dan label aksesibilitas.
- Pratinjau dokumen langsung menjadi fokus pertama, diikuti segmented Sebelum/Sesudah, aksi file, kontrol wizard Isi/Tampilan/Hasil, dan download bar bawah.
- Desktop tetap mempertahankan header ringkas dan intro karena ruangnya cukup dan konteks halaman web lebih jelas.
- Fitur asli tidak berubah.

- Pratinjau bukan bottom sheet kecil: di mobile pratinjau mengisi area utama layar sebagai kanvas editor, pengaturan berada di sheet terpisah yang mengintip 62px, ditarik/diketuk untuk membuka di atas pratinjau, lalu ditutup kembali tanpa mengecilkan pratinjau secara permanen. Snap sheet memakai proyeksi momentum dari kecepatan lepas. Download bar tetap melayang di bawah sheet.

## Pilihan tema Terang/Gelap/Ikuti sistem (31 Des 2026)
- Kontrol segmented gaya iOS di toolbar material blur: ikon matahari (Terang), bulan (Gelap), lingkaran separuh (Ikuti sistem), SVG garis stroke 1.8 standar SF Symbols style, indikator pill meluncur spring, target sentuh 44px, tanpa teks header di mobile.
- Default Ikuti sistem. Pilihan tersimpan di localStorage perangkat (`tanda-privasi-theme`) dan diterapkan sebelum render pertama agar tidak berkedip. Mode sistem mengikuti perubahan prefers-color-scheme secara langsung.
- Variabel warna semantik berjenjang untuk terang dan gelap, color-scheme dan theme-color mengikuti tema efektif. Transisi tema halus 350ms, dimatikan saat prefers-reduced-motion.
- Fitur asli dan pratinjau mobile besar tidak berubah.

## Pilih foto banyak sekaligus (31 Des 2026)
- Satu aksi "Pilih dokumen" membuka action sheet gaya iOS dengan pilihan File dan Foto (plus Batal), bukan aksi terpisah. Pilihan Foto memakai input `accept="image/*" multiple`, di Android membuka galeri/foto. Maksimal 20 foto, 25 MB per foto, total 100 MB, semua divalidasi bisa didecode sebelum mengganti dokumen saat ini, file tetap lokal.
- Setiap foto menjadi halaman yang dinavigasi dengan kontrol Foto n dari N yang sama seperti halaman PDF. Foto disimpan sebagai File dan didecode satu per satu saat ditampilkan/diekspor agar memori ringan. Watermark yang sama diterapkan ke semua foto.
- Unduh JPG/PNG untuk foto yang ditampilkan, PDF semua foto, atau ZIP semua foto sebagai PNG. ZIP ditulis lokal tanpa library (store, CRC32) di perangkat.

## Konsistensi UI Markvacy (31 Des 2026)
- Design read: utilitas dokumen pribadi, bukan halaman pemasaran. Fokus visual pada dokumen dan koleksi; energi 1, ritme 2, motion 2. Biru untuk aksi, material kaca untuk navigasi dan lapisan sementara; konten formulir memakai permukaan solid.
- Skala teks: 16–17 px untuk kontrol isi dan judul navigasi, 13 px keterangan, 11–12 px dock (tidak lagi 9 px). Margin 16–20 px, gap kelipatan 4/8, target interaksi minimum 44 px.
- Folder Baru berupa alert terpusat; Simpan berupa sheet pada ponsel, dialog terpusat pada desktop. Batal dan Simpan di header, jenis dokumen dalam dua baris radio, isi dapat digulir saat keyboard muncul. Data lokal dan nama database tidak diubah.
- Detent panel editor stabil antartab, dibatasi ruang layar supaya pratinjau tetap cukup besar. Tujuan/penerima terlihat, tanggal + kapital sebaris. Layar pendek tetap bisa menggeser isi panel; pratinjau penuh tetap tersedia. Lima alat tampilan terlihat serentak pada lebar normal.
- Scanner memakai topbar terpusat, target 44 px, ilustrasi fungsional, filter segmented. Crop manual, pemrosesan dan penyimpanan lokal tetap sama.
- Animasi spring tetap dapat dibalik saat bergerak; perpindahan tab tidak mengubah detent, transisi biasa 180–260 ms tanpa pantulan. Reduced motion tetap dihormati.
- Audit Anti-Slop: tidak ada klaim, testimoni, jaringan upload maupun fitur baru palsu. Bentuk dan aksen dipilih untuk alur dokumen, bukan hiasan; dialog dan input diuji pada mobile terang/gelap, desktop, keyboard virtual simulasi dan reduced motion. Tes regresi scanner, koleksi, ekspor, PDF, navigasi dan state folder melindungi fungsi yang sudah ada. Kamera fisik Android/iOS dan keyboard fisik tidak diuji.

## Live preview watermark dan ekspor (31 Des 2026)
- Design read tetap utilitas dokumen Apple-inspired, energy 1 / rhythm 2 / motion 2. Fokus tetap kanvas; teks dan alat gaya mengubah kanvas langsung tanpa toggle lintas tab.
- Scan memulai dengan tujuan kosong dan dapat diekspor tanpa watermark. Saat mengisi tujuan, tanggal, atau mengubah gaya, editor otomatis menampilkan hasil dan pindah ke Sesudah; jika tujuan/tanggal belum lengkap, beri petunjuk dan tahan ekspor watermark utama sampai valid.
- Hasil hanya mengatur format dan menjelaskan keluaran. Ekspor tanpa watermark menjadi tindakan sekunder eksplisit dengan konfirmasi, tidak mengubah pengaturan preview. Ekspor utama tetap mengambil watermark meskipun pengguna sedang membandingkan Sebelum. Salinan permanen yang sudah berwatermark tidak dapat diklaim sebagai dokumen tanpa watermark.
- Reset tampilan berada dalam Tampilan; simpan setelah perubahan secara default memilih salinan berwatermark. Dokumen asli tetap tidak ditimpa. Input tujuan/penerima tidak dibawa ke dokumen baru.
- Gate scoped Anti-Slop: tidak ada kontrol tersembunyi yang wajib diaktifkan, tidak ada ungkapan pemasaran/claim, seluruh aksi diuji dengan dokumen sintetis. Tes memastikan hasil PNG berwatermark dan tanpa watermark cocok piksel dengan preview masing-masing; keyboard, dark mode dan ukuran 320–1440 px tetap didukung.

## Aksen hijau dan panel yang bisa diperluas (31 Des 2026)
- Apple-inspired utility; energy 1, rhythm 2, motion 2. Logo stamp teal menjadi dasar accent emerald: #176f58 (light), #68d8b6 (dark), #146b53 untuk CTA dengan teks putih. Aksi destruktif tetap merah, konten dan tombol sekunder tetap netral; warna folder dan tinta watermark independen.
- Tombol utama, state aktif, radio/switch, slider, fokus, indikator scanner, count badge dan CTA landing memakai token warna yang konsisten. Kontras CTA diverifikasi minimal 4.5:1 dalam dua tema.
- Detent reguler hingga 350 px, expanded hingga 430 px; pada ponsel kecil ukuran disesuaikan viewport. Ketuk chevron/grabber atau tarik naik/turun; tab mempertahankan detent, ketuk tab aktif menutup. Spring tetap bisa diinterupsi. Drag snap menghormati batas preview dan dock, reduced motion, serta layar pendek.
- Gate scoped Anti-Slop: warna hanya untuk hierarki dan fokus, tidak menambah dekorasi; fungsi input dan ekspor tetap, state aktif terbaca, tidak overflow, pemeriksaan browser pada 320/390/430/768/1440 px dan dark mode, termasuk detent dengan pointer dan keyboard.

## Fokus input tanpa border ganda (31 Des 2026)
- Input komposit (Folder Baru dan Cari) menampilkan satu outline emerald pada wadah, bukan pada elemen teks internal. Tombol clear tetap punya fokus keyboard sendiri.
- Field mandiri memakai satu outline emerald yang terlihat tanpa bayangan atau garis kedua. Forced colors tetap memakai Highlight. Tes memastikan child border/outline/shadow nol dan wrapper outline aktif pada empat viewport, termasuk dark mode dan simulasi keyboard.

## Popover tema dan navigasi folder (31 Des 2026)
- Pemilih Terang/Gelap/Sistem muncul dekat tombol menu atas, memakai popover material 280 px dengan label dan segmented control. Tidak ada backdrop gelap; tutup dari Selesai, sentuhan luar, Escape atau Back. Preferensi tema tetap tersimpan lokal.
- Buka folder dan selesai membuat folder memakai perpindahan konten ke kiri dari kanan; kembali memakai arah sebaliknya. Topbar actions dan dock tetap stabil; konten asli tidak diduplikasi. Geser dari 44 px tepi kiri untuk kembali; gerakan mengikuti pointer, bisa dibatalkan dengan menggeser balik/drag pendek, dan scroll vertikal tetap dapat dilakukan.
- Gate scoped: fokus input tunggal; popup tema ter-anchored pada empat viewport, pilihan diterapkan langsung, dismissal keyboard/outside berfungsi. Transisi folder tidak menyentuh data; reduced motion mengikuti preferensi. Pengujian browser menggunakan pointer sintetis, gestur OS fisik Android/iOS belum diuji.

## Landing Markvacy dan Android 1.0.5 (31 Des 2026)
- App Store-inspired landing: energy 1 / rhythm 2 / motion 2. Identitas aplikasi dengan ikon asli, fakta produk yang terukur (gratis, lokal, web dan APK), dua aksi utama yang jelas, ilustrasi dokumen sintetis, grouped list dan informasi privasi. Satu CTA ASK Studio di bagian bawah untuk referral jasa, bukan iklan di editor; parameter UTM memisahkan sumber trafik tanpa memasang pelacak tambahan.
- APK 1.0.5, nama launcher Markvacy, package ID dan signing certificate tetap sama, origin WebView lama dipertahankan untuk menjaga koleksi lokal. Distribusi langsung melalui downloads.askstudio.web.id, bukan GitHub; metadata SHA-256 cocok dengan file yang disajikan. Instalasi perangkat fisik belum diuji.
- Logo workspace web dan menu titik tiga memiliki navigasi ke landing; editor meminta konfirmasi jika ada perubahan belum disimpan. Aksi tersembunyi di AndroidBridge.
- Scoped gate: layout dan link diperiksa pada layar 320–1440 px, light/dark, akses keyboard, tidak ada statistik atau testimonial buatan; metadata unduhan memvalidasi host, path, versi dan hash. Konten ilustrasi diberi label; CTA ASK Studio sesuai layanan, tidak ada formulir konsultasi gratis atau gate berbayar.

## Crop foto dan pemilih opsi/tanggal bertema (31 Des 2026)
- Panel tetap stabil; chevron terpisah dihapus, grip dapat ditarik. Crop tersedia pada kanvas foto dan menu editor, layar penuh dengan batas empat sudut, drag area, reset, batal, terapkan. Crop foto per halaman disimpan sebagai koordinat relatif, tidak mengubah file asli. Hasil preview, PNG/JPG, PDF/ZIP dan simpan lokal konsisten; PDF yang diimpor tetap memakai alur lama tanpa crop.
- Dropdown format, kerapatan, dan folder tujuan menggunakan popover dengan checkmark; pilihan tanggal berupa kalender Markvacy dengan bulan/tahun, hari ini/hapus, navigasi keyboard. Native field hanya backing value; tidak membuka UI Android putih. Light/dark dan tone emerald dipertahankan. Android Back menutup dialog aktif.
- Scoped Anti-Slop: fungsi nyata diuji pada data sintetis, tidak menambah tracker/upload, tidak ada klaim palsu, fokus keyboard dan reduced motion terjaga, empat viewport diuji. Crop diuji per foto, ukuran output dan penyimpanan tidak mengubah dokumen asli. Pengujian perangkat fisik belum dilakukan.

## Konfirmasi internal dan Android Back (31 Des 2026)
- Rujukan Android: [WebChromeClient.onJsConfirm](https://developer.android.com/reference/android/webkit/WebChromeClient#onJsConfirm(android.webkit.WebView,%20java.lang.String,%20java.lang.String,%20android.webkit.JsResult)). Dialog JavaScript bawaan WebView muncul dengan nama origin ketika aplikasi tidak menyediakan dialog sendiri.
- Ganti seluruh konfirmasi internal dengan alert Markvacy terpusat, mengikuti tema, memakai judul dan deskripsi ringkas serta tombol Batal/Aksi. Aksi destruktif merah, aksi lain emerald. Back/Escape membatalkan alert terlebih dahulu, tidak membuang perubahan; hanya persetujuan eksplisit menjalankan aksi. Fokus kembali setelah pembatalan.
- Guard sebelum meninggalkan tab browser tetap ada untuk perubahan belum disimpan; dialog penutupan tab dan izin sistem memang dikontrol OS/browser, bukan CSS aplikasi.
- Scoped Anti-Slop review: keputusan kehilangan data tetap eksplisit; tidak ada dialog ganda, aksi tersembunyi atau perubahan penyimpanan. Alert diuji dengan dokumen sintetis di light/dark, lebar 320–1440 px, Back simulasi Android, keyboard, ekspor dan penghapusan. Tidak ada pengujian perangkat Android fisik.

## Konsistensi tombol dan pembaruan Android (31 Des 2026)
- Design read: utilitas dokumen pribadi, bahasa Apple-inspired dengan energi 1, ritme 2, motion 2. Tombol Tambah dokumen menjadi referensi token action: warna emerald solid, kapsul, bobot 600, 48 px (44 px untuk toolbar), padding dan respons tekan konsisten. Tombol ikon dock tetap bundar; aksi sekunder netral, alert dan segmented tetap mengikuti hierarki komponennya. Tidak semua kontrol dibuat pill: field dan list tetap sesuai fungsi.
- Scanner memakai Lanjutkan, Simpan halaman, Gunakan halaman sebagai CTA primer. Setelah halaman siap, tambah foto menjadi sekunder agar tindakan selesai jelas. Simpan editor, Simpan dialog, dan Terapkan crop memakai gaya yang sama.
- APK 1.0.6 membaca versi melalui bridge; metadata resmi dicek saat mulai dan saat kembali aktif setelah minimal satu jam. Banner hanya dalam koleksi, tanpa mengganggu editor. Menu Periksa pembaruan menyediakan state loading, terbaru, tersedia, koneksi gagal dan fallback APK lama. Unduh melalui CDN resmi hanya setelah klik, bukan instalasi diam-diam. Bridge menolak origin/path lain dan versi yang tidak lebih baru; Android memverifikasi signature serta meminta konfirmasi instalasi. Dokumen lokal tidak dikirim, origin dan signing tetap sama.
- Scoped Anti-Slop: alasan radius dan warna ditetapkan menurut peran aksi; tidak ada aset/fitur palsu, CTA spesifik, tidak ada upload, reduced motion, kontras dan fokus dipertahankan. QA browser menguji scanner, crop, editor, simpan, ekspor, empat viewport light/dark dan alur pembaruan native bridge simulasi. APK ditandatangani dengan sertifikat versi sebelumnya; instalasi fisik belum diuji.

## Magnifier scanner dan koleksi dokumen (31 Des 2026)
- Design read: utilitas scan pribadi, Apple-inspired, energy 1/rhythm 2/motion 2. Fokus ada pada dokumen; lingkaran magnifier 116 px hanya aktif saat sudut ditarik, membesarkan sumber 3× dengan crosshair, otomatis di sisi berlawanan jari. Offset sentuhan dipertahankan supaya titik tidak melompat; pointer up/cancel/lost capture menutup magnifier, panah keyboard menggeser sudut (Shift untuk langkah kecil). Tidak menambah animasi dekoratif.
- Penyebab overlay di hasil scan: assignment `SVGElement.hidden` tidak mengatur atribut HTML hidden. Gunakan toggleAttribute dan CSS berbasis mode; filter menampilkan hanya kanvas hasil transformasi, overlay/handle kembali saat Atur sudut.
- Thumbnail halaman pertama asli di daftar dokumen, 60×64 px dengan contain agar tidak memotong isi. Diturunkan dari IndexedDB hanya ketika terlihat, cache RAM kecil dan dibatasi, fallback ikon saat gagal. Tidak ada perubahan schema, unggahan, maupun modifikasi dokumen tersimpan. Klik thumbnail/nama membuka dokumen.
- Folder kosong tanpa kertas; satu atau dua dokumen menampilkan satu atau dua kertas; tiga ke atas maksimal tiga. Jumlah aktual tetap ditulis. Ilustrasi folder tidak menampilkan dokumen pribadi di luar folder. Grid menjaga tinggi baris alami dan scroll daftar panjang.
- Scoped Anti-Slop: alasan magnifier dan ilustrasi terkait fungsi nyata; thumbnail punya ukuran tetap, nama aksesibel diwarisi tombol dokumen, tidak ada kontrol palsu atau klaim baru. Screenshot sintetis light/dark dan QA 320/390/1440 px memastikan lensa presisi, overlay benar-benar tersembunyi, jumlah kertas akurat, thumbnail dokumen lama muncul dan penghapusan memperbarui hitungan. Tidak ada pengujian perangkat Android fisik.

## Inspector adaptif per alat (31 Des 2026)
- Design read: editor dokumen pribadi, Apple-inspired energy 1/rhythm 2/motion 2. Dokumen tetap menjadi fokus, panel dan dock menyatu secara visual. Tinggi panel dihitung dari pengukuran judul dan konten aktif, bukan detent tetap. Batas regular mempertahankan ruang preview, expanded hanya jika konten memang terpotong; pegangan menutup panel yang sudah pas atau memperluas panel yang membutuhkan scroll. Spring yang sama mempertahankan kontinuitas saat tab/alat berubah; resize observer menangani perubahan isi, format, dan viewport; reduced motion langsung ke tinggi tujuan.
- Ganti judul generik dengan Isi watermark, Tampilan watermark, Format hasil. Rail tampilan memakai segmented control tunggal, bisa digulir di layar sempit, target sentuh 44 px, warna aktif konsisten dengan kontrol sebelum/sesudah. Hapus padding kosong di atas kontrol. Warna tinta punya swatch kecil yang dapat dipilih kustom melalui kontrol warna perangkat, nilai HEX, dan lima preset warna aktual yang langsung memperbarui kanvas; reset mengembalikan nilai awal.
- Informasi ekspor sesuai format terpilih, termasuk peringatan PDF raster dan hilangnya fitur dokumen asli saat PDF dipilih. Tidak ada teks pengulangan yang memenuhi panel. Tidak mengubah data lokal maupun proses ekspor.
- Scoped Anti-Slop: tinggi berdasar konten, radius dan warna mengikuti jenis kontrol, tidak ada aksi palsu atau kartu dekoratif; ruang ekstra kembali ke pratinjau. Aksi ekspor/simpan, fokus, akses keyboard, dark/terang, perangkat sempit/panjang, gestur pegangan dan reduced motion diuji menggunakan dokumen sintetis. Pilihan warna kustom memakai picker OS; preset tersedia tanpa picker. Instalasi atau gestur perangkat fisik belum diuji.

## Loading state dan simpan eksplisit (31 Des 2026)
- Design read: editor dokumen pribadi, Apple-inspired energy 1/rhythm 2/motion 2. Feedback ditempatkan pada aksi dan area yang dikerjakan, bukan overlay layar penuh. Spinner kecil menggantikan label/ikon tombol saat sibuk, ukuran tetap, warna kontekstual, status menggunakan warna netral (bukan warna error). Reduced motion memakai indikator statis dan teks.
- Simpan memuat folder dulu, menunggu pemrosesan halaman dengan progres aktual, lalu transaksi penyimpanan lokal. Input/radio/selector dan Batal dikunci selama transaksi, duplikasi klik dicegah. Error tetap ditampilkan dalam dialog; tombol kembali dapat digunakan untuk retry. Indikator progres hanya menghitung halaman yang sudah disiapkan plus transaksi penyimpanan, bukan angka waktu palsu.
- Feedback nyata ditambahkan pada buka koleksi, impor file/foto/PDF, buka dokumen lokal, perpindahan halaman, ekspor PNG/JPG/PDF/ZIP, buat/hapus folder dan hapus dokumen, baca/putar foto scan, koreksi perspektif, filter, simpan/gunakan halaman scan, crop, dan cek pembaruan. Pembuatan thumbnail memakai placeholder ikon dokumen selama decode lokal. Navigasi, perubahan teks/warna, dan aksi langsung tidak diberi delay buatan.
- Scoped Anti-Slop: kontrol disabled ketika sibuk, indikator scoped dan dibersihkan pada sukses atau gagal, nama aksesibel dan status tersedia, tidak ada pemuatan palsu. QA dengan latensi lokal sintetis memeriksa status, progres, kegagalan encode dan retry, keberhasilan simpan/ekspor, buka/hapus, scan, viewport light/dark. Dokumen tetap hanya tersimpan setelah persetujuan pengguna melalui Simpan; autosave draf belum diaktifkan agar KTP/dokumen sensitif tidak tersimpan diam-diam.

## Penyempurnaan indikator aktivitas (31 Des 2026)
- Apple HIG: [Progress indicators](https://developer.apple.com/design/human-interface-guidelines/progress-indicators), [Loading](https://developer.apple.com/design/human-interface-guidelines/loading), [Buttons](https://developer.apple.com/design/human-interface-guidelines/buttons). Design read tetap energy 1/rhythm 2/motion 2: feedback sekecil area yang benar-benar memproses pekerjaan.
- Satu glyph radial 12 bilah, steps(12) dan tint sesuai tema. Tombol menampilkan spinner berdampingan dengan label bila ruang cukup; dock Ekspor mempertahankan label bawah. Kontrol ikon kecil memakai spinner saja. Status pendamping berupa teks, bukan spinner kedua. Setelah 140 ms baru tampil untuk operasi yang masih berjalan; scanner beresolusi besar menampilkan indikator sebelum kerja CPU berat. State disabled/aria-busy berlaku segera; tidak ada delay palsu untuk memperpanjang kerja.
- Simpan dan ekspor PDF/ZIP memakai satu progress bar deterministik berdasarkan halaman yang telah diproses, ditambah tahapan akhir transaksi/penyusunan. Operasi yang durasinya tidak diketahui memakai spinner. Teks menjelaskan tahap aktual; indikator hilang pada sukses, gagal, atau batal. Reduced motion memakai glyph statis dan teks.
- Simpan dan ekspor dapat dibatalkan secara kooperatif sebelum transaksi IndexedDB atau penyerahan file ke pengunduh sistem. Selama mempersiapkan halaman, Batal meminta pembatalan; setelah commit dimulai, tombol dikunci hingga transaksi selesai. Pembatalan tidak membuat rekaman, folder baru, atau unduhan parsial, dan editor tetap terbuka untuk retry. Android Back pada dialog simpan berfungsi sama. Tidak memotong transaksi yang sedang berjalan dan tidak menambah autosave.
- Scoped Anti-Slop: ukuran tombol tetap, label dan indikator konsisten, tanpa overlay tambahan, tanpa estimasi palsu; tes dengan latensi sintetis menguji loading lambat, operasi cepat tanpa kedipan, simpan gagal/retry, pembatalan sebelum tulis dan sebelum unduh PNG/PDF, serta alur scanner/koleksi di viewport 320/390/430 dan tema terang/gelap. WebView fisik belum diuji.

## Pemilih warna dan tipografi watermark (1 Jan 2027)
- Arah Apple-inspired utility tetap energy 1, rhythm 2, motion 2. Warna tinta adalah konten, bukan aksen UI. Trigger swatch + HEX menggunakan field tematik 48 px; dialog kustom terpusat menggunakan radius 20 px, material permukaan yang sama, tiga slider warna HSL dengan track bermakna, preview swatch, HEX terverifikasi dan dua tindakan eksplisit. Tidak lagi memakai input color native yang menampilkan dialog putih Android. Batal/Back/Escape/outside menyisakan nilai lama; hanya Gunakan menerapkan pilihan, tanpa mengubah file asli.
- Tambah alat Teks pada rail yang sudah ada: Sans serif (system default), Serif dan Monospace dari font perangkat, tanpa font eksternal; picker menampilkan contoh label dengan font tersebut. Segmented toggle B/I/U independen, area sentuh 44 px, indikator aktif dan nama aksesibel. Bold default dipertahankan; garis bawah dicat bersama setiap watermark di canvas dan memakai opasitas/warna/rotasi yang sama. Render tunggal dipakai preview, simpan dan ekspor. Reset mengembalikan semua opsi termasuk font; tidak memperkenalkan autosave, penyimpanan server atau network request.
- Review scoped Anti-Slop: warna, bentuk, label dan tata letak memiliki tujuan yang jelas; tidak ada kontrol dekoratif, ukuran konsisten, light/dark/reduced motion, dialog muat di viewport 320 px, keyboard dan Back membatalkan dengan aman. QA sintetis membandingkan piksel untuk setiap opsi dan PNG hasil ekspor, validasi HEX dan reset. Tidak memakai data identitas asli; perangkat Android fisik belum diuji.

## Dialog progres penyimpanan dan judul editor (1 Jan 2027)
- Design read: Apple-inspired document utility, energy 1 / rhythm 2 / motion 2. Ketika Simpan dikonfirmasi, modal form yang sama berubah menjadi kartu progres 360 px, bukan menumpuk dialog. Nama dan folder tujuan, status halaman aktual, bar progres dan Batal menjadi satu fokus. Pengguna tidak lagi perlu melihat bagian bawah form saat keyboard terbuka. Transisi 180 ms mengikuti reduced motion; kontrol visual tidak bergantung pada timer palsu.
- Progress bertambah hanya ketika halaman selesai dipersiapkan; tahap akhir menulis ke IndexedDB dihitung terpisah. Batal dan Android Back aman sebelum commit atomik, lalu terkunci saat transaksi dimulai. Jika gagal atau dibatalkan, form dengan nama/folder/jenis sebelumnya kembali dan dapat dicoba ulang.
- Nama/path editor berubah hanya setelah transaksi berhasil, untuk simpan asli maupun salinan watermark pertama dan berikutnya. Canvas yang masih dapat diedit tidak diganti dengan piksel watermark permanen; sumber asli dan rekaman sebelumnya tetap utuh. Nama saran salinan yang sama tidak menyusun sufiks berulang. 
- Gate scoped: satu bar tanpa spinner ganda, teks status berkontras sesuai tema, tombol Batal besar dan berlabel, fokus terkelola, tidak ada klaim baru atau perubahan data lokal di luar transaksi eksplisit. Uji sintetis memeriksa halaman 1/2, halaman 2/2, Back, kegagalan/retry, judul/path setelah penyimpanan, hasil piksel tidak berubah serta layar pendek dan mode gelap. Tidak memakai data pribadi; perangkat Android fisik belum diuji.

## Tema Sistem di APK Android 1.0.7 (1 Jan 2027)
- Referensi: [Android Developers, Darken web content in WebView](https://developer.android.com/develop/ui/views/layout/webapps/dark-theme). WebView memakai atribut isLightTheme milik Activity untuk prefers-color-scheme; wrapper memakai Material.Light, sehingga media query tidak dapat diandalkan untuk konfigurasi sistem perangkat. Meta color-scheme juga diperlukan WebView.
- Design read tetap energy 1/rhythm 2/motion 2. Pilihan Terang/Gelap/Sistem disimpan sebagai preferensi terpisah dari tema efektif. Browser membaca media query; APK membaca UI_MODE_NIGHT_MASK dari bridge read-only lokal, menerima callback saat uiMode berubah, resume dan halaman selesai. Manual override tetap menang. uiMode ditangani tanpa restart Activity; tidak mengganti origin atau data editor. Tidak menggunakan pewarnaan algoritmik yang dapat mengubah gambar.
- Seluruh token gelap termasuk dialog dan koleksi memakai tema efektif yang sama. Pilihan tersimpan, refresh otomatis, perubahan tidak mengubah kanvas, tidak menambah permintaan jaringan/sinkronisasi. Gate scoped: tidak ada kontrol/warna tambahan, layout dan kontras tetap, uji browser media emulation, native bridge simulasi dengan media query yang sengaja bertentangan, pilihan manual, back to system, dan perubahan saat editor aktif. APK 1.0.7 signed dengan paket/sertifikat lama. Perangkat Android fisik belum diuji.

## In-app update Android 1.0.8 (1 Jan 2027)
- Referensi [Android PackageManager.canRequestPackageInstalls](https://developer.android.com/reference/android/content/pm/PackageManager#canRequestPackageInstalls()). Design read energy 1/rhythm 2/motion 2. Dialog pembaruan terpusat mempunyai satu aksi primer, status/progres berdasarkan byte aktual, dan Batal saat transfer. Tahap verifikasi, siap pasang, izin instalasi, gagal/retry dan batal dibedakan; tidak mengklaim pemasangan selesai sebelum konfirmasi OS.
- Bridge native hanya mengunduh atas klik eksplisit dan memvalidasi HTTPS host/path resmi, tanpa redirect, max 100 MB, expected size/SHA-256 dan package/version/signature yang sama. File parsial di cache privat dihapus jika gagal/batal. ContentProvider non-exported hanya menyediakan satu file terverifikasi melalui grant baca ke installer Android, tanpa ekspos dokumen. Tidak mengunduh melalui browser pada 1.0.8+, tidak mengirim dokumen, dan tidak melakukan silent install. Saat pertama kali beralih dari 1.0.7, perlu instalasi APK baru sekali (menggunakan mekanisme lama).
- Gate scoped: dialog sesuai tema, label/aksi nyata, fokus dan reduced motion, progress aktual tanpa spinner ganda, tidak ada klaim statistik atau keamanan yang tidak diuji. Pengujian browser native bridge tiruan memeriksa dialog light/dark, progres, pembatalan, verifikasi dan izin serta klik instalasi eksplisit, tanpa membuka browser. Build signed dan metadata CDN diverifikasi; pemasangan perangkat Android fisik belum diuji.

## System bars dan layar awal Android (1 Jan 2027)
- Design read energy 1/rhythm 2/motion 2. Warna aksen emerald tetap untuk aksi/interaksi, bukan bingkai sistem. Status bar dan navigation bar menggunakan latar koleksi (#f2f5f6/#121516) atau workspace (#f2f5f5/#101313); ikon gelap di tema terang, ikon terang di tema gelap. Native memakai WindowInsetsController API 30+, flag kompatibilitas API lama; API 24–25 nav gelap karena tidak mendukung ikon gelap.
- Latar window/WebView dipasang sebelum URL dimuat, memakai pilihan light/dark/system terakhir dari SharedPreferences privat. Day/night resource menghindari latar putih pada startup sistem gelap; splash awal yang dirender OS mengikuti tema sistem, bukan pilihan manual sebelum Activity. Head script memberi tahu bridge sebelum UI dimuat, lalu perubahan dialog koleksi/editor/scan dan konfigurasi sistem memperbarui palet. Tidak memuat ulang dokumen atau mengubah origin.
- Scoped Anti-Slop: pengaturan yang sudah ada berfungsi, warna bermakna dan kontras, tidak menambah UI atau animasi dekoratif. QA native bridge simulasi memverifikasi startup, pilihan manual tersimpan, sistem berubah, perpindahan workspace/koleksi. APK signed dan day/night resource hadir. Tidak ada pengujian perangkat fisik.

## Pemulihan startup APK 1.0.10 (1 Jan 2027)
- Pemilik melaporkan APK 1.0.9 menutup sendiri ketika dibuka. Rilis umum dikembalikan ke 1.0.8. Penyebab akhir belum terkonfirmasi tanpa logcat; perubahan styling sebelum window/WebView siap menjadi tersangka utama.
- Kandidat 1.0.10 mempertahankan hierarki desain, paket, sertifikat, origin dan penyimpanan lokal. Window calls dijadwalkan sesudah attachment WebView, focus callback dan WindowInsetsController dihapus untuk mengurangi risiko OEM; exception styling diperlakukan sebagai nonfatal. Parent Activity night tetap Light seperti versi sebelumnya, dengan warna startup night gelap. Jika styling gagal, fungsi dokumen tetap harus tersedia.
- Gate scoped: tidak mengubah UI atau state dokumen web, browser regressions tetap relevan tetapi tidak membuktikan cold launch native. Build, signature, manifest dan hash CDN diverifikasi; kandidat diberikan melalui link langsung untuk install di atas 1.0.9. Jangan promosi metadata publik sebelum pemilik memverifikasi launch fisik. Jangan meminta uninstall/clear data.

## Edit dokumen dan simpan versi yang sama (1 Jan 2027)
- Design read energy 1/rhythm 2/motion 2. Baris dokumen membuka editor dengan affordance pensil. Dialog simpan membedakan Cara menyimpan (perbarui dokumen yang sama/default untuk rekaman tersimpan, atau buat dokumen baru) dan Hasil dokumen (dengan/tanpa watermark). Dokumen impor pertama hanya memerlukan simpan baru. Nama default update mengikuti nama dokumen; copy baru menyarankan nama salinan.
- Record IndexedDB menyimpan halaman hasil untuk thumbnail dan sumber raster serta recipe watermark/crop apabila dibutuhkan untuk edit ulang. Simpan perubahan melakukan put atomik pada ID yang sama, mempertahankan created, memperbarui revision, folder, thumbnail dan updated; simpan baru melakukan add dengan ID berbeda. Revision guard mencegah menimpa perubahan tab lain. Batal sebelum commit tetap aman; quota menghitung sumber dan hasil, sehingga tidak ada truncation/overwrite saat ruang kurang. Tidak ada transmisi atau autosave.
- Rekaman lawas yang watermark-nya sudah menyatu dengan piksel tidak direkonstruksi; dapat diupdate tetapi tidak dapat menghapus watermark lama tanpa sumber asli. Dokumen baru dapat mempertahankan sumber asli untuk edit ulang. Pengguna diberi tahu penyimpanan sumber lokal tidak dienkripsi aplikasi.
- Gate scoped: grouped radio 44+ px, light/dark, perubahan satu file atau salinan eksplisit dan status aktual. QA sintetis: buka ulang watermark yang masih editable, update ID sama, revision conflict, batal, buat salinan, legacy baked guard, preview/piksel sumber, dan regresi scanner/ekspor. Tidak memakai dokumen pribadi.
