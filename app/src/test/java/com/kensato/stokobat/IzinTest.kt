package com.kensato.stokobat

import com.kensato.stokobat.domain.Izin
import com.kensato.stokobat.domain.Peran
import com.kensato.stokobat.domain.StatusDokumen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IzinTest {
    @Test
    fun tidak_ada_dua_level_dengan_izin_sama() {
        val izin = Peran.SEMUA.associateWith { p -> Izin.daftar(p).map { it.boleh } }
        for (a in Peran.SEMUA) for (b in Peran.SEMUA) if (a != b) assertNotEquals("$a dan $b", izin[a], izin[b])
    }

    @Test
    fun hanya_petugas_yang_mencatat() {
        assertTrue(Izin.catatTransaksi(Peran.PETUGAS))
        assertFalse(Izin.catatTransaksi(Peran.APOTEKER))
        assertFalse(Izin.catatTransaksi(Peran.KEPALA))
    }

    @Test
    fun persetujuan_dua_tahap_apoteker_lalu_kepala() {
        assertEquals(Peran.APOTEKER, Izin.tahap(StatusDokumen.MENUNGGU))
        assertEquals(Peran.KEPALA, Izin.tahap(StatusDokumen.DITERUSKAN))
        assertNull(Izin.tahap(StatusDokumen.FINAL))
        assertNull(Izin.tahap(StatusDokumen.DITOLAK))
        assertNull(Izin.tahap(StatusDokumen.DIBATALKAN))
        for (status in StatusDokumen.BELUM_FINAL) {
            val pemutus = Peran.SEMUA.filter { Izin.bolehPutuskan(it, status) }
            assertEquals("Pemutus $status", 1, pemutus.size)
        }
        assertFalse(Izin.bolehPutuskan(Peran.KEPALA, StatusDokumen.MENUNGGU))
        assertFalse(Izin.bolehPutuskan(Peran.APOTEKER, StatusDokumen.DITERUSKAN))
        assertFalse(Izin.bolehPutuskan(Peran.PETUGAS, StatusDokumen.MENUNGGU))
    }

    @Test
    fun menu_pengelolaan_dan_permintaan_obat_hanya_kepala() {
        for (p in Peran.SEMUA) {
            val kepala = p == Peran.KEPALA
            assertEquals(kepala, Izin.masterData(p))
            assertEquals(kepala, Izin.kelolaPengguna(p))
            assertEquals(kepala, Izin.laporan(p))
            assertEquals(kepala, Izin.jejakAudit(p))
            assertEquals(kepala, Izin.mintaObat(p))
        }
    }

    @Test
    fun petugas_hanya_melihat_dokumennya_sendiri() {
        assertFalse(Izin.lihatSemuaDokumen(Peran.PETUGAS))
        assertTrue(Izin.lihatSemuaDokumen(Peran.APOTEKER))
        assertTrue(Izin.lihatSemuaDokumen(Peran.KEPALA))
    }
}
