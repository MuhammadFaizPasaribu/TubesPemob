package com.kensato.stokobat.domain

import java.time.LocalDate
import java.time.format.DateTimeFormatter

object Peran {
    const val KEPALA = "KEPALA"
    const val APOTEKER = "APOTEKER"
    const val PETUGAS = "PETUGAS"

    val SEMUA = listOf(KEPALA, APOTEKER, PETUGAS)

    fun label(peran: String?) = when (peran) {
        KEPALA -> "Kepala instalasi"
        APOTEKER -> "Apoteker"
        else -> "Petugas gudang"
    }
}

object JenisDokumen {
    const val TERIMA = "TERIMA"
    const val DISTRIBUSI = "DISTRIBUSI"
    const val RETUR = "RETUR"
    const val PEMUSNAHAN = "PEMUSNAHAN"
    const val OPNAME = "OPNAME"

    val KELUAR = setOf(DISTRIBUSI, RETUR, PEMUSNAHAN)

    fun label(jenis: String) = when (jenis) {
        TERIMA -> "Terima obat"
        DISTRIBUSI -> "Distribusi ke ruangan"
        RETUR -> "Retur ke PBF"
        PEMUSNAHAN -> "Pemusnahan"
        else -> "Stok opname"
    }

    fun kode(jenis: String) = when (jenis) {
        TERIMA -> "TRM"
        DISTRIBUSI -> "DST"
        RETUR -> "RTR"
        PEMUSNAHAN -> "MSN"
        else -> "OPN"
    }
}

object StatusDokumen {
    const val MENUNGGU = "MENUNGGU"
    const val DITERUSKAN = "DITERUSKAN"
    const val FINAL = "FINAL"
    const val DITOLAK = "DITOLAK"
    const val DIBATALKAN = "DIBATALKAN"

    val BELUM_FINAL = setOf(MENUNGGU, DITERUSKAN)

    fun label(status: String) = when (status) {
        MENUNGGU -> "Diperiksa apoteker"
        DITERUSKAN -> "Menunggu persetujuan kepala"
        FINAL -> "Disetujui"
        DITOLAK -> "Ditolak"
        else -> "Dibatalkan"
    }
}

object StatusPermintaan {
    const val TERBUKA = "TERBUKA"
    const val DIPROSES = "DIPROSES"
    const val SELESAI = "SELESAI"
    const val DIBATALKAN = "DIBATALKAN"

    val AKTIF = setOf(TERBUKA, DIPROSES)
}

object AlasanPermintaan {
    val SEMUA = listOf("Stok habis", "Stok menipis", "Kedaluwarsa, perlu ganti", "Kebutuhan naik")
}

object Golongan {
    const val BEBAS = "BEBAS"
    const val BEBAS_TERBATAS = "BEBAS_TERBATAS"
    const val KERAS = "KERAS"
    const val PSIKOTROPIKA = "PSIKOTROPIKA"
    const val NARKOTIKA = "NARKOTIKA"

    val SEMUA = listOf(BEBAS, BEBAS_TERBATAS, KERAS, PSIKOTROPIKA, NARKOTIKA)
    val KHUSUS = setOf(PSIKOTROPIKA, NARKOTIKA)

    fun label(golongan: String) = when (golongan) {
        BEBAS -> "Obat bebas"
        BEBAS_TERBATAS -> "Obat bebas terbatas"
        KERAS -> "Obat keras"
        PSIKOTROPIKA -> "Psikotropika"
        else -> "Narkotika"
    }
}

object NomorDokumen {
    fun awalan(jenis: String, tanggal: LocalDate): String =
        JenisDokumen.kode(jenis) + "-" + tanggal.format(DateTimeFormatter.BASIC_ISO_DATE) + "-"

    fun buat(jenis: String, tanggal: LocalDate, urut: Int): String =
        awalan(jenis, tanggal) + urut.toString().padStart(3, '0')
}
