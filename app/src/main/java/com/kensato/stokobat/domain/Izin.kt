package com.kensato.stokobat.domain

object Izin {
    fun catatTransaksi(peran: String?): Boolean = peran == Peran.PETUGAS

    fun tahap(status: String): String? = when (status) {
        StatusDokumen.MENUNGGU -> Peran.APOTEKER
        StatusDokumen.DITERUSKAN -> Peran.KEPALA
        else -> null
    }

    fun bolehPutuskan(peran: String?, status: String): Boolean = peran != null && tahap(status) == peran

    fun periksa(peran: String?): Boolean = peran == Peran.APOTEKER

    fun setujuiAkhir(peran: String?): Boolean = peran == Peran.KEPALA

    fun mintaObat(peran: String?): Boolean = peran == Peran.KEPALA

    fun lihatSemuaDokumen(peran: String?): Boolean = peran == Peran.APOTEKER || peran == Peran.KEPALA

    fun laporan(peran: String?): Boolean = peran == Peran.KEPALA
    fun jejakAudit(peran: String?): Boolean = peran == Peran.KEPALA
    fun masterData(peran: String?): Boolean = peran == Peran.KEPALA
    fun kelolaPengguna(peran: String?): Boolean = peran == Peran.KEPALA

    data class Hak(val teks: String, val boleh: Boolean)

    fun daftar(peran: String?): List<Hak> = listOf(
        Hak("Melihat stok dan kartu stok", true),
        Hak("Mencatat terima obat, keluarkan obat, dan stok opname", catatTransaksi(peran)),
        Hak("Memeriksa dokumen petugas (tahap 1)", periksa(peran)),
        Hak("Persetujuan akhir, stok berubah (tahap 2)", setujuiAkhir(peran)),
        Hak("Meminta petugas menambah stok obat", mintaObat(peran)),
        Hak("Melihat dokumen semua orang", lihatSemuaDokumen(peran)),
        Hak("Laporan bulanan dan jejak audit", laporan(peran)),
        Hak("Mengatur master data obat, PBF, dan ruangan", masterData(peran)),
        Hak("Mengatur akun pengguna", kelolaPengguna(peran)),
    )
}
