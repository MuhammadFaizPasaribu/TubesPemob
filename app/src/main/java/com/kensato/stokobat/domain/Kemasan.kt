package com.kensato.stokobat.domain

enum class Tingkat { BESAR, TENGAH, KECIL }

data class Kemasan(
    val kecil: String,
    val tengah: String? = null,
    val isiTengah: Int = 0,
    val besar: String? = null,
    val isiBesar: Int = 0,
) {
    val adaTengah: Boolean get() = !tengah.isNullOrBlank() && isiTengah > 1
    val adaBesar: Boolean get() = !besar.isNullOrBlank() && isiBesar > 1

    fun pilihan(): List<Tingkat> = buildList {
        if (adaBesar) add(Tingkat.BESAR)
        if (adaTengah) add(Tingkat.TENGAH)
        add(Tingkat.KECIL)
    }

    fun nama(t: Tingkat): String = when (t) {
        Tingkat.BESAR -> besar ?: kecil
        Tingkat.TENGAH -> tengah ?: kecil
        Tingkat.KECIL -> kecil
    }

    fun isi(t: Tingkat): Int = when (t) {
        Tingkat.BESAR -> isiBesar
        Tingkat.TENGAH -> isiTengah
        Tingkat.KECIL -> 1
    }

    fun keterangan(): String = when {
        adaBesar && adaTengah && isiBesar % isiTengah == 0 ->
            "1 $besar = ${isiBesar / isiTengah} $tengah = $isiBesar $kecil"
        adaBesar && adaTengah -> "1 $besar = $isiBesar $kecil, 1 $tengah = $isiTengah $kecil"
        adaBesar -> "1 $besar = $isiBesar $kecil"
        adaTengah -> "1 $tengah = $isiTengah $kecil"
        else -> "Dihitung per $kecil"
    }
}

object Konversi {
    const val BATAS = 1_000_000

    fun keKecil(jumlah: Int, t: Tingkat, k: Kemasan): Int {
        require(jumlah > 0) { "Jumlah harus lebih dari 0" }
        val isi = k.isi(t)
        require(isi >= 1) { "Isi per ${k.nama(t)} belum diatur di master obat" }
        val hasil = jumlah.toLong() * isi
        require(hasil <= BATAS) { "Jumlahnya terlalu besar. Periksa lagi angkanya" }
        return hasil.toInt()
    }

    fun uraikan(total: Int, k: Kemasan): String {
        if (total == 0) return "0 ${k.kecil}"
        if (total < 0) return "minus " + uraikan(-total, k)
        var sisa = total
        val bagian = mutableListOf<String>()
        if (k.adaBesar) {
            val n = sisa / k.isiBesar
            if (n > 0) { bagian += "$n ${k.besar}"; sisa -= n * k.isiBesar }
        }
        if (k.adaTengah) {
            val n = sisa / k.isiTengah
            if (n > 0) { bagian += "$n ${k.tengah}"; sisa -= n * k.isiTengah }
        }
        if (sisa > 0) bagian += "$sisa ${k.kecil}"
        return bagian.joinToString(" + ")
    }

    fun kalimat(jumlah: Int, t: Tingkat, k: Kemasan): String =
        if (t == Tingkat.KECIL) "$jumlah ${k.kecil}"
        else "$jumlah ${k.nama(t)} = ${jumlah.toLong() * k.isi(t)} ${k.kecil}"
}
