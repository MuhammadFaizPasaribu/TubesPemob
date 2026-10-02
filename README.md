# Stok Obat Kensato

Aplikasi Android untuk mencatat obat masuk dan obat keluar di gudang Instalasi Farmasi RS Kensato. Dibuat untuk tugas besar mata kuliah Pemrograman Mobile.

Aplikasi berjalan sepenuhnya offline. Semua data disimpan di HP memakai Room, tanpa server dan tanpa API. Semua data di dalamnya adalah data contoh yang fiktif.

![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)
![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)

## Fitur

- **Terima obat dari PBF** dalam 3 langkah: data faktur, isi obat, lalu periksa dan kirim. Setiap obat dicatat per batch beserta tanggal kedaluwarsa (ED). Ada bantuan pengisian: contoh di setiap kolom, faktur terakhir dari PBF yang sama, peringatan faktur dobel, pilihan batch yang sudah tercatat (ED ikut terisi), dan pilihan alasan untuk ED pendek.
- **Keluarkan obat** untuk distribusi ke ruangan, retur ke PBF, atau pemusnahan. Batch dipilih otomatis dengan FEFO (ED paling dekat keluar lebih dulu).
- **Arsip dokumen** (petugas): dokumen yang sudah disetujui bisa dipindah ke Arsip satu per satu atau sekaligus, supaya daftar Dokumen tidak penuh. Tidak ada yang masuk arsip otomatis. Arsip bisa dicari lewat nomor dokumen, faktur, PBF, atau ruangan, dan dokumennya bisa dikeluarkan lagi.
- **Stok opname** dengan hitung buta: angka sistem baru terlihat setelah hitungan fisik selesai.
- **Tiga level pengguna dengan persetujuan berjenjang**: petugas gudang mencatat, apoteker memeriksa dulu (yang salah ditolak, yang benar diteruskan), lalu kepala instalasi memberi persetujuan akhir. Stok baru berubah setelah kepala menyetujui.
- **Permintaan obat** (kepala instalasi ke petugas): kalau obat habis, menipis, atau kedaluwarsa, kepala bisa meminta petugas menambah stok. Petugas memenuhinya lewat tombol "Terima obat ini": nama obat dan jumlahnya sudah terisi dan terkunci, petugas tinggal mengisi PBF, faktur, batch, dan ED. Permintaan selesai sendiri begitu penerimaan itu disetujui kepala, dan terbuka lagi kalau penerimaannya ditolak. Kepala bisa membatalkan permintaan yang belum dicatat petugas.
- **Masuk dengan username dan password.** Daftar akun tidak ditampilkan di layar masuk. Salah password 5 kali, username itu dikunci 30 detik. Password bisa diganti sendiri di tab Akun.
- **Kelola pengguna** (level kepala): tambah akun, ganti level, nonaktifkan akun, dan atur ulang password. Level kepala punya satu **ketua** dan boleh punya **wakil**. Wakil hanya bisa mengatur apoteker dan petugas, dan tidak bisa menurunkan atau menonaktifkan ketua. Ketua bisa menyerahkan jabatannya ke wakil dengan konfirmasi password ketua.
- **Cek stok** dengan pencarian dan filter (kondisi stok, bentuk sediaan, golongan, high alert/LASA) serta urutan menurut nama, sisa, atau ED.
- **Kartu stok** per obat dan per batch yang tidak bisa diubah atau dihapus.
- **Laporan mutasi bulanan** yang bisa dibagikan sebagai file `.csv` (misalnya `laporan-mutasi-obat-2026-12.csv`), plus jejak audit semua tindakan.
- **Pindai barcode GS1** di kemasan obat: sekali pindai langsung mengisi nama obat, batch, dan ED.
- **Peringatan di beranda** untuk obat habis, stok di bawah minimum, ED kurang dari 3 atau 6 bulan, batch kedaluwarsa, dan obat yang tidak keluar 3 bulan.
- **Konversi satuan**: jumlah boleh diisi dalam dus, strip, atau tablet, tetapi yang disimpan selalu satuan terkecil.

## Teknologi

| Bagian | Yang dipakai |
|---|---|
| Bahasa | Kotlin 2.0.21 |
| Tampilan | Jetpack Compose, Material 3 |
| Navigasi | Navigation Compose (navigasi bawah berbeda untuk tiap level) |
| Arsitektur | MVVM (Compose → ViewModel → Repository → Room) |
| Database | Room 2.6.1 (SQLite) |
| Barcode | ZXing |
| Font | Atkinson Hyperlegible Next dan Atkinson Hyperlegible Mono |

## Cara menjalankan

1. Clone repo ini, lalu buka foldernya di Android Studio lewat **File > Open**.
2. Tunggu Gradle Sync selesai.
3. Jalankan ke emulator atau HP dengan Android 8.0 (API 26) ke atas.

Data contoh dibuat otomatis waktu aplikasi pertama kali dibuka. Versi database sudah dinaikkan, jadi kalau versi lama pernah terpasang, data lamanya otomatis diganti dengan data contoh yang baru.

### Akun demo

Satu akun untuk tiap level, karena tiap level punya izin yang berbeda. Akun wakil kepala tidak disediakan; buat sendiri lewat Kelola pengguna.

| Nama | Level | Warna | Username | Password |
|---|---|---|---|---|
| Kensato Reza Syaputra | Kepala instalasi farmasi (ketua) | Ungu | `kensato` | `kepala123` |
| Roofi Binje Wandi | Apoteker | Hijau | `roofi` | `apoteker123` |
| Paij Imo | Petugas gudang (tenaga teknis kefarmasian) | Biru | `paij` | `petugas123` |

### Hak akses tiap level

| Hak akses | Petugas gudang | Apoteker | Kepala instalasi |
|---|:---:|:---:|:---:|
| Melihat stok dan kartu stok | ✓ | ✓ | ✓ |
| Mencatat terima obat, keluarkan obat, dan stok opname | ✓ | | |
| Memeriksa dokumen petugas: teruskan atau tolak (tahap 1) | | ✓ | |
| Persetujuan akhir, stok berubah (tahap 2) | | | ✓ |
| Meminta petugas menambah stok obat | | | ✓ |
| Melihat dokumen semua orang | hanya miliknya | ✓ | ✓ |
| Laporan bulanan dan jejak audit | | | ✓ |
| Mengatur master data obat, PBF, dan ruangan | | | ✓ |
| Mengatur akun pengguna | | | ✓ |

Alurnya: petugas mencatat → apoteker memeriksa (tahap 1) → kepala instalasi menyetujui (tahap 2) → stok berubah. Dokumen yang sampai ke kepala sudah lolos pemeriksaan apoteker, jadi bukan data yang salah kirim lagi. Kalau ditolak di tahap mana pun, petugas cukup melihat bahwa dokumennya ditolak beserta alasannya. Aturan ini ditulis di satu tempat, `domain/Izin.kt`, dan dicek ulang di Repository, jadi tidak bisa dilewati dari layar mana pun.

Navigasi bawahnya juga beda:

- Petugas: Beranda, Stok, Dokumen, Akun.
- Apoteker: Beranda, Verifikasi, Stok, Dokumen, Akun.
- Kepala instalasi: Beranda, Persetujuan, Stok, Laporan, Akun.

### Uji pindai barcode

Buka `contoh/contoh-barcode.png` di layar laptop, lalu pindai dengan HP. Di emulator, ketik saja kode di bawah tiap barcode ke kolom "Atau ketik kode barcode".

## Izin aplikasi

| Izin | Untuk apa |
|---|---|
| `CAMERA` | Memindai barcode di kemasan obat. Tidak wajib: di HP tanpa kamera, kode bisa diketik atau dipilih dari daftar. |

Aplikasi tidak meminta izin internet atau penyimpanan. Laporan CSV ditulis ke folder cache aplikasi, lalu dikirim lewat menu bagikan bawaan Android (`Intent.ACTION_SEND` dengan tipe `text/csv`) sebagai `content://` dari `FileProvider`. Pengaturannya ada di `AndroidManifest.xml` (tag `<provider>`) dan `res/xml/file_paths.xml`. Jadi yang diterima WhatsApp, Gmail, atau Drive adalah file CSV asli, bukan teks yang ditempel.

## Struktur kode

```
app/src/main/java/com/kensato/stokobat/
├── domain/   Aturan murni Kotlin: hak akses tiap level, konversi kemasan, FEFO, cek ED, barcode GS1, keamanan akun (password)
├── data/     Tabel Room, DAO, Repository (semua pengecekan kesalahan), DataAwal (data contoh)
├── ui/       Layar per menu: masuk, beranda, stok, terima, keluar, opname, dokumen, laporan, akun, master, pengguna
│   └── theme/  Warna, huruf, dan jarak
└── util/     Sesi pengguna, format tanggal dan angka
```

Unit test aturan stok, hak akses, aturan akun ketua dan wakil, dan format CSV ada di `app/src/test`. Jalankan dengan klik kanan folder itu di Android Studio, lalu pilih **Run 'Tests in ...'**.

## Aturan yang dijaga aplikasi

- Obat yang sudah kedaluwarsa tidak bisa diterima. ED kurang dari 2 tahun hanya boleh diterima dengan alasan (mengacu Permenkes 72/2016).
- Faktur yang sama dari PBF yang sama tidak bisa dicatat dua kali.
- Stok tidak bisa minus. Pengecekan dilakukan waktu dokumen dibuat dan waktu disetujui, termasuk stok yang sedang dipakai dokumen lain.
- Baris kartu stok tidak bisa diubah atau dihapus, dijaga sampai ke database dengan trigger. Koreksi dibuat lewat dokumen baru.
- Password disimpan dalam bentuk hash (PBKDF2 dengan garam acak per akun). Setelah salah 5 kali, username itu dikunci 30 detik.
- Akun ketua tidak bisa diturunkan atau dinonaktifkan siapa pun. Pindah ketua hanya lewat serah jabatan oleh ketua sendiri, dengan password ketua.
- Obat high alert, LASA (ditulis tall man, misalnya cefTRIAXone), dan psikotropika diberi label khusus.

## Desain

Rancangan tampilan ada di Figma. Ringkasnya:

- huruf dasar 18sp yang ikut membesar sesuai pengaturan HP, ditambah pilihan "Huruf lebih besar" di tab Akun;
- tombol minimal 48dp (tombol utama 56dp);
- warna aplikasi mengikuti level pengguna: ungu untuk kepala instalasi, hijau untuk apoteker, biru untuk petugas gudang, ditambah label level di bar judul;
- status selalu ditulis dengan kata, ikon, dan warna;
- angka seperti batch, ED, dan jumlah memakai huruf mono supaya mudah dicocokkan dengan faktur.

## Batasan

- Hanya untuk satu gudang, dan data tersimpan di satu HP.
- Belum terhubung ke SIMRS, e-katalog, atau sistem BPOM.
- Surat pesanan dan berita acara pemusnahan hanya dicatat nomornya. Dokumen fisiknya tetap dibuat di luar aplikasi.

## Lisensi font

Atkinson Hyperlegible memakai SIL Open Font License. Teks lisensinya ada di `app/src/main/assets`.
