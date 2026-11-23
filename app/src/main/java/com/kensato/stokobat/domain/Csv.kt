package com.kensato.stokobat.domain

object Csv {
    const val PEMISAH = ';'
    const val MIME = "text/csv"
    private const val AKHIR_BARIS = "\r\n"

    fun sel(nilai: Any?): String {
        val s = nilai?.toString() ?: ""
        val perluKutip = s.any { it == PEMISAH || it == '"' || it == '\n' || it == '\r' }
        return if (perluKutip) "\"" + s.replace("\"", "\"\"") + "\"" else s
    }

    fun baris(nilai: List<Any?>): String = nilai.joinToString(PEMISAH.toString()) { sel(it) }

    fun tabel(kolom: List<String>, isi: List<List<Any?>>): String = buildString {
        append(baris(kolom)).append(AKHIR_BARIS)
        isi.forEach { append(baris(it)).append(AKHIR_BARIS) }
    }
}
