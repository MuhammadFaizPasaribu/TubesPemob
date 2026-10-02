# Arah desain Stok Obat Kensato

Dokumen ini dipakai sebagai pegangan supaya tampilan aplikasi tidak kembali ke gaya bawaan template. Isinya hasil audit tampilan sekarang, lalu arah desain yang akan diterapkan di kode dan di Figma.

## Hasil audit

### Tanda paling terlihat "buatan template"

1. Ikon putih di dalam lingkaran berwarna pada setiap menu. Ada 8 menu di Beranda dan 3 di Keluarkan obat, masing-masing dengan warna lingkaran yang berbeda (hijau, biru, amber, abu, hitam). Pola: icon-in-tinted-box dan unrationed accent. Lokasi: `ui/Komponen.kt:170` (TombolMenu), `ui/beranda/BerandaScreen.kt:106-116`, `ui/keluar/KeluarScreen.kt:302-310`. Keterlihatan: tinggi, karena ada di layar utama.
2. Semua hal dimasukkan ke kartu berbingkai dan bersudut bulat: menu, peringatan, isian, pilihan, data obat, sampai kotak pesan. Di layar form, kartu berisi kartu lagi (isian bergaris di dalam Kartu). Pola: cards for everything, cards nested in cards. Lokasi: `ui/Komponen.kt:306` (Kartu, dipakai 29 kali), `ui/terima/TerimaScreen.kt` (LayarFormTerima), `ui/keluar/KeluarScreen.kt` (LayarFormKeluar). Keterlihatan: tinggi.
3. Kotak pesan berwarna (ikon, garis, latar tipis) muncul di hampir setiap layar, sering sebagai penutup yang mengulang hal yang sudah jelas. Pola: callout and badge overuse. Lokasi: `ui/Komponen.kt:271` (KotakPesan, dipakai 29 kali). Keterlihatan: tinggi.
4. Dua warna aksen yang bersaing. Hijau tua dipakai untuk tombol utama, centang, langkah, ikon, dan avatar apoteker, sedangkan biru tua untuk tombol kedua, ikon, chip, dan avatar petugas. Akibatnya tidak ada warna yang benar-benar menandai aksi utama. Pola: unrationed accent. Lokasi: `ui/theme/Theme.kt` (palet), `ui/Komponen.kt:127, 155`.
5. Lima ukuran sudut bulat tanpa aturan: 4, 8, 10, 14, 18, 50 persen, dan lingkaran. Pola: inconsistent radii. Lokasi: `ui/theme/Theme.kt:103`, `ui/Komponen.kt:178, 216, 227, 381`.
6. Label berbentuk pil untuk setiap status (25 pemakaian), sehingga label penting seperti "Kedaluwarsa" sama beratnya dengan "Cocok dengan barcode". Pola: badge/pill overuse. Lokasi: `ui/Komponen.kt:226` (LabelKecil).
7. Angka stok, jumlah masuk/keluar/sisa, nomor batch, dan nomor dokumen ditulis dengan huruf proporsional, jadi angka di kartu stok tidak sejajar. Padahal angka adalah isi utama aplikasi ini. Pola: data set in a proportional font. Lokasi: `ui/stok/StokScreens.kt` (BarisKartuStok), `ui/laporan/LaporanScreen.kt` (KartuLaporan), 41 tempat yang memakai Fmt.angka atau Konversi.uraikan. Belum ada satu pun pengaturan angka tabular.
8. Beranda tidak punya titik fokus. Sapaan, empat kartu peringatan, lalu delapan menu yang sama besar. Padahal yang dicari petugas di Beranda adalah dua hal: apa yang harus ditindak sekarang, dan dua pekerjaan harian (terima dan keluarkan obat). Pola: everything equal, template dashboard. Lokasi: `ui/beranda/BerandaScreen.kt:58-120`.
9. Avatar inisial di lingkaran warna-warni pada layar masuk. Pola: undesigned avatar fallback. Lokasi: `ui/masuk/MasukScreen.kt:135`.
10. Bayangan di bar atas dan bar bawah, ditambah garis di semua kartu. Pola: elevation soup. Lokasi: `ui/Komponen.kt:70, 92`.

### Teks

Teks antarmuka umumnya sudah baik: kalimat biasa, tidak ada tanda seru, tidak ada kata-kata promosi, dan tombol menyebut tindakannya ("Kirim untuk verifikasi", "Simpan ke daftar"). Temuan kecil:

- Judul bagian yang terlalu mengobrol: "Mau melakukan apa?" dan "Halo, Kensato" (`ui/beranda/BerandaScreen.kt`). Lebih cocok judul yang langsung menyebut isinya.
- Satu tanda pisah panjang di label saringan "ED 3–6 bulan" (`ui/stok/FilterStok.kt:12`).
- Kotak "Tips" di layar faktur yang tidak dibutuhkan setiap kali.

## Arah desain

### Karakter

Teliti, tenang, dan terasa seperti pembukuan. Aplikasi ini adalah kartu stok digital untuk gudang farmasi rumah sakit. Penggunanya bekerja dengan angka, nomor batch, dan tanggal kedaluwarsa, sering sambil memegang barang, dan sebagian sudah tidak muda.

Rujukan yang diambil logikanya:

- Kartu stok kertas Kemenkes: baris bergaris, kolom angka rata kanan, tidak ada hiasan.
- Etiket dan kemasan obat: informasi penting dicetak besar dengan huruf yang jelas, warna hanya untuk peringatan.
- Buku besar akuntansi: angka adalah tokoh utama, dan garis tipis memisahkan baris, bukan kotak.

### Satu langkah berani

Angka menjadi tokoh utama, ditulis dengan Atkinson Hyperlegible Mono dalam ukuran besar di atas baris bergaris seperti kartu stok. Jumlah stok, jumlah masuk/keluar/sisa, nomor batch, nomor dokumen, dan ED selalu memakai huruf mono ini, rata dan sejajar. Semua hal lain mengalah: tidak ada kartu berbayang, tidak ada lingkaran ikon berwarna, warna hanya untuk aksi utama dan peringatan.

### Token

Warna (nama semantik):

- `kertas` #F7F5EF, latar layar, putih kekuningan seperti kertas kartu stok
- `permukaan` #FFFFFF, latar bar atas, bar bawah, dan isian
- `tinta` #1F272E, teks utama (dipertahankan)
- `tinta-redup` #4A5560, keterangan
- `garis` #D9D4C7, garis pemisah baris (hairline 1dp)
- `garis-tegas` #5F6B75, bingkai isian dan tombol kedua
- `aksen` #1B6B3A, hijau tua: hanya tombol utama, pilihan yang aktif, dan centang yang sudah dicentang
- `bahaya` #B3261E, untuk kedaluwarsa, stok habis, selisih, tolak
- `waspada` #8A5300, untuk ED dekat dan di bawah minimum
- `bahaya-latar` #FBE9E7 dan `waspada-latar` #FCF1DC, hanya untuk satu baris peringatan, bukan kotak berbingkai

Biru tua dihapus sebagai aksen kedua. Tombol kedua memakai `tinta` dengan bingkai `garis-tegas`.

Huruf:

- Teks: Atkinson Hyperlegible Next, Regular dan SemiBold saja (Bold hanya untuk angka besar).
- Angka dan kode: Atkinson Hyperlegible Mono, Regular dan SemiBold.
- Skala (rasio sekitar 1,25): 14 keterangan kecil, 16 keterangan, 18 isi, 22 judul layar, 28 angka penting, 36 angka utama. Ukuran 18 untuk isi dipertahankan demi pengguna berusia 40 tahun ke atas.

Jarak: kelipatan 4, yaitu 4, 8, 12, 16, 24, 32. Tepi kiri isi selalu 16.

Bentuk: satu sudut bulat 6dp untuk tombol, isian, dan pilihan. Baris data tidak punya sudut karena tidak berbentuk kotak. Lingkaran hanya untuk titik PIN.

Kedalaman: tidak ada bayangan. Bar atas dan bar bawah dipisahkan garis 1dp. Pengelompokan memakai jarak dan garis, bukan kartu.

### Pola tampilan

- Daftar (menu, stok, dokumen, kartu stok, laporan) ditulis sebagai baris bergaris tipis di atas `kertas`, dengan angka mono rata kanan.
- Peringatan adalah baris dengan garis tebal 4dp di kiri berwarna `bahaya` atau `waspada`, angka besar, lalu teks. Tidak ada kotak berbingkai.
- Kotak pesan hanya dipakai kalau ada konsekuensi yang perlu diketahui sebelum menekan tombol (misalnya "Stok belum berubah sebelum disetujui"). Kotak "Tips" dihapus.
- Status dokumen ditulis sebagai teks berwarna dengan ikon kecil, bukan pil.
- Ikon menu berdiri sendiri berwarna `tinta`, ukuran 24, tanpa lingkaran.
- Beranda: bagian atas berisi daftar yang perlu ditindak (dokumen menunggu dan peringatan stok). Di bawahnya dua tombol besar "Terima obat" dan "Keluarkan obat" sebagai pekerjaan harian, lalu menu lain sebagai daftar baris biasa.
- Isian dan ringkasan di layar form memakai lembar datar (`Kartu`): latar putih, garis 1dp, sudut 6dp, judul huruf kapital kecil. Lembar tidak berisi lembar lagi.
- Komponen baru di `ui/Komponen.kt`: `BarisDaftar` dan `AwalDaftar` untuk baris bergaris, `KolomAngka` untuk kolom angka mono rata kanan, `AksiBesar` untuk dua pekerjaan harian di Beranda.
- Layar masuk: nama akun sebagai baris daftar, inisial ditulis dengan huruf mono di kotak bergaris, tanpa warna-warni.

### Yang dipertahankan

- Hijau tua #1B6B3A sebagai warna aksen.
- Font Atkinson Hyperlegible yang sudah dipilih.
- Ukuran ramah semua umur: huruf isi 18sp, target sentuh 48dp, tombol utama 56dp.
- Status selalu berupa kata dan ikon, tidak hanya warna.
- Semua alur, layar, menu, dan aturan pencegah kesalahan. Perubahan ini hanya tampilan.

### Suara teks

Datar dan jelas seperti petugas gudang yang rapi: kalimat pendek, menyebut benda dan angkanya, tanpa sapaan berlebihan. "Halo, Kensato" menjadi nama dan jabatan di bar atas. "Mau melakukan apa?" menjadi "Pekerjaan". "Perlu perhatian" tetap.

## Revisi 2: interaksi manusia dan komputer

Masukan pengguna: layar terlalu penuh, terlalu banyak kotak, jarak terlalu rapat, menu beranda terlalu panjang.

- Navigasi utama pindah ke navigasi bawah dengan 5 tab: Beranda, Stok, Dokumen, Laporan, Akun (batas 3 sampai 5 tab dari Material Design). Layar kerja seperti terima, keluarkan, detail obat, dan formulir dibuka tanpa navigasi bawah supaya petugas fokus menyelesaikan satu tugas. Tab sekunder (misalnya Obat/PBF/Ruangan di master data) ada di atas, di bawah judul, supaya tidak tertukar dengan navigasi utama.
- Beranda cukup satu layar: dua ubin pekerjaan harian berdampingan, lalu daftar "Perlu perhatian". Ukuran huruf dan tombol keluar pindah ke tab Akun.
- Pengelompokan memakai jarak, bukan kotak (prinsip kedekatan Gestalt). Token jarak di `Theme.kt` (`Jarak`): 20dp ke tepi layar, 20dp antar-isian, 32dp antar-bagian, 16dp di dalam baris.
- Baris daftar tidak lagi punya latar putih; cukup garis tipis di bawahnya. Penanda peringatan berupa garis warna pendek di luar isi, jadi teks semua baris tetap sejajar.
- Lembar (`Kartu`) tanpa garis tepi. Kotak pesan berwarna hanya untuk peringatan dan bahaya; info dan berhasil cukup ikon dan tulisan.
- Filter obat: tombol "Filter" membuka lembar dari bawah (kondisi stok, bentuk sediaan, golongan, high alert/LASA, urutan). Tombol "Tampilkan N obat" menyebut jumlah hasil sebelum diterapkan, dan saringan yang aktif selalu terlihat sebagai chip yang bisa dihapus satu per satu. Dipakai di daftar stok, jendela pilih obat, dan master obat.
- Keluar dari aplikasi langsung kembali ke daftar akun tanpa dialog, karena keluar tidak merusak data dan masuk lagi cukup dengan PIN. Konfirmasi tetap dipakai untuk aksi yang menghapus atau membatalkan isian.
- PIN salah: tombol angka dinonaktifkan 3 detik (supaya pesan sempat dibaca dan PIN tidak ditebak cepat). Setelah 5 kali salah, tombol nonaktif 30 detik dengan hitung mundur. Tombol nonaktif tampil abu-abu, bukan sekadar diabaikan.
