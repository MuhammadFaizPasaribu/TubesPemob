package com.kensato.stokobat

import com.kensato.stokobat.domain.Akun
import com.kensato.stokobat.domain.AturanAkun
import com.kensato.stokobat.domain.Peran
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AturanAkunTest {
    private val ketua = Akun(1, Peran.KEPALA, ketua = true, aktif = true)
    private val wakil = Akun(2, Peran.KEPALA, ketua = false, aktif = true)
    private val wakilLain = Akun(3, Peran.KEPALA, ketua = false, aktif = true)
    private val apoteker = Akun(4, Peran.APOTEKER, ketua = false, aktif = true)
    private val petugas = Akun(5, Peran.PETUGAS, ketua = false, aktif = true)

    @Test
    fun hanya_kepala_yang_bisa_kelola_akun() {
        assertTrue(AturanAkun.bolehKelola(ketua))
        assertTrue(AturanAkun.bolehKelola(wakil))
        assertFalse(AturanAkun.bolehKelola(apoteker))
        assertFalse(AturanAkun.bolehKelola(petugas))
        assertFalse(AturanAkun.bolehKelola(wakil.copy(aktif = false)))
    }

    @Test
    fun wakil_tidak_bisa_menyentuh_ketua() {
        assertFalse(AturanAkun.bolehUbah(wakil, ketua))
        assertNotNull(AturanAkun.cekPerubahan(wakil, ketua, Peran.APOTEKER, aktifBaru = true))
        assertNotNull(AturanAkun.cekPerubahan(wakil, ketua, Peran.KEPALA, aktifBaru = false))
        assertNotNull(AturanAkun.cekPerubahan(wakil, ketua, Peran.KEPALA, aktifBaru = true))
    }

    @Test
    fun wakil_hanya_mengatur_apoteker_dan_petugas() {
        assertEquals(listOf(Peran.APOTEKER, Peran.PETUGAS), AturanAkun.levelBoleh(wakil))
        assertFalse(AturanAkun.bolehUbah(wakil, wakilLain))
        assertNotNull(AturanAkun.cekPerubahan(wakil, wakilLain, Peran.PETUGAS, aktifBaru = false))
        assertNull(AturanAkun.cekPerubahan(wakil, apoteker, Peran.PETUGAS, aktifBaru = false))
        assertNull(AturanAkun.cekPerubahan(wakil, petugas, Peran.APOTEKER, aktifBaru = true))
        assertNotNull(AturanAkun.cekPerubahan(wakil, null, Peran.KEPALA, aktifBaru = true))
        assertNotNull(AturanAkun.cekPerubahan(wakil, petugas, Peran.KEPALA, aktifBaru = true))
        assertNull(AturanAkun.cekPerubahan(wakil, null, Peran.PETUGAS, aktifBaru = true))
    }

    @Test
    fun ketua_mengatur_semua_akun_lain() {
        assertEquals(Peran.SEMUA, AturanAkun.levelBoleh(ketua))
        assertNull(AturanAkun.cekPerubahan(ketua, wakil, Peran.APOTEKER, aktifBaru = true))
        assertNull(AturanAkun.cekPerubahan(ketua, wakil, Peran.KEPALA, aktifBaru = false))
        assertNull(AturanAkun.cekPerubahan(ketua, null, Peran.KEPALA, aktifBaru = true))
        assertNull(AturanAkun.cekPerubahan(ketua, petugas, Peran.KEPALA, aktifBaru = true))
    }

    @Test
    fun akun_sendiri_tidak_bisa_turun_level_atau_nonaktif() {
        for (diri in listOf(ketua, wakil)) {
            assertTrue(AturanAkun.bolehUbah(diri, diri))
            assertNull(AturanAkun.cekPerubahan(diri, diri, Peran.KEPALA, aktifBaru = true))
            assertNotNull(AturanAkun.cekPerubahan(diri, diri, Peran.APOTEKER, aktifBaru = true))
            assertNotNull(AturanAkun.cekPerubahan(diri, diri, Peran.KEPALA, aktifBaru = false))
        }
    }

    @Test
    fun serah_jabatan_ketua_hanya_ke_wakil_aktif() {
        assertNull(AturanAkun.cekSerahKetua(ketua, wakil))
        assertNotNull(AturanAkun.cekSerahKetua(wakil, wakilLain))
        assertNotNull(AturanAkun.cekSerahKetua(ketua, ketua))
        assertNotNull(AturanAkun.cekSerahKetua(ketua, apoteker))
        assertNotNull(AturanAkun.cekSerahKetua(ketua, wakil.copy(aktif = false)))
    }
}
