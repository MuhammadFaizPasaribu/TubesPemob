package com.kensato.stokobat.domain

data class Akun(val id: Long, val peran: String, val ketua: Boolean, val aktif: Boolean)

object AturanAkun {
    fun bolehKelola(pelaku: Akun): Boolean = pelaku.aktif && pelaku.peran == Peran.KEPALA

    fun levelBoleh(pelaku: Akun): List<String> = when {
        !bolehKelola(pelaku) -> emptyList()
        pelaku.ketua -> Peran.SEMUA
        else -> listOf(Peran.APOTEKER, Peran.PETUGAS)
    }

    fun bolehUbah(pelaku: Akun, target: Akun): Boolean = when {
        !bolehKelola(pelaku) -> false
        target.id == pelaku.id -> true
        target.ketua -> false
        pelaku.ketua -> true
        else -> target.peran in levelBoleh(pelaku)
    }

    fun cekPerubahan(pelaku: Akun, lama: Akun?, peranBaru: String, aktifBaru: Boolean): String? {
        if (!bolehKelola(pelaku)) return "Hanya kepala instalasi yang boleh mengatur akun pengguna"
        if (peranBaru !in Peran.SEMUA) return "Pilih level pengguna"
        if (lama == null) {
            return if (peranBaru in levelBoleh(pelaku)) null else "Akun level kepala hanya bisa dibuat oleh ketua"
        }
        if (lama.ketua && lama.id != pelaku.id) return "Akun ketua hanya bisa diubah oleh ketua sendiri"
        if (!bolehUbah(pelaku, lama)) return "Akun level kepala hanya bisa diubah oleh ketua"
        if (lama.id == pelaku.id) {
            if (peranBaru != lama.peran) return "Level akun sendiri tidak bisa diganti"
            if (!aktifBaru) return "Akun sendiri tidak bisa dinonaktifkan"
            return null
        }
        if (peranBaru != lama.peran && peranBaru !in levelBoleh(pelaku)) return "Hanya ketua yang bisa menaikkan akun ke level kepala"
        return null
    }

    fun cekSerahKetua(pelaku: Akun, target: Akun): String? = when {
        !pelaku.aktif || !pelaku.ketua -> "Hanya ketua yang bisa menyerahkan jabatan ketua"
        target.id == pelaku.id -> "Pilih akun lain untuk menerima jabatan ketua"
        target.peran != Peran.KEPALA || target.ketua -> "Jabatan ketua hanya bisa diserahkan ke wakil kepala instalasi"
        !target.aktif -> "Akun wakil ini sedang nonaktif. Aktifkan dulu"
        else -> null
    }
}
