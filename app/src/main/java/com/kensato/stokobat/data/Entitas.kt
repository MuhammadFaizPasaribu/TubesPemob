package com.kensato.stokobat.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.kensato.stokobat.domain.Akun
import com.kensato.stokobat.domain.CekEd
import com.kensato.stokobat.domain.Golongan
import com.kensato.stokobat.domain.Kemasan
import com.kensato.stokobat.util.Waktu

@Entity(tableName = "pengguna", indices = [Index(value = ["username"], unique = true)])
data class Pengguna(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nama: String,
    val username: String,
    val jabatan: String,
    val peran: String,
    val ketua: Boolean = false,
    val sandiHash: String,
    val salt: String,
    val aktif: Boolean = true,
)

val Pengguna.akun: Akun get() = Akun(id = id, peran = peran, ketua = ketua, aktif = aktif)

@Entity(tableName = "obat", indices = [Index(value = ["kode"], unique = true), Index("gtin")])
data class Obat(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kode: String,
    val nama: String,
    val namaTallMan: String? = null,
    val bentuk: String,
    val kekuatan: String,
    val golongan: String = Golongan.KERAS,
    val satuanKecil: String,
    val satuanTengah: String? = null,
    val isiTengah: Int = 0,
    val satuanBesar: String? = null,
    val isiBesar: Int = 0,
    val stokMin: Int = 0,
    val stokMaks: Int = 0,
    val highAlert: Boolean = false,
    val lasa: Boolean = false,
    val suhuSimpan: String = "Suhu ruang, di bawah 30°C",
    val gtin: String? = null,
    val nie: String? = null,
    val aktif: Boolean = true,
)

@Entity(tableName = "batch", indices = [Index(value = ["obatId", "noBatch"], unique = true)])
data class Batch(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val obatId: Long,
    val noBatch: String,
    val ed: Long,
)

@Entity(tableName = "pbf")
data class Pbf(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nama: String,
    val alamat: String = "",
    val telepon: String = "",
    val aktif: Boolean = true,
)

@Entity(tableName = "ruangan")
data class Ruangan(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nama: String,
    val aktif: Boolean = true,
)

@Entity(tableName = "dokumen", indices = [Index(value = ["noDokumen"], unique = true), Index("status")])
data class Dokumen(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val noDokumen: String,
    val jenis: String,
    val status: String,
    val tanggal: Long,
    val pbfId: Long? = null,
    val ruanganId: Long? = null,
    val noFaktur: String? = null,
    val noSuratPesanan: String? = null,
    val noBeritaAcara: String? = null,
    val keterangan: String = "",
    val perluPerhatian: Boolean = false,
    val dibuatOleh: Long,
    val waktuDibuat: Long,
    val diperiksaOleh: Long? = null,
    val waktuPeriksa: Long? = null,
    val diverifikasiOleh: Long? = null,
    val waktuVerifikasi: Long? = null,
    val alasanTolak: String? = null,
    val diarsipkan: Boolean = false,
)

@Entity(tableName = "permintaan", indices = [Index("status"), Index("obatId")])
data class Permintaan(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val obatId: Long,
    val jumlah: Int,
    val alasan: String,
    val catatan: String = "",
    val status: String,
    val dibuatOleh: Long,
    val waktuDibuat: Long,
    val selesaiOleh: Long? = null,
    val waktuSelesai: Long? = null,
    val dokumenId: Long? = null,
    val keteranganStatus: String? = null,
)

@Entity(tableName = "dokumen_item", indices = [Index("dokumenId"), Index("batchId")])
data class DokumenItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dokumenId: Long,
    val obatId: Long,
    val batchId: Long? = null,
    val noBatch: String,
    val ed: Long,
    val jumlah: Int,
    val jumlahInput: Int,
    val satuanInput: String,
    val stokSistem: Int? = null,
    val catatan: String = "",
)

@Entity(tableName = "mutasi_stok", indices = [Index("obatId"), Index("batchId"), Index("dokumenId")])
data class MutasiStok(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dokumenId: Long,
    val noDokumen: String,
    val jenis: String,
    val obatId: Long,
    val batchId: Long,
    val qty: Int,
    val waktu: Long,
    val tanggal: Long,
    val sumberTujuan: String,
    val petugas: String,
)

@Entity(tableName = "audit_log")
data class AuditLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val waktu: Long,
    val penggunaId: Long,
    val namaPengguna: String,
    val aksi: String,
    val detail: String,
)

data class StokObat(
    @Embedded val obat: Obat,
    val saldo: Int,
    val saldoKedaluwarsa: Int,
    val dipesan: Int,
    val edTerdekat: Long?,
    val pertamaMasuk: Long?,
    val terakhirKeluar: Long?,
)

data class BatchSaldo(
    @Embedded val batch: Batch,
    val saldo: Int,
    val dipesan: Int,
)

data class BarisMutasi(
    @Embedded val mutasi: MutasiStok,
    val noBatch: String,
    val ed: Long,
)

data class DokumenRingkas(
    @Embedded val dokumen: Dokumen,
    val namaPembuat: String,
    val namaPemeriksa: String?,
    val namaVerifikator: String?,
    val namaPbf: String?,
    val namaRuangan: String?,
    val jumlahItem: Int,
)

data class PermintaanRingkas(
    val permintaan: Permintaan,
    val obat: Obat,
    val namaPembuat: String,
)

data class ItemDetail(
    @Embedded val item: DokumenItem,
    val namaObat: String,
    val namaTallMan: String?,
    val kekuatan: String,
    val satuanKecil: String,
    val satuanTengah: String?,
    val isiTengah: Int,
    val satuanBesar: String?,
    val isiBesar: Int,
    val highAlert: Boolean,
    val lasa: Boolean,
    val golongan: String,
)

data class BarisLaporan(
    val obatId: Long,
    val kode: String,
    val nama: String,
    val kekuatan: String,
    val satuanKecil: String,
    val awal: Int,
    val masuk: Int,
    val keluar: Int,
    val penyesuaian: Int,
)

val Obat.kemasan: Kemasan get() = Kemasan(satuanKecil, satuanTengah, isiTengah, satuanBesar, isiBesar)
val Obat.namaTampil: String get() = namaTallMan ?: nama
val Obat.namaLengkap: String get() = "$namaTampil $kekuatan"
val Obat.perluPerhatian: Boolean get() = highAlert || golongan in Golongan.KHUSUS

val ItemDetail.kemasan: Kemasan get() = Kemasan(satuanKecil, satuanTengah, isiTengah, satuanBesar, isiBesar)
val ItemDetail.namaLengkap: String get() = "${namaTallMan ?: namaObat} $kekuatan"

val BatchSaldo.tersedia: Int get() = saldo - dipesan
val BarisLaporan.akhir: Int get() = awal + masuk - keluar + penyesuaian

data class InfoStok(
    val stok: StokObat,
    val bisaDipakai: Int,
    val kosong: Boolean,
    val menipis: Boolean,
    val berlebih: Boolean,
    val adaKedaluwarsa: Boolean,
    val sisaHariEd: Long?,
    val tidakBergerak: Boolean,
) {
    val edMerah: Boolean get() = sisaHariEd != null && sisaHariEd <= CekEd.HARI_MERAH
    val edKuning: Boolean get() = sisaHariEd != null && sisaHariEd > CekEd.HARI_MERAH && sisaHariEd <= CekEd.HARI_KUNING
    val adaMasalah: Boolean get() = kosong || menipis || adaKedaluwarsa || edMerah || edKuning || tidakBergerak
}

const val HARI_TIDAK_BERGERAK = 90

fun StokObat.info(hariIni: Long = Waktu.hariIni()): InfoStok {
    val bisaDipakai = saldo - saldoKedaluwarsa
    val acuan = terakhirKeluar ?: pertamaMasuk
    val diam = bisaDipakai > 0 && acuan != null && hariIni - Waktu.epochDay(acuan) >= HARI_TIDAK_BERGERAK
    return InfoStok(
        stok = this,
        bisaDipakai = bisaDipakai,
        kosong = bisaDipakai <= 0,
        menipis = bisaDipakai in 1..obat.stokMin,
        berlebih = obat.stokMaks > 0 && bisaDipakai > obat.stokMaks,
        adaKedaluwarsa = saldoKedaluwarsa > 0,
        sisaHariEd = edTerdekat?.let { it - hariIni },
        tidakBergerak = diam,
    )
}

data class HasilPindai(val obat: Obat, val batch: String?, val ed: Long?, val gtin: String)
