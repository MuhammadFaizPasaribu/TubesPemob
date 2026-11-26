package com.kensato.stokobat

import com.kensato.stokobat.domain.Csv
import org.junit.Assert.assertEquals
import org.junit.Test

class CsvTest {
    @Test
    fun nilai_biasa_tidak_dikutip() {
        assertEquals("Paracetamol", Csv.sel("Paracetamol"))
        assertEquals("1000", Csv.sel(1000))
        assertEquals("", Csv.sel(null))
    }

    @Test
    fun koma_desimal_aman_tanpa_kutip() {
        assertEquals("7,46%", Csv.sel("7,46%"))
    }

    @Test
    fun titik_koma_dan_kutip_dibungkus() {
        assertEquals("\"Obat A; dus\"", Csv.sel("Obat A; dus"))
        assertEquals("\"Tablet \"\"salut\"\"\"", Csv.sel("Tablet \"salut\""))
    }

    @Test
    fun tabel_dengan_judul_kolom_dan_crlf() {
        val isi = Csv.tabel(listOf("Kode", "Nama"), listOf(listOf("OB001", "Paracetamol"), listOf("OB002", "Amoxicillin")))
        assertEquals("Kode;Nama\r\nOB001;Paracetamol\r\nOB002;Amoxicillin\r\n", isi)
    }
}
