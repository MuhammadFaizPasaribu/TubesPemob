# Progres Stok Obat Kensato

Aplikasi Android (Kotlin, Jetpack Compose, Room) untuk pencatatan obat masuk dan keluar di gudang Instalasi Farmasi RS Kensato.

## Tahap
1. [x] Kerangka, database, aturan stok (V1–V12), data contoh, unit test (10 lulus)
2. [x] Tema, komponen, login pilih nama + PIN, beranda (layar lain masih "segera")
3. [x] Terima obat (wizard 3 langkah, pindai barcode GS1, cek ED)
4. [x] Keluarkan obat (distribusi FEFO otomatis, retur, pemusnahan dengan berita acara)
5. [x] Cek stok (saringan peringatan), detail batch, kartu stok, stok opname hitung buta
6. [x] Verifikasi dua orang, riwayat dokumen, laporan bulanan + CSV, jejak audit, master data
7. [x] Pemeriksaan akhir dan README (cek sintaks, cek argumen dan import, logika data diuji dengan database tiruan, semua query SQL dicoba di SQLite, 11 unit test lulus)

## Kalau melanjutkan di sesi baru
Bilang: "lanjutkan StokObatKensato dari tahap N". Zip terakhir adalah titik mulai, jangan mulai dari nol.
Folder kode: app/src/main/java/com/kensato/stokobat (domain = aturan murni, data = Room + Repository, ui = layar).

Status: selesai. Belum pernah di-build dengan Gradle Android karena jaringan ke Google Maven tertutup di tempat pembuatan. Kalau ada error build, kirim pesan errornya.
