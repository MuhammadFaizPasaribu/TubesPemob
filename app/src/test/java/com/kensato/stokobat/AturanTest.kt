package com.kensato.stokobat

import com.kensato.stokobat.domain.CekEd
import com.kensato.stokobat.domain.Fefo
import com.kensato.stokobat.domain.Gs1
import com.kensato.stokobat.domain.KartuStok
import com.kensato.stokobat.domain.Keamanan
import com.kensato.stokobat.domain.Kemasan
import com.kensato.stokobat.domain.Konversi
import com.kensato.stokobat.domain.StatusEd
import com.kensato.stokobat.domain.StokBatch
import com.kensato.stokobat.domain.Tingkat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AturanTest {
    private val tablet = Kemasan("tablet", "strip", 10, "dus", 100)
    private val botol = Kemasan("botol", besar = "karton", isiBesar = 40)

    @Test
    fun konversi_dus_ke_tablet() {
        assertEquals(200, Konversi.keKecil(2, Tingkat.BESAR, tablet))
        assertEquals(30, Konversi.keKecil(3, Tingkat.TENGAH, tablet))
        assertEquals(7, Konversi.keKecil(7, Tingkat.KECIL, tablet))
        assertEquals(80, Konversi.keKecil(2, Tingkat.BESAR, botol))
    }

    @Test
    fun konversi_menolak_angka_nol_dan_terlalu_besar() {
        assertTrue(runCatching { Konversi.keKecil(0, Tingkat.BESAR, tablet) }.isFailure)
        assertTrue(runCatching { Konversi.keKecil(20_000, Tingkat.BESAR, tablet) }.isFailure)
        assertTrue(runCatching { Konversi.keKecil(1, Tingkat.TENGAH, botol) }.isFailure)
    }

    @Test
    fun uraikan_jumlah_ke_satuan_campuran() {
        assertEquals("12 dus + 3 strip + 4 tablet", Konversi.uraikan(1234, tablet))
        assertEquals("1 dus", Konversi.uraikan(100, tablet))
        assertEquals("0 tablet", Konversi.uraikan(0, tablet))
        assertEquals("2 karton + 5 botol", Konversi.uraikan(85, botol))
        assertEquals("1 dus = 10 strip = 100 tablet", tablet.keterangan())
        assertEquals(listOf(Tingkat.BESAR, Tingkat.KECIL), botol.pilihan())
    }

    @Test
    fun fefo_mengambil_ed_terdekat_dan_melewati_yang_kedaluwarsa() {
        val hariIni = 1000L
        val stok = listOf(
            StokBatch(1, "LAMA-ED-LEWAT", ed = 990, tersedia = 50),
            StokBatch(2, "B-JAUH", ed = 1500, tersedia = 100),
            StokBatch(3, "B-DEKAT", ed = 1100, tersedia = 30),
        )
        val hasil = Fefo.alokasi(stok, 50, hariIni)
        assertTrue(hasil.cukup)
        assertEquals(listOf("B-DEKAT", "B-JAUH"), hasil.ambil.map { it.noBatch })
        assertEquals(listOf(30, 20), hasil.ambil.map { it.jumlah })
    }

    @Test
    fun fefo_melaporkan_kekurangan() {
        val hasil = Fefo.alokasi(listOf(StokBatch(1, "A", ed = 2000, tersedia = 10)), 25, 1000)
        assertFalse(hasil.cukup)
        assertEquals(15, hasil.kurang)
    }

    @Test
    fun cek_ed_saat_terima() {
        val terima = 10_000L
        assertEquals(StatusEd.DITOLAK, CekEd.penerimaan(terima, terima))
        assertEquals(StatusEd.PERINGATAN, CekEd.penerimaan(terima + 300, terima))
        assertEquals(StatusEd.AMAN, CekEd.penerimaan(terima + 800, terima))
    }

    @Test
    fun baca_barcode_gs1_mentah_dan_kurung() {
        val gtin = Gs1.denganCekDigit("899123456789")
        val mentah = "]d201${"0$gtin"}17280531" + "10ABC123\u001D21SN0001"
        val a = Gs1.baca(mentah)!!
        assertEquals("0$gtin", a.gtin)
        assertEquals("ABC123", a.batch)
        assertEquals("SN0001", a.serial)
        assertEquals(LocalDate.of(2028, 5, 31).toEpochDay(), a.ed)

        val b = Gs1.baca("(01)0$gtin(17)270600(10)XYZ9")!!
        assertEquals("XYZ9", b.batch)
        assertEquals(LocalDate.of(2027, 6, 30).toEpochDay(), b.ed)
    }

    @Test
    fun baca_barcode_ean13_dan_tolak_yang_rusak() {
        val ean = Gs1.denganCekDigit("899123456789")
        assertEquals("0$ean", Gs1.baca(ean)!!.gtin)
        assertTrue(Gs1.gtinValid(ean))
        assertFalse(Gs1.gtinValid(ean.dropLast(1) + ((ean.last() - '0' + 1) % 10)))
        assertNull(Gs1.baca("bukan barcode"))
        assertNull(Gs1.tanggal("281399"))
    }

    @Test
    fun barcode_contoh_demo_terbaca() {
        val a = Gs1.baca("0102000001000014" + "17291130" + "10PCT2911")!!
        assertEquals("02000001000014", a.gtin)
        assertEquals("PCT2911", a.batch)
        assertEquals(LocalDate.of(2029, 11, 30).toEpochDay(), a.ed)
        assertTrue(Gs1.gtinValid(a.gtin!!))
        assertEquals("02000001000076", Gs1.baca("2000001000076")!!.gtin)
    }

    @Test
    fun password_disimpan_sebagai_hash() {
        val salt = "garam-tetap"
        val hash = Keamanan.hash("kepala123", salt)
        assertTrue(Keamanan.cocok("kepala123", salt, hash))
        assertFalse(Keamanan.cocok("kepala124", salt, hash))
        assertFalse(Keamanan.cocok("kepala123", "garam-lain", hash))
        assertFalse(hash.contains("kepala123"))
        assertFalse(Keamanan.saltBaru() == Keamanan.saltBaru())
    }

    @Test
    fun aturan_username_dan_password() {
        assertEquals("kensato", Keamanan.normalUsername("  Kensato "))
        assertNull(Keamanan.cekUsername("kensato"))
        assertNull(Keamanan.cekUsername("wakil.kepala_2"))
        assertTrue(Keamanan.cekUsername("ab") != null)
        assertTrue(Keamanan.cekUsername("nama orang") != null)
        assertTrue(Keamanan.cekUsername("2kepala") != null)
        assertNull(Keamanan.cekPassword("kepala123"))
        assertTrue(Keamanan.cekPassword("pendek1") != null)
        assertTrue(Keamanan.cekPassword("tanpaangka") != null)
        assertTrue(Keamanan.cekPassword("12345678") != null)
        assertTrue(Keamanan.cekPassword("ada spasi1") != null)
    }

    @Test
    fun kartu_stok_sisa_berjalan() {
        assertEquals(listOf(100, 70, 75, 0), KartuStok.sisaBerjalan(listOf(100, -30, 5, -75)))
    }
}
