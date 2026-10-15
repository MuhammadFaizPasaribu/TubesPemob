package com.kensato.stokobat.domain

import java.time.LocalDate
import java.time.YearMonth

data class DataGs1(
    val gtin: String? = null,
    val batch: String? = null,
    val ed: Long? = null,
    val serial: String? = null,
    val nie: String? = null,
)

object Gs1 {
    private const val GS = '\u001D'

    private val panjangTetap = mapOf(
        "00" to 18, "01" to 14, "02" to 14, "11" to 6, "12" to 6, "13" to 6,
        "15" to 6, "16" to 6, "17" to 6, "20" to 2,
    )

    fun baca(teks: String): DataGs1? {
        var s = teks.trim().replace("<GS>", GS.toString())
        if (s.length > 3 && s.startsWith("]")) s = s.substring(3)
        if (s.isEmpty()) return null
        if (s.all { it.isDigit() } && s.length in setOf(8, 12, 13, 14)) return DataGs1(gtin = normal(s))
        val bagian = (if (s.startsWith("(")) bacaKurung(s) else bacaMentah(s)) ?: return null
        val hasil = DataGs1(
            gtin = bagian["01"]?.let { normal(it) },
            batch = bagian["10"]?.trim()?.ifEmpty { null },
            ed = bagian["17"]?.let { tanggal(it) },
            serial = bagian["21"],
            nie = bagian["90"],
        )
        return if (hasil.gtin == null && hasil.batch == null && hasil.ed == null) null else hasil
    }

    private fun bacaKurung(s: String): Map<String, String>? {
        val pola = Regex("""\((\d{2,4})\)([^(]*)""")
        val hasil = pola.findAll(s).associate { it.groupValues[1] to it.groupValues[2].trim(GS, ' ') }
        return hasil.ifEmpty { null }
    }

    private fun bacaMentah(s: String): Map<String, String>? {
        val hasil = mutableMapOf<String, String>()
        var i = 0
        while (i < s.length) {
            if (s[i] == GS) { i++; continue }
            val panjangAi = panjangAi(s, i) ?: return null
            val ai = s.substring(i, i + panjangAi)
            i += panjangAi
            val tetap = when {
                ai.length == 2 -> panjangTetap[ai]
                ai.length == 3 && ai.startsWith("41") -> 13
                ai.length == 4 && ai.take(2) in setOf("31", "32", "33", "34", "35", "36") -> 6
                else -> null
            }
            val nilai: String
            if (tetap != null) {
                if (i + tetap > s.length) return null
                nilai = s.substring(i, i + tetap)
                i += tetap
            } else {
                val akhir = s.indexOf(GS, i).let { if (it < 0) s.length else it }
                nilai = s.substring(i, akhir)
                i = akhir
            }
            hasil[ai] = nilai
        }
        return hasil.ifEmpty { null }
    }

    private fun panjangAi(s: String, i: Int): Int? {
        if (i + 2 > s.length) return null
        val dua = s.substring(i, i + 2)
        if (!dua.all { it.isDigit() }) return null
        val n = when (dua) {
            "23", "24", "25", "40", "41", "42", "43" -> 3
            "31", "32", "33", "34", "35", "36", "39", "70", "71", "72", "80", "81", "82" -> 4
            else -> 2
        }
        return if (i + n <= s.length) n else null
    }

    fun tanggal(yymmdd: String): Long? {
        if (yymmdd.length != 6 || !yymmdd.all { it.isDigit() }) return null
        val tahun = 2000 + yymmdd.substring(0, 2).toInt()
        val bulan = yymmdd.substring(2, 4).toInt()
        val hari = yymmdd.substring(4, 6).toInt()
        if (bulan !in 1..12) return null
        val ym = YearMonth.of(tahun, bulan)
        val d = if (hari == 0) ym.lengthOfMonth() else hari
        if (d > ym.lengthOfMonth()) return null
        return LocalDate.of(tahun, bulan, d).toEpochDay()
    }

    fun normal(gtin: String): String = gtin.trim().padStart(14, '0')

    fun denganCekDigit(badan: String): String {
        val angka = badan.map { it - '0' }.reversed()
        val jumlah = angka.mapIndexed { i, d -> if (i % 2 == 0) d * 3 else d }.sum()
        return badan + (10 - jumlah % 10) % 10
    }

    fun gtinValid(gtin: String): Boolean {
        val g = gtin.trim()
        if (g.length !in setOf(8, 12, 13, 14) || !g.all { it.isDigit() }) return false
        return denganCekDigit(g.dropLast(1)) == g
    }
}
