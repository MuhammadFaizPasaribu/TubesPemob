package com.kensato.stokobat.domain

data class StokBatch(val batchId: Long, val noBatch: String, val ed: Long, val tersedia: Int)

data class Ambil(val batchId: Long, val noBatch: String, val ed: Long, val jumlah: Int)

data class HasilFefo(val ambil: List<Ambil>, val kurang: Int) {
    val cukup: Boolean get() = kurang == 0
    val total: Int get() = ambil.sumOf { it.jumlah }
}

object Fefo {
    fun kedaluwarsa(ed: Long, hariIni: Long): Boolean = ed <= hariIni

    fun alokasi(stok: List<StokBatch>, jumlah: Int, hariIni: Long): HasilFefo {
        require(jumlah > 0) { "Jumlah harus lebih dari 0" }
        var perlu = jumlah
        val ambil = mutableListOf<Ambil>()
        val urut = stok
            .filter { !kedaluwarsa(it.ed, hariIni) && it.tersedia > 0 }
            .sortedWith(compareBy<StokBatch>({ it.ed }, { it.batchId }))
        for (b in urut) {
            if (perlu == 0) break
            val n = minOf(perlu, b.tersedia)
            ambil += Ambil(b.batchId, b.noBatch, b.ed, n)
            perlu -= n
        }
        return HasilFefo(ambil, perlu)
    }
}

enum class StatusEd { DITOLAK, PERINGATAN, AMAN }

object CekEd {
    const val MIN_HARI_TERIMA = 730
    const val HARI_MERAH = 90
    const val HARI_KUNING = 180

    fun penerimaan(ed: Long, tanggalTerima: Long): StatusEd = when {
        ed <= tanggalTerima -> StatusEd.DITOLAK
        ed - tanggalTerima < MIN_HARI_TERIMA -> StatusEd.PERINGATAN
        else -> StatusEd.AMAN
    }
}

object KartuStok {
    fun sisaBerjalan(mutasi: List<Int>): List<Int> {
        var sisa = 0
        return mutasi.map { sisa += it; sisa }
    }
}
