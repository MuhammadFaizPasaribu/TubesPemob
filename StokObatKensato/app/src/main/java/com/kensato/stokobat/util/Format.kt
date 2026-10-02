package com.kensato.stokobat.util

import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.Month
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Identitas aplikasi, diubah di satu tempat saja. */
object Info {
    const val NAMA_RS = "RS Kensato"
    const val NAMA_APLIKASI = "Stok Obat Kensato"
    const val GUDANG = "Gudang Instalasi Farmasi"
}

/** Tanggal disimpan sebagai epochDay (jumlah hari sejak 1970), waktu sebagai milidetik. */
object Waktu {
    fun sekarang(): Long = System.currentTimeMillis()
    fun hariIni(): Long = LocalDate.now().toEpochDay()
    fun epochDay(millis: Long): Long =
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
}

/** Format tampilan dalam bahasa Indonesia. */
object Fmt {
    private val lokal: Locale = Locale.forLanguageTag("id-ID")
    private val fTanggal = DateTimeFormatter.ofPattern("d MMM yyyy", lokal)
    private val fTanggalPanjang = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", lokal)
    private val fBulan = DateTimeFormatter.ofPattern("MMMM yyyy", lokal)
    private val fTanggalJam = DateTimeFormatter.ofPattern("d MMM yyyy, HH.mm", lokal)

    fun tanggal(epochDay: Long): String = LocalDate.ofEpochDay(epochDay).format(fTanggal)
    fun tanggalPanjang(epochDay: Long): String = LocalDate.ofEpochDay(epochDay).format(fTanggalPanjang)
    fun bulan(tahun: Int, bulan: Int): String = LocalDate.of(tahun, bulan, 1).format(fBulan)
    fun tanggalJam(millis: Long): String =
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(fTanggalJam)
    fun angka(n: Int): String = NumberFormat.getIntegerInstance(lokal).format(n)
    fun namaBulan(bulan: Int): String = Month.of(bulan).getDisplayName(java.time.format.TextStyle.FULL, lokal)

    /** "kedaluwarsa 10 hari lalu", "hari ini", "120 hari lagi". */
    fun sisaEd(ed: Long, hariIni: Long): String {
        val sisa = ed - hariIni
        return when {
            sisa < 0 -> "kedaluwarsa ${-sisa} hari lalu"
            sisa == 0L -> "kedaluwarsa hari ini"
            sisa < 60 -> "$sisa hari lagi"
            else -> "± ${sisa / 30} bulan lagi"
        }
    }
}
