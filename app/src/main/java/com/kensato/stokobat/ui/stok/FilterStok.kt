package com.kensato.stokobat.ui.stok

import com.kensato.stokobat.data.InfoStok

enum class FilterStok(val label: String, val gabungan: Boolean = false) {
    SEMUA("Semua"),
    KOSONG("Stok habis"),
    MENIPIS("Di bawah minimum"),
    KEDALUWARSA("Ada yang kedaluwarsa"),
    ED3("ED < 3 bulan"),
    ED6("ED 3 sampai 6 bulan"),
    DIAM("Tidak bergerak 3 bulan"),
    HABIS_ATAU_KEDALUWARSA("Habis atau kedaluwarsa", gabungan = true),
    MENIPIS_ATAU_ED3("Menipis atau ED < 3 bulan", gabungan = true),
    KEDALUWARSA_ATAU_ED3("Kedaluwarsa atau ED < 3 bulan", gabungan = true);

    fun cocok(s: InfoStok): Boolean = when (this) {
        SEMUA -> true
        KOSONG -> s.kosong
        MENIPIS -> s.menipis
        KEDALUWARSA -> s.adaKedaluwarsa
        ED3 -> s.edMerah
        ED6 -> s.edKuning
        DIAM -> s.tidakBergerak
        HABIS_ATAU_KEDALUWARSA -> s.kosong || s.adaKedaluwarsa
        MENIPIS_ATAU_ED3 -> s.menipis || s.edMerah
        KEDALUWARSA_ATAU_ED3 -> s.adaKedaluwarsa || s.edMerah
    }

    fun hitung(daftar: List<InfoStok>): Int = daftar.count { cocok(it) }

    companion object {
        fun dari(nama: String?): FilterStok = entries.firstOrNull { it.name == nama } ?: SEMUA
    }
}
