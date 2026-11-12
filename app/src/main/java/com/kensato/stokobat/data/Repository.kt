package com.kensato.stokobat.data

import androidx.room.withTransaction
import com.kensato.stokobat.domain.AturanAkun
import com.kensato.stokobat.domain.CekEd
import com.kensato.stokobat.domain.Csv
import com.kensato.stokobat.domain.Fefo
import com.kensato.stokobat.domain.Gs1
import com.kensato.stokobat.domain.HasilFefo
import com.kensato.stokobat.domain.Izin
import com.kensato.stokobat.domain.JenisDokumen
import com.kensato.stokobat.domain.KartuStok
import com.kensato.stokobat.domain.Keamanan
import com.kensato.stokobat.domain.Konversi
import com.kensato.stokobat.domain.NomorDokumen
import com.kensato.stokobat.domain.Peran
import com.kensato.stokobat.domain.StatusDokumen
import com.kensato.stokobat.domain.StatusEd
import com.kensato.stokobat.domain.StatusPermintaan
import com.kensato.stokobat.domain.StokBatch
import com.kensato.stokobat.domain.Tingkat
import com.kensato.stokobat.util.Fmt
import com.kensato.stokobat.util.Waktu
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate

data class HeaderTerima(
    val pbfId: Long?,
    val noFaktur: String,
    val noSuratPesanan: String,
    val tanggalTerima: Long,
    val catatan: String,
)

data class BarisTerima(
    val obat: Obat,
    val noBatch: String,
    val ed: Long?,
    val jumlah: Int,
    val tingkat: Tingkat,
    val alasanEd: String = "",
    val gtinPindai: String? = null,
)

data class BarisKeluar(val obat: Obat, val jumlah: Int, val tingkat: Tingkat)

data class BarisBatch(val obat: Obat, val batch: Batch, val jumlah: Int, val tingkat: Tingkat)

data class BarisOpname(val batch: Batch, val stokFisik: Int?, val alasan: String)

data class BarisKartu(val baris: BarisMutasi, val sisa: Int)

data class IsiPengguna(
    val id: Long,
    val nama: String,
    val username: String,
    val jabatan: String,
    val peran: String,
    val aktif: Boolean,
    val passwordBaru: String,
)

enum class SetelahSerah(val label: String) {
    JADI_WAKIL("Jadi wakil kepala"),
    NONAKTIF("Dinonaktifkan"),
}

class Repository(private val db: AppDatabase) {
    private val penggunaDao = db.pengguna()
    private val master = db.master()
    private val stok = db.stok()
    private val dokumenDao = db.dokumen()
    private val audit = db.audit()
    private val permintaanDao = db.permintaan()
    private val kunciDataAwal = Mutex()

    private val kunciTulis = Mutex()

    suspend fun siapkanDataAwal() = kunciDataAwal.withLock {
        if (penggunaDao.jumlah() == 0) DataAwal.isi(db)
    }

    private suspend fun catatAudit(p: Pengguna, aksi: String, detail: String) =
        audit.catat(AuditLog(waktu = Waktu.sekarang(), penggunaId = p.id, namaPengguna = p.nama, aksi = aksi, detail = detail))

    private val salahSandi = mutableMapOf<String, Int>()
    private val kunciSandi = mutableMapOf<String, Long>()

    fun terkunciSampai(username: String): Long = kunciSandi[Keamanan.normalUsername(username)] ?: 0L

    private suspend fun sandiCocok(p: Pengguna, password: String): Boolean =
        withContext(Dispatchers.Default) { Keamanan.cocok(password, p.salt, p.sandiHash) }

    private suspend fun hashBaru(password: String): Pair<String, String> = withContext(Dispatchers.Default) {
        val salt = Keamanan.saltBaru()
        salt to Keamanan.hash(password, salt)
    }

    private suspend fun cekSandiBerbatas(username: String, p: Pengguna?, password: String, pesanSalah: String) {
        val sekarang = Waktu.sekarang()
        val batas = kunciSandi[username] ?: 0L
        if (sekarang < batas) error("Terlalu banyak password salah. Coba lagi dalam ${(batas - sekarang + 999) / 1000} detik")
        if (p != null && sandiCocok(p, password)) {
            salahSandi.remove(username)
            return
        }
        val salah = (salahSandi[username] ?: 0) + 1
        if (salah >= Keamanan.MAKS_SALAH) {
            salahSandi.remove(username)
            kunciSandi[username] = sekarang + Keamanan.KUNCI_MS
            if (p != null) catatAudit(p, "AKUN_TERKUNCI", "Password salah ${Keamanan.MAKS_SALAH} kali, dikunci 30 detik")
            error("Password salah ${Keamanan.MAKS_SALAH} kali. Coba lagi dalam 30 detik")
        }
        salahSandi[username] = salah
        error("$pesanSalah. Sisa ${Keamanan.MAKS_SALAH - salah} kali percobaan")
    }

    suspend fun masuk(username: String, password: String): Pengguna {
        siapkanDataAwal()
        val u = Keamanan.normalUsername(username)
        require(u.isNotEmpty()) { "Isi username" }
        require(password.isNotEmpty()) { "Isi password" }
        val ditemukan = penggunaDao.byUsername(u)
        cekSandiBerbatas(u, ditemukan, password, "Username atau password salah")
        val p = ditemukan ?: error("Username atau password salah")
        require(p.aktif) { "Akun ini sudah dinonaktifkan. Hubungi kepala instalasi farmasi" }
        catatAudit(p, "MASUK", "Masuk ke aplikasi")
        return p
    }

    suspend fun keluar(p: Pengguna) = catatAudit(p, "KELUAR", "Keluar dari aplikasi")

    suspend fun akun(id: Long): Pengguna? = penggunaDao.byId(id)

    private suspend fun pelakuTerbaru(oleh: Pengguna): Pengguna =
        penggunaDao.byId(oleh.id)?.takeIf { it.aktif } ?: error("Akun Anda sudah tidak aktif. Silakan masuk lagi")

    suspend fun gantiPassword(lama: String, baru: String, ulangi: String, oleh: Pengguna): String = kunciTulis.withLock {
        val p = pelakuTerbaru(oleh)
        require(lama.isNotEmpty()) { "Isi password lama" }
        cekSandiBerbatas(p.username, p, lama, "Password lama salah")
        Keamanan.cekPassword(baru)?.let { error(it) }
        require(baru == ulangi) { "Ulangi password baru dengan sama persis" }
        require(baru != lama) { "Password baru harus berbeda dari password lama" }
        val (salt, hash) = hashBaru(baru)
        penggunaDao.ubah(p.copy(salt = salt, sandiHash = hash))
        catatAudit(p, "GANTI_PASSWORD", "Mengganti password sendiri")
        "Password berhasil diganti"
    }

    fun semuaPengguna(): Flow<List<Pengguna>> = penggunaDao.semua()

    suspend fun simpanPengguna(isi: IsiPengguna, oleh: Pengguna): String = kunciTulis.withLock {
        val pelaku = pelakuTerbaru(oleh)
        val nama = isi.nama.trim()
        val username = Keamanan.normalUsername(isi.username)
        val jabatan = isi.jabatan.trim()
        val password = isi.passwordBaru
        val lama = if (isi.id == 0L) null else penggunaDao.byId(isi.id) ?: error("Pengguna tidak ditemukan")
        AturanAkun.cekPerubahan(pelaku.akun, lama?.akun, isi.peran, isi.aktif)?.let { error(it) }
        require(nama.isNotEmpty()) { "Nama wajib diisi" }
        Keamanan.cekUsername(username)?.let { error(it) }
        require(penggunaDao.hitungUsername(username, isi.id) == 0) { "Username $username sudah dipakai akun lain" }
        require(jabatan.isNotEmpty()) { "Jabatan wajib diisi" }
        val level = Peran.label(isi.peran).lowercase()
        if (lama == null) {
            Keamanan.cekPassword(password)?.let { error(it) }
            val (salt, hash) = hashBaru(password)
            penggunaDao.tambah(
                Pengguna(nama = nama, username = username, jabatan = jabatan, peran = isi.peran, sandiHash = hash, salt = salt, aktif = true)
            )
            catatAudit(pelaku, "TAMBAH_PENGGUNA", "$nama ($username) ditambahkan sebagai $level")
            "Akun $nama dibuat"
        } else {
            require(password.isEmpty() || lama.id != pelaku.id) { "Ganti password sendiri lewat menu Akun > Ganti password" }
            if (password.isNotEmpty()) Keamanan.cekPassword(password)?.let { error(it) }
            val (salt, hash) = if (password.isNotEmpty()) hashBaru(password) else lama.salt to lama.sandiHash
            val baru = lama.copy(
                nama = nama, username = username, jabatan = jabatan, peran = isi.peran, aktif = isi.aktif,
                salt = salt, sandiHash = hash,
            )
            val berubah = buildList {
                if (lama.nama != baru.nama || lama.jabatan != baru.jabatan) add("nama atau jabatan diubah")
                if (lama.username != baru.username) add("username ${lama.username} menjadi ${baru.username}")
                if (lama.peran != baru.peran) add("level ${Peran.label(lama.peran).lowercase()} menjadi $level")
                if (lama.aktif != baru.aktif) add(if (baru.aktif) "diaktifkan lagi" else "dinonaktifkan")
                if (password.isNotEmpty()) add("password diatur ulang")
            }
            penggunaDao.ubah(baru)
            catatAudit(pelaku, "UBAH_PENGGUNA", "$nama: " + berubah.ifEmpty { listOf("tidak ada perubahan") }.joinToString("; "))
            "Perubahan akun $nama tersimpan"
        }
    }

    suspend fun serahkanKetua(targetId: Long, password: String, setelah: SetelahSerah, oleh: Pengguna): String = kunciTulis.withLock {
        val pelaku = pelakuTerbaru(oleh)
        val target = penggunaDao.byId(targetId) ?: error("Pengguna tidak ditemukan")
        AturanAkun.cekSerahKetua(pelaku.akun, target.akun)?.let { error(it) }
        require(password.isNotEmpty()) { "Isi password Anda untuk konfirmasi" }
        cekSandiBerbatas(pelaku.username, pelaku, password, "Password salah")
        db.withTransaction {
            penggunaDao.ubah(target.copy(ketua = true))
            penggunaDao.ubah(pelaku.copy(ketua = false, aktif = setelah != SetelahSerah.NONAKTIF))
            check(penggunaDao.hitungKetua() == 1) { "Gagal menyerahkan jabatan ketua. Coba lagi" }
        }
        val akhir = if (setelah == SetelahSerah.NONAKTIF) "akun ketua lama dinonaktifkan" else "ketua lama menjadi wakil"
        catatAudit(pelaku, "SERAH_KETUA", "Jabatan ketua diserahkan ke ${target.nama}; $akhir")
        "Jabatan ketua sekarang dipegang ${target.nama}"
    }

    fun obatAktif(): Flow<List<Obat>> = master.obatAktif()
    fun semuaObat(): Flow<List<Obat>> = master.semuaObat()
    fun obat(id: Long): Flow<Obat?> = master.obat(id)
    fun semuaPbf(): Flow<List<Pbf>> = master.semuaPbf()
    fun semuaRuangan(): Flow<List<Ruangan>> = master.semuaRuangan()

    suspend fun pindai(teks: String): HasilPindai {
        val data = Gs1.baca(teks) ?: error("Kode tidak terbaca. Pindai ulang atau pilih obat dari daftar")
        val gtin = data.gtin ?: error("Barcode ini tidak berisi kode produk (GTIN)")
        require(Gs1.gtinValid(gtin)) { "Kode produk tidak valid. Pindai ulang lebih dekat" }
        val obat = master.obatGtin(gtin) ?: error("Kode $gtin belum terdaftar di master obat. Hubungi kepala instalasi")
        require(obat.aktif) { "${obat.namaLengkap} sudah tidak aktif di master obat" }
        return HasilPindai(obat, data.batch, data.ed, gtin)
    }

    suspend fun simpanObat(o: Obat, oleh: Pengguna): String = kunciTulis.withLock {
        require(Izin.masterData(oleh.peran)) { "Hanya kepala instalasi farmasi yang boleh mengubah master obat" }
        val tengah = o.satuanTengah?.trim()?.lowercase()?.ifEmpty { null }
        val besar = o.satuanBesar?.trim()?.lowercase()?.ifEmpty { null }
        val bersih = o.copy(
            kode = o.kode.trim().uppercase(),
            nama = o.nama.trim(),
            namaTallMan = o.namaTallMan?.trim()?.ifEmpty { null },
            bentuk = o.bentuk.trim(),
            kekuatan = o.kekuatan.trim(),
            satuanKecil = o.satuanKecil.trim().lowercase(),
            satuanTengah = tengah,
            isiTengah = if (tengah == null) 0 else o.isiTengah,
            satuanBesar = besar,
            isiBesar = if (besar == null) 0 else o.isiBesar,
            gtin = o.gtin?.trim()?.ifEmpty { null }?.let { Gs1.normal(it) },
            nie = o.nie?.trim()?.ifEmpty { null },
        )
        require(bersih.kode.isNotEmpty()) { "Kode obat wajib diisi" }
        require(bersih.nama.isNotEmpty()) { "Nama obat wajib diisi" }
        require(bersih.kekuatan.isNotEmpty()) { "Kekuatan wajib diisi, misalnya 500 mg" }
        require(bersih.satuanKecil.isNotEmpty()) { "Satuan terkecil wajib diisi, misalnya tablet" }
        if (tengah != null) require(bersih.isiTengah > 1) { "Isi 1 $tengah harus lebih dari 1 ${bersih.satuanKecil}" }
        if (besar != null) require(bersih.isiBesar > 1) { "Isi 1 $besar harus lebih dari 1 ${bersih.satuanKecil}" }
        if (tengah != null && besar != null) {
            require(bersih.isiBesar > bersih.isiTengah && bersih.isiBesar % bersih.isiTengah == 0) {
                "Isi 1 $besar harus kelipatan isi 1 $tengah"
            }
        }
        require(bersih.stokMin >= 0 && bersih.stokMaks >= 0) { "Stok minimum dan maksimum tidak boleh minus" }
        require(bersih.stokMaks == 0 || bersih.stokMaks >= bersih.stokMin) { "Stok maksimum harus lebih besar dari stok minimum" }
        require(master.hitungKode(bersih.kode, bersih.id) == 0) { "Kode ${bersih.kode} sudah dipakai obat lain" }
        bersih.gtin?.let {
            require(Gs1.gtinValid(it)) { "GTIN tidak valid. Periksa lagi angka di bawah barcode" }
            require(master.hitungGtin(it, bersih.id) == 0) { "GTIN ini sudah dipakai obat lain" }
        }
        if (bersih.id == 0L) {
            master.tambahObat(bersih)
            catatAudit(oleh, "TAMBAH_OBAT", "${bersih.kode} ${bersih.namaLengkap} ditambahkan (${bersih.kemasan.keterangan()})")
            "Obat baru tersimpan"
        } else {
            val lama = master.obatSekali(bersih.id) ?: error("Obat tidak ditemukan")
            if (lama.satuanKecil != bersih.satuanKecil) {
                require(stok.jumlahMutasiObat(bersih.id) == 0) {
                    "Satuan terkecil tidak boleh diubah karena obat ini sudah punya riwayat stok"
                }
            }
            val berubah = buildList {
                if (lama.kemasan != bersih.kemasan) add("kemasan \"${lama.kemasan.keterangan()}\" menjadi \"${bersih.kemasan.keterangan()}\"")
                if (lama.stokMin != bersih.stokMin || lama.stokMaks != bersih.stokMaks) {
                    add("stok min/maks ${lama.stokMin}/${lama.stokMaks} menjadi ${bersih.stokMin}/${bersih.stokMaks}")
                }
                if (lama.highAlert != bersih.highAlert || lama.lasa != bersih.lasa) add("penanda high alert/LASA diubah")
                if (lama.aktif != bersih.aktif) add(if (bersih.aktif) "diaktifkan lagi" else "dinonaktifkan")
            }
            master.ubahObat(bersih)
            catatAudit(oleh, "UBAH_OBAT", "${bersih.kode} ${bersih.namaLengkap}: " + berubah.ifEmpty { listOf("data umum diubah") }.joinToString("; "))
            "Perubahan tersimpan"
        }
    }

    suspend fun simpanPbf(p: Pbf, oleh: Pengguna): String = kunciTulis.withLock {
        require(Izin.masterData(oleh.peran)) { "Hanya kepala instalasi farmasi yang boleh mengubah data PBF" }
        val bersih = p.copy(nama = p.nama.trim(), alamat = p.alamat.trim(), telepon = p.telepon.trim())
        require(bersih.nama.isNotEmpty()) { "Nama PBF wajib diisi" }
        if (bersih.id == 0L) master.tambahPbf(bersih) else master.ubahPbf(bersih)
        catatAudit(oleh, if (bersih.id == 0L) "TAMBAH_PBF" else "UBAH_PBF", bersih.nama + if (bersih.aktif) "" else " (nonaktif)")
        "Data PBF tersimpan"
    }

    suspend fun simpanRuangan(r: Ruangan, oleh: Pengguna): String = kunciTulis.withLock {
        require(Izin.masterData(oleh.peran)) { "Hanya kepala instalasi farmasi yang boleh mengubah data ruangan" }
        val bersih = r.copy(nama = r.nama.trim())
        require(bersih.nama.isNotEmpty()) { "Nama ruangan wajib diisi" }
        if (bersih.id == 0L) master.tambahRuangan(bersih) else master.ubahRuangan(bersih)
        catatAudit(oleh, if (bersih.id == 0L) "TAMBAH_RUANGAN" else "UBAH_RUANGAN", bersih.nama + if (bersih.aktif) "" else " (nonaktif)")
        "Data ruangan tersimpan"
    }

    fun ringkasanStok(): Flow<List<InfoStok>> =
        stok.ringkasan(Waktu.hariIni()).map { daftar ->
            val hariIni = Waktu.hariIni()
            daftar.map { it.info(hariIni) }
        }

    fun batchObat(obatId: Long): Flow<List<BatchSaldo>> = stok.batchObat(obatId)

    fun batchKedaluwarsa(): Flow<List<BatchSaldo>> =
        stok.batchKedaluwarsa(Waktu.hariIni()).map { daftar -> daftar.filter { it.saldo > 0 } }

    fun kartuStok(obatId: Long): Flow<List<BarisKartu>> =
        stok.kartuStok(obatId).map { baris ->
            val sisa = KartuStok.sisaBerjalan(baris.map { it.mutasi.qty })
            baris.mapIndexed { i, b -> BarisKartu(b, sisa[i]) }
        }

    suspend fun pratinjauFefo(obatId: Long, jumlahKecil: Int): HasilFefo {
        val daftar = stok.batchObatSekali(obatId).map {
            StokBatch(it.batch.id, it.batch.noBatch, it.batch.ed, it.tersedia)
        }
        return Fefo.alokasi(daftar, jumlahKecil, Waktu.hariIni())
    }

    suspend fun ajukanPenerimaan(h: HeaderTerima, baris: List<BarisTerima>, oleh: Pengguna, permintaanId: Long? = null): String =
        kunciTulis.withLock {
            wajibPetugas(oleh)
            val minta = permintaanId?.let { permintaanDao.byId(it) ?: error("Permintaan tidak ditemukan") }
            if (minta != null) {
                require(minta.status == StatusPermintaan.TERBUKA) { "Permintaan ini sudah dicatat atau sudah selesai" }
                val b = baris.singleOrNull() ?: error("Penerimaan ini hanya untuk obat yang diminta kepala instalasi")
                require(b.obat.id == minta.obatId) { "Penerimaan ini hanya untuk obat yang diminta kepala instalasi" }
                require(Konversi.keKecil(b.jumlah, b.tingkat, b.obat.kemasan) == minta.jumlah) {
                    "Jumlah harus sama dengan permintaan: ${Konversi.uraikan(minta.jumlah, b.obat.kemasan)}"
                }
            }
            val pbf = h.pbfId?.let { master.pbf(it) } ?: error("Pilih PBF pemasok")
            val noFaktur = h.noFaktur.trim().uppercase()
            require(noFaktur.isNotEmpty()) { "Nomor faktur wajib diisi" }
            require(h.tanggalTerima <= Waktu.hariIni()) { "Tanggal terima tidak boleh tanggal yang akan datang" }
            require(baris.isNotEmpty()) { "Tambahkan minimal satu obat" }
            require(dokumenDao.hitungFaktur(pbf.id, noFaktur) == 0) {
                "Faktur $noFaktur dari ${pbf.nama} sudah pernah dicatat. Periksa riwayat dokumen"
            }
            var perhatian = false
            val sudahAda = mutableSetOf<String>()
            val items = baris.map { b ->
                val nama = b.obat.namaLengkap
                val noBatch = b.noBatch.trim().uppercase()
                require(noBatch.isNotEmpty()) { "Nomor batch $nama wajib diisi" }
                require(sudahAda.add("${b.obat.id}|$noBatch")) { "$nama batch $noBatch tertulis dua kali. Gabungkan jumlahnya" }
                val ed = b.ed ?: error("Tanggal kedaluwarsa $nama wajib diisi")
                when (CekEd.penerimaan(ed, h.tanggalTerima)) {
                    StatusEd.DITOLAK -> error("$nama batch $noBatch sudah kedaluwarsa. Jangan diterima")
                    StatusEd.PERINGATAN -> {
                        require(b.alasanEd.isNotBlank()) { "ED $nama kurang dari 2 tahun. Tulis alasan menerima" }
                        perhatian = true
                    }
                    StatusEd.AMAN -> Unit
                }
                stok.cariBatch(b.obat.id, noBatch)?.let { lama ->
                    require(lama.ed == ed) {
                        "Batch $noBatch $nama sudah tercatat dengan ED ${Fmt.tanggal(lama.ed)}. Periksa lagi ED di kemasan"
                    }
                }
                if (b.gtinPindai != null && b.obat.gtin != null) {
                    require(Gs1.normal(b.gtinPindai) == b.obat.gtin) { "Barcode yang dipindai bukan $nama" }
                }
                val kecil = Konversi.keKecil(b.jumlah, b.tingkat, b.obat.kemasan)
                if (b.obat.perluPerhatian) perhatian = true
                DokumenItem(
                    dokumenId = 0, obatId = b.obat.id, noBatch = noBatch, ed = ed, jumlah = kecil,
                    jumlahInput = b.jumlah, satuanInput = b.obat.kemasan.nama(b.tingkat), catatan = b.alasanEd.trim(),
                )
            }
            simpanDokumen(
                Dokumen(
                    noDokumen = "", jenis = JenisDokumen.TERIMA, status = StatusDokumen.MENUNGGU,
                    tanggal = h.tanggalTerima, pbfId = pbf.id, noFaktur = noFaktur,
                    noSuratPesanan = h.noSuratPesanan.trim().uppercase().ifEmpty { null },
                    keterangan = h.catatan.trim(), perluPerhatian = perhatian,
                    dibuatOleh = oleh.id, waktuDibuat = Waktu.sekarang(),
                ),
                items, oleh,
            ) { id, no ->
                if (minta != null) {
                    permintaanDao.ubah(
                        minta.copy(
                            status = StatusPermintaan.DIPROSES, dokumenId = id,
                            keteranganStatus = "Sudah dicatat di $no, menunggu persetujuan",
                        )
                    )
                }
            }
        }

    suspend fun ajukanDistribusi(ruanganId: Long?, baris: List<BarisKeluar>, catatan: String, oleh: Pengguna): String =
        kunciTulis.withLock {
            wajibPetugas(oleh)
            val ruangan = ruanganId?.let { master.ruangan(it) } ?: error("Pilih ruangan tujuan")
            require(baris.isNotEmpty()) { "Tambahkan minimal satu obat" }
            require(baris.map { it.obat.id }.toSet().size == baris.size) { "Ada obat yang tertulis dua kali. Gabungkan jumlahnya" }
            var perhatian = false
            val items = baris.flatMap { b ->
                val kecil = Konversi.keKecil(b.jumlah, b.tingkat, b.obat.kemasan)
                val fefo = pratinjauFefo(b.obat.id, kecil)
                require(fefo.cukup) {
                    "Stok ${b.obat.namaLengkap} tidak cukup. Yang bisa dikeluarkan hanya ${Konversi.uraikan(fefo.total, b.obat.kemasan)}"
                }
                if (b.obat.perluPerhatian) perhatian = true
                fefo.ambil.map { a ->
                    DokumenItem(
                        dokumenId = 0, obatId = b.obat.id, batchId = a.batchId, noBatch = a.noBatch, ed = a.ed,
                        jumlah = a.jumlah, jumlahInput = a.jumlah, satuanInput = b.obat.satuanKecil,
                        catatan = "Permintaan ${Konversi.kalimat(b.jumlah, b.tingkat, b.obat.kemasan)}",
                    )
                }
            }
            simpanDokumen(
                Dokumen(
                    noDokumen = "", jenis = JenisDokumen.DISTRIBUSI, status = StatusDokumen.MENUNGGU,
                    tanggal = Waktu.hariIni(), ruanganId = ruangan.id, keterangan = catatan.trim(),
                    perluPerhatian = perhatian, dibuatOleh = oleh.id, waktuDibuat = Waktu.sekarang(),
                ),
                items, oleh,
            )
        }

    suspend fun ajukanKeluarBatch(
        jenis: String,
        pbfId: Long?,
        noBeritaAcara: String,
        alasan: String,
        baris: List<BarisBatch>,
        oleh: Pengguna,
    ): String = kunciTulis.withLock {
        wajibPetugas(oleh)
        require(jenis == JenisDokumen.RETUR || jenis == JenisDokumen.PEMUSNAHAN) { "Jenis dokumen tidak dikenal" }
        val pbf = if (jenis == JenisDokumen.RETUR) (pbfId?.let { master.pbf(it) } ?: error("Pilih PBF tujuan retur")) else null
        val noBa = noBeritaAcara.trim().uppercase()
        if (jenis == JenisDokumen.PEMUSNAHAN) require(noBa.isNotEmpty()) { "Nomor berita acara pemusnahan wajib diisi" }
        require(alasan.isNotBlank()) { "Alasan wajib dipilih atau ditulis" }
        require(baris.isNotEmpty()) { "Tambahkan minimal satu batch" }
        require(baris.map { it.batch.id }.toSet().size == baris.size) { "Ada batch yang tertulis dua kali" }
        val tersedia = mutableMapOf<Long, Int>()
        val items = baris.map { b ->
            val kecil = Konversi.keKecil(b.jumlah, b.tingkat, b.obat.kemasan)
            val sisa = tersedia.getOrPut(b.batch.id) {
                stok.batchObatSekali(b.obat.id).firstOrNull { it.batch.id == b.batch.id }?.tersedia ?: 0
            }
            require(kecil <= sisa) {
                "Stok ${b.obat.namaLengkap} batch ${b.batch.noBatch} hanya ${Konversi.uraikan(sisa, b.obat.kemasan)}"
            }
            DokumenItem(
                dokumenId = 0, obatId = b.obat.id, batchId = b.batch.id, noBatch = b.batch.noBatch, ed = b.batch.ed,
                jumlah = kecil, jumlahInput = b.jumlah, satuanInput = b.obat.kemasan.nama(b.tingkat),
            )
        }
        simpanDokumen(
            Dokumen(
                noDokumen = "", jenis = jenis, status = StatusDokumen.MENUNGGU, tanggal = Waktu.hariIni(),
                pbfId = pbf?.id, noBeritaAcara = noBa.ifEmpty { null }, keterangan = alasan.trim(),
                perluPerhatian = baris.any { it.obat.perluPerhatian },
                dibuatOleh = oleh.id, waktuDibuat = Waktu.sekarang(),
            ),
            items, oleh,
        )
    }

    suspend fun ajukanOpname(obat: Obat, baris: List<BarisOpname>, catatan: String, oleh: Pengguna): String =
        kunciTulis.withLock {
            wajibPetugas(oleh)
            require(baris.isNotEmpty()) { "Tidak ada batch untuk dihitung" }
            var perhatian = false
            val items = baris.map { b ->
                val fisik = b.stokFisik ?: error("Isi hasil hitung batch ${b.batch.noBatch}. Tulis 0 kalau tidak ada")
                require(fisik >= 0) { "Hasil hitung tidak boleh minus" }
                require(fisik <= Konversi.BATAS) { "Hasil hitung batch ${b.batch.noBatch} terlalu besar" }
                val sistem = stok.saldoBatch(b.batch.id)
                if (fisik != sistem) {
                    require(b.alasan.isNotBlank()) { "Batch ${b.batch.noBatch} berbeda dengan sistem. Tulis alasannya" }
                    perhatian = true
                }
                DokumenItem(
                    dokumenId = 0, obatId = obat.id, batchId = b.batch.id, noBatch = b.batch.noBatch, ed = b.batch.ed,
                    jumlah = fisik, jumlahInput = fisik, satuanInput = obat.satuanKecil, stokSistem = sistem,
                    catatan = b.alasan.trim(),
                )
            }
            simpanDokumen(
                Dokumen(
                    noDokumen = "", jenis = JenisDokumen.OPNAME, status = StatusDokumen.MENUNGGU,
                    tanggal = Waktu.hariIni(), keterangan = catatan.trim(), perluPerhatian = perhatian,
                    dibuatOleh = oleh.id, waktuDibuat = Waktu.sekarang(),
                ),
                items, oleh,
            )
        }

    private fun wajibPetugas(oleh: Pengguna) =
        require(Izin.catatTransaksi(oleh.peran)) { "Transaksi hanya dicatat oleh petugas gudang" }

    private suspend fun simpanDokumen(
        d: Dokumen,
        items: List<DokumenItem>,
        oleh: Pengguna,
        setelah: suspend (Long, String) -> Unit = { _, _ -> },
    ): String =
        db.withTransaction {
            val awalan = NomorDokumen.awalan(d.jenis, LocalDate.now())
            val no = NomorDokumen.buat(d.jenis, LocalDate.now(), dokumenDao.hitungNomor(awalan) + 1)
            val id = dokumenDao.tambah(d.copy(noDokumen = no))
            dokumenDao.tambahItem(items.map { it.copy(dokumenId = id) })
            catatAudit(oleh, "AJUKAN", "$no ${JenisDokumen.label(d.jenis).lowercase()}, ${items.size} baris")
            setelah(id, no)
            no
        }

    fun dokumenMenunggu(): Flow<List<DokumenRingkas>> = dokumenDao.menunggu()
    fun semuaDokumen(): Flow<List<DokumenRingkas>> = dokumenDao.semua()
    fun dokumen(id: Long): Flow<DokumenRingkas?> = dokumenDao.ringkas(id)
    fun itemDokumen(id: Long): Flow<List<ItemDetail>> = dokumenDao.itemDetail(id)

    suspend fun setujui(dokumenId: Long, oleh: Pengguna): String = kunciTulis.withLock {
        db.withTransaction {
            val d = dokumenDao.byId(dokumenId) ?: error("Dokumen tidak ditemukan")
            wajibPemutus(d, oleh)
            if (d.status == StatusDokumen.MENUNGGU) teruskan(d, oleh) else setujuiAkhir(d, oleh)
        }
    }

    private suspend fun teruskan(d: Dokumen, oleh: Pengguna): String {
        dokumenDao.ubah(d.copy(status = StatusDokumen.DITERUSKAN, diperiksaOleh = oleh.id, waktuPeriksa = Waktu.sekarang()))
        catatAudit(oleh, "TERUSKAN", "${d.noDokumen} lolos pemeriksaan, diteruskan ke kepala instalasi")
        return "${d.noDokumen} diteruskan ke kepala instalasi"
    }

    private suspend fun setujuiAkhir(d: Dokumen, oleh: Pengguna): String {
        val items = dokumenDao.itemSekali(d.id)
        val sekarang = Waktu.sekarang()
        val tanggal = Waktu.epochDay(sekarang)
        val pembuat = penggunaDao.byId(d.dibuatOleh)?.nama ?: "-"
        val sumberTujuan = when (d.jenis) {
            JenisDokumen.TERIMA -> "Dari " + (d.pbfId?.let { master.pbf(it)?.nama } ?: "-")
            JenisDokumen.RETUR -> "Retur ke " + (d.pbfId?.let { master.pbf(it)?.nama } ?: "-")
            JenisDokumen.DISTRIBUSI -> "Ke " + (d.ruanganId?.let { master.ruangan(it)?.nama } ?: "-")
            JenisDokumen.PEMUSNAHAN -> "Dimusnahkan, BA ${d.noBeritaAcara ?: "-"}"
            else -> "Stok opname"
        }

        fun mutasi(i: DokumenItem, batchId: Long, qty: Int) = MutasiStok(
            dokumenId = d.id, noDokumen = d.noDokumen, jenis = d.jenis, obatId = i.obatId, batchId = batchId,
            qty = qty, waktu = sekarang, tanggal = tanggal, sumberTujuan = sumberTujuan, petugas = "$pembuat / ${oleh.nama}",
        )

        val catatan = mutableListOf<MutasiStok>()
        when (d.jenis) {
            JenisDokumen.TERIMA -> {
                val itemBaru = items.map { i ->
                    val ada = stok.cariBatch(i.obatId, i.noBatch)
                    if (ada != null) require(ada.ed == i.ed) { "Batch ${i.noBatch} sudah tercatat dengan ED berbeda" }
                    val batchId = ada?.id ?: stok.tambahBatch(Batch(obatId = i.obatId, noBatch = i.noBatch, ed = i.ed))
                    catatan += mutasi(i, batchId, i.jumlah)
                    i.copy(batchId = batchId)
                }
                dokumenDao.ubahItem(itemBaru)
            }
            JenisDokumen.OPNAME -> items.forEach { i ->
                val batchId = i.batchId ?: error("Data batch tidak lengkap")
                val saldo = stok.saldoBatch(batchId)
                require(saldo == i.stokSistem) {
                    "Stok batch ${i.noBatch} sudah berubah sejak dihitung. Tolak dokumen ini lalu hitung ulang"
                }
                catatan += mutasi(i, batchId, i.jumlah - saldo)
            }
            else -> {
                val perBatch = items.groupBy { it.batchId ?: error("Data batch tidak lengkap") }
                for ((batchId, isi) in perBatch) {
                    val perlu = isi.sumOf { it.jumlah }
                    val saldo = stok.saldoBatch(batchId)
                    require(saldo >= perlu) {
                        "Stok batch ${isi.first().noBatch} tinggal $saldo, tidak cukup. Tolak dokumen ini lalu buat ulang"
                    }
                    if (d.jenis == JenisDokumen.DISTRIBUSI) {
                        require(!Fefo.kedaluwarsa(isi.first().ed, tanggal)) {
                            "Batch ${isi.first().noBatch} sudah kedaluwarsa, tidak boleh didistribusikan"
                        }
                    }
                    isi.forEach { catatan += mutasi(it, batchId, -it.jumlah) }
                }
            }
        }
        stok.catatMutasi(catatan)
        dokumenDao.ubah(d.copy(status = StatusDokumen.FINAL, diverifikasiOleh = oleh.id, waktuVerifikasi = sekarang))
        catatAudit(oleh, "SETUJUI", "${d.noDokumen} disetujui, ${catatan.size} baris kartu stok")
        permintaanDao.untukDokumen(d.id)?.let { p ->
            permintaanDao.ubah(
                p.copy(
                    status = StatusPermintaan.SELESAI, selesaiOleh = d.dibuatOleh, waktuSelesai = sekarang,
                    keteranganStatus = "Sudah diterima lewat ${d.noDokumen}",
                )
            )
            val nama = master.obatSekali(p.obatId)?.namaLengkap ?: "obat"
            catatAudit(oleh, "PERMINTAAN_SELESAI", "Permintaan $nama selesai lewat ${d.noDokumen}")
        }
        return "${d.noDokumen} disetujui. Stok sudah diperbarui"
    }

    private fun wajibPemutus(d: Dokumen, oleh: Pengguna) {
        val tahap = Izin.tahap(d.status) ?: error("Dokumen ini sudah ${StatusDokumen.label(d.status).lowercase()}")
        require(tahap == oleh.peran) {
            if (tahap == Peran.APOTEKER) "Dokumen ini masih diperiksa apoteker" else "Dokumen ini menunggu persetujuan kepala instalasi"
        }
        require(d.dibuatOleh != oleh.id) { "Dokumen buatan sendiri tidak bisa diputuskan sendiri" }
    }

    suspend fun tolak(dokumenId: Long, alasan: String, oleh: Pengguna): String = kunciTulis.withLock {
        val d = dokumenDao.byId(dokumenId) ?: error("Dokumen tidak ditemukan")
        wajibPemutus(d, oleh)
        require(alasan.isNotBlank()) { "Tulis alasan penolakan supaya petugas tahu yang harus diperbaiki" }
        val sekarang = Waktu.sekarang()
        db.withTransaction {
            dokumenDao.ubah(
                d.copy(status = StatusDokumen.DITOLAK, diverifikasiOleh = oleh.id, waktuVerifikasi = sekarang, alasanTolak = alasan.trim())
            )
            bukaLagiPermintaan(d, "${d.noDokumen} ditolak: ${alasan.trim()}. Catat ulang penerimaannya")
        }
        catatAudit(oleh, "TOLAK", "${d.noDokumen} ditolak: ${alasan.trim()}")
        "${d.noDokumen} ditolak"
    }

    suspend fun batalkan(dokumenId: Long, oleh: Pengguna): String = kunciTulis.withLock {
        val d = dokumenDao.byId(dokumenId) ?: error("Dokumen tidak ditemukan")
        require(d.status in StatusDokumen.BELUM_FINAL) { "Hanya dokumen yang belum disetujui yang bisa dibatalkan" }
        require(d.dibuatOleh == oleh.id) { "Hanya pembuat dokumen yang bisa membatalkan" }
        db.withTransaction {
            dokumenDao.ubah(d.copy(status = StatusDokumen.DIBATALKAN))
            bukaLagiPermintaan(d, "${d.noDokumen} dibatalkan. Catat ulang penerimaannya")
        }
        catatAudit(oleh, "BATALKAN", "${d.noDokumen} dibatalkan pembuatnya")
        "${d.noDokumen} dibatalkan"
    }

    suspend fun arsipkan(ids: List<Long>, arsip: Boolean, oleh: Pengguna): String = kunciTulis.withLock {
        wajibPetugas(oleh)
        require(ids.isNotEmpty()) { "Tidak ada dokumen yang bisa diarsipkan" }
        val nomor = db.withTransaction {
            ids.map { id ->
                val d = dokumenDao.byId(id) ?: error("Dokumen tidak ditemukan")
                require(d.dibuatOleh == oleh.id) { "Hanya dokumen buatan sendiri yang bisa diarsipkan" }
                require(d.status == StatusDokumen.FINAL) { "Hanya dokumen yang sudah disetujui yang bisa diarsipkan" }
                dokumenDao.ubah(d.copy(diarsipkan = arsip))
                d.noDokumen
            }
        }
        if (arsip) {
            catatAudit(oleh, "ARSIPKAN", "${nomor.size} dokumen diarsipkan: ${nomor.joinToString(", ")}")
            "${nomor.size} dokumen dipindah ke arsip"
        } else {
            catatAudit(oleh, "KELUAR_ARSIP", "${nomor.joinToString(", ")} dikeluarkan dari arsip")
            "Dokumen dikeluarkan dari arsip"
        }
    }

    private suspend fun bukaLagiPermintaan(d: Dokumen, keterangan: String) {
        val p = permintaanDao.untukDokumen(d.id) ?: return
        if (p.status != StatusPermintaan.DIPROSES) return
        permintaanDao.ubah(p.copy(status = StatusPermintaan.TERBUKA, dokumenId = null, keteranganStatus = keterangan))
    }

    fun semuaPermintaan(): Flow<List<PermintaanRingkas>> =
        combine(permintaanDao.semua(), master.semuaObat(), penggunaDao.semua()) { daftar, obat, pengguna ->
            val obatId = obat.associateBy { it.id }
            val nama = pengguna.associate { it.id to it.nama }
            daftar.mapNotNull { p ->
                val o = obatId[p.obatId] ?: return@mapNotNull null
                PermintaanRingkas(p, o, nama[p.dibuatOleh] ?: "-")
            }
        }

    suspend fun mintaObat(obat: Obat, jumlah: Int, tingkat: Tingkat, alasan: String, catatan: String, oleh: Pengguna): String {
        require(Izin.mintaObat(oleh.peran)) { "Hanya kepala instalasi yang bisa meminta obat ke petugas" }
        require(jumlah > 0) { "Isi jumlah yang diminta" }
        val kecil = Konversi.keKecil(jumlah, tingkat, obat.kemasan)
        require(alasan.isNotBlank()) { "Pilih alasan permintaan" }
        permintaanDao.tambah(
            Permintaan(
                obatId = obat.id, jumlah = kecil, alasan = alasan, catatan = catatan.trim(),
                status = StatusPermintaan.TERBUKA, dibuatOleh = oleh.id, waktuDibuat = Waktu.sekarang(),
            )
        )
        val teks = "${obat.nama} ${obat.kekuatan} ${Konversi.uraikan(kecil, obat.kemasan)}"
        catatAudit(oleh, "MINTA_OBAT", "Meminta $teks: $alasan")
        return "Permintaan $teks terkirim ke petugas gudang"
    }

    suspend fun permintaanUntukTerima(id: Long): Pair<Permintaan, Obat> {
        val p = permintaanDao.byId(id) ?: error("Permintaan tidak ditemukan")
        require(p.status == StatusPermintaan.TERBUKA) { "Permintaan ini sudah dicatat atau sudah selesai" }
        val o = master.obatSekali(p.obatId) ?: error("Obat yang diminta tidak ditemukan")
        return p to o
    }

    suspend fun batalkanPermintaan(id: Long, oleh: Pengguna): String = kunciTulis.withLock {
        require(Izin.mintaObat(oleh.peran)) { "Hanya kepala instalasi yang bisa membatalkan permintaan" }
        val p = permintaanDao.byId(id) ?: error("Permintaan tidak ditemukan")
        require(p.status == StatusPermintaan.TERBUKA) { "Permintaan yang sudah dicatat petugas tidak bisa dibatalkan" }
        permintaanDao.ubah(
            p.copy(
                status = StatusPermintaan.DIBATALKAN, selesaiOleh = oleh.id, waktuSelesai = Waktu.sekarang(),
                keteranganStatus = "Dibatalkan ${oleh.nama}",
            )
        )
        val nama = master.obatSekali(p.obatId)?.namaLengkap ?: "obat"
        catatAudit(oleh, "BATAL_PERMINTAAN", "Permintaan $nama dibatalkan")
        "Permintaan dibatalkan"
    }

    suspend fun fakturPbf(pbfId: Long): List<String> = dokumenDao.fakturPbf(pbfId)

    suspend fun laporanBulan(tahun: Int, bulan: Int): List<BarisLaporan> {
        val awal = LocalDate.of(tahun, bulan, 1)
        return stok.laporan(awal.toEpochDay(), awal.plusMonths(1).minusDays(1).toEpochDay())
    }

    fun csvLaporan(periode: String, baris: List<BarisLaporan>): String = Csv.tabel(
        listOf("Periode", "Kode", "Nama obat", "Kekuatan", "Satuan", "Stok awal", "Masuk", "Keluar", "Penyesuaian", "Stok akhir"),
        baris.map { listOf(periode, it.kode, it.nama, it.kekuatan, it.satuanKecil, it.awal, it.masuk, it.keluar, it.penyesuaian, it.akhir) },
    )

    fun jejakAudit(): Flow<List<AuditLog>> = audit.terbaru()
}
