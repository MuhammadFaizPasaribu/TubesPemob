package com.kensato.stokobat.data

import androidx.room.withTransaction
import com.kensato.stokobat.domain.Golongan
import com.kensato.stokobat.domain.Gs1
import com.kensato.stokobat.domain.JenisDokumen
import com.kensato.stokobat.domain.Keamanan
import com.kensato.stokobat.domain.Konversi
import com.kensato.stokobat.domain.NomorDokumen
import com.kensato.stokobat.domain.Peran
import com.kensato.stokobat.domain.StatusDokumen
import com.kensato.stokobat.domain.StatusPermintaan
import com.kensato.stokobat.domain.Tingkat
import com.kensato.stokobat.util.Waktu
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

object DataAwal {
    suspend fun isi(db: AppDatabase) = db.withTransaction { PengisiData(db).jalankan() }
}

private class PengisiData(db: AppDatabase) {
    private val penggunaDao = db.pengguna()
    private val master = db.master()
    private val stok = db.stok()
    private val dokumenDao = db.dokumen()
    private val audit = db.audit()
    private val permintaanDao = db.permintaan()
    private val hari: LocalDate = LocalDate.now()

    private fun ed(selisihHari: Int): Long = hari.plusDays(selisihHari.toLong()).toEpochDay()

    private fun pukul(selisihHari: Int, jam: Int, menit: Int): Long =
        hari.plusDays(selisihHari.toLong()).atTime(jam, menit).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun tadi(menit: Int): Long = maxOf(pukul(0, 0, 1), Waktu.sekarang() - menit * 60_000L)

    private suspend fun pengguna(
        nama: String, username: String, jabatan: String, peran: String, password: String, ketua: Boolean = false,
    ): Pengguna {
        val salt = Keamanan.saltBaru()
        val p = Pengguna(
            nama = nama, username = username, jabatan = jabatan, peran = peran, ketua = ketua,
            sandiHash = Keamanan.hash(password, salt), salt = salt,
        )
        return p.copy(id = penggunaDao.tambah(p))
    }

    private var urutGtin = 0

    private suspend fun obat(o: Obat): Obat {
        urutGtin++
        val gtin = Gs1.normal(Gs1.denganCekDigit("2000001" + urutGtin.toString().padStart(5, '0')))
        val dengan = o.copy(kode = "OB" + urutGtin.toString().padStart(3, '0'), gtin = gtin)
        return dengan.copy(id = master.tambahObat(dengan))
    }

    private class Baris(
        val obat: Obat,
        val noBatch: String,
        val ed: Long,
        val jumlah: Int,
        val tingkat: Tingkat,
        val catatan: String = "",
        val stokSistem: Int? = null,
    )

    private fun keluar(obat: Obat, noBatch: String, ed: Long, jumlah: Int) =
        Baris(obat, noBatch, ed, jumlah, Tingkat.KECIL, "Permintaan " + Konversi.kalimat(jumlah, Tingkat.KECIL, obat.kemasan))

    private suspend fun dokumen(
        jenis: String,
        status: String,
        waktuBuat: Long,
        pembuat: Pengguna,
        pemeriksa: Pengguna?,
        penyetuju: Pengguna?,
        baris: List<Baris>,
        pbf: Pbf? = null,
        ruangan: Ruangan? = null,
        faktur: String? = null,
        sp: String? = null,
        ba: String? = null,
        keterangan: String = "",
        alasanTolak: String? = null,
    ) {
        val waktuPeriksa = waktuBuat + 30 * 60_000L
        val waktuVerif = waktuBuat + 60 * 60_000L
        val tanggal = Instant.ofEpochMilli(waktuBuat).atZone(ZoneId.systemDefault()).toLocalDate()
        val no = NomorDokumen.buat(jenis, tanggal, dokumenDao.hitungNomor(NomorDokumen.awalan(jenis, tanggal)) + 1)
        val sudahDiperiksa = status == StatusDokumen.FINAL || status == StatusDokumen.DITERUSKAN
        val pemutus = when (status) {
            StatusDokumen.FINAL -> penyetuju
            StatusDokumen.DITOLAK -> pemeriksa
            else -> null
        }
        val perhatian = baris.any { it.obat.perluPerhatian } || when (jenis) {
            JenisDokumen.TERIMA -> baris.any { it.catatan.isNotEmpty() }
            JenisDokumen.OPNAME -> baris.any { it.jumlah != it.stokSistem }
            else -> false
        }
        val id = dokumenDao.tambah(
            Dokumen(
                noDokumen = no, jenis = jenis, status = status, tanggal = tanggal.toEpochDay(),
                pbfId = pbf?.id, ruanganId = ruangan?.id, noFaktur = faktur, noSuratPesanan = sp, noBeritaAcara = ba,
                keterangan = keterangan, perluPerhatian = perhatian, dibuatOleh = pembuat.id, waktuDibuat = waktuBuat,
                diperiksaOleh = if (sudahDiperiksa) pemeriksa?.id else null,
                waktuPeriksa = if (sudahDiperiksa) waktuPeriksa else null,
                diverifikasiOleh = pemutus?.id,
                waktuVerifikasi = if (pemutus != null) waktuVerif else null, alasanTolak = alasanTolak,
            )
        )
        audit.catat(
            AuditLog(
                waktu = waktuBuat, penggunaId = pembuat.id, namaPengguna = pembuat.nama, aksi = "AJUKAN",
                detail = "$no ${JenisDokumen.label(jenis).lowercase()}, ${baris.size} baris",
            )
        )
        val sudahFinal = status == StatusDokumen.FINAL
        val items = baris.map { b ->
            val batchId = when {
                jenis == JenisDokumen.TERIMA && sudahFinal ->
                    stok.cariBatch(b.obat.id, b.noBatch)?.id
                        ?: stok.tambahBatch(Batch(obatId = b.obat.id, noBatch = b.noBatch, ed = b.ed))
                jenis == JenisDokumen.TERIMA -> null
                else -> stok.cariBatch(b.obat.id, b.noBatch)?.id ?: error("Batch contoh ${b.noBatch} belum ada")
            }
            DokumenItem(
                dokumenId = id, obatId = b.obat.id, batchId = batchId, noBatch = b.noBatch, ed = b.ed,
                jumlah = Konversi.keKecil(b.jumlah, b.tingkat, b.obat.kemasan),
                jumlahInput = b.jumlah, satuanInput = b.obat.kemasan.nama(b.tingkat),
                stokSistem = b.stokSistem, catatan = b.catatan,
            )
        }
        dokumenDao.tambahItem(items)
        if (sudahDiperiksa && pemeriksa != null) {
            audit.catat(
                AuditLog(
                    waktu = waktuPeriksa, penggunaId = pemeriksa.id, namaPengguna = pemeriksa.nama,
                    aksi = "TERUSKAN", detail = "$no lolos pemeriksaan, diteruskan ke kepala instalasi",
                )
            )
        }
        if (status == StatusDokumen.DITOLAK && pemeriksa != null) {
            audit.catat(
                AuditLog(
                    waktu = waktuVerif, penggunaId = pemeriksa.id, namaPengguna = pemeriksa.nama,
                    aksi = "TOLAK", detail = "$no ditolak: ${alasanTolak.orEmpty()}",
                )
            )
        }
        val verifikator = penyetuju
        if (!sudahFinal || verifikator == null) return
        val sumberTujuan = when (jenis) {
            JenisDokumen.TERIMA -> "Dari ${pbf?.nama}"
            JenisDokumen.DISTRIBUSI -> "Ke ${ruangan?.nama}"
            JenisDokumen.RETUR -> "Retur ke ${pbf?.nama}"
            JenisDokumen.PEMUSNAHAN -> "Dimusnahkan, BA $ba"
            else -> "Stok opname"
        }
        stok.catatMutasi(
            items.map { i ->
                val qty = when (jenis) {
                    JenisDokumen.TERIMA -> i.jumlah
                    JenisDokumen.OPNAME -> i.jumlah - (i.stokSistem ?: 0)
                    else -> -i.jumlah
                }
                MutasiStok(
                    dokumenId = id, noDokumen = no, jenis = jenis, obatId = i.obatId,
                    batchId = i.batchId ?: error("Batch contoh belum ada"), qty = qty,
                    waktu = waktuVerif, tanggal = Waktu.epochDay(waktuVerif),
                    sumberTujuan = sumberTujuan, petugas = "${pembuat.nama} / ${verifikator.nama}",
                )
            }
        )
        audit.catat(
            AuditLog(
                waktu = waktuVerif, penggunaId = verifikator.id, namaPengguna = verifikator.nama,
                aksi = "SETUJUI", detail = "$no disetujui, ${items.size} baris kartu stok",
            )
        )
    }

    suspend fun jalankan() {
        val kensato = pengguna(
            "Kensato Reza Syaputra", "kensato", "Kepala Instalasi Farmasi (Apoteker Penanggung Jawab)", Peran.KEPALA, "kepala123",
            ketua = true,
        )
        val roofi = pengguna("Roofi Binje Wandi", "roofi", "Apoteker", Peran.APOTEKER, "apoteker123")
        val paij = pengguna("Paij Imo", "paij", "Tenaga Teknis Kefarmasian", Peran.PETUGAS, "petugas123")

        fun pbf(nama: String) = Pbf(nama = nama, alamat = "Jl. Industri Farmasi No. 12")
        val sehat = pbf("PT Sehat Sentosa Farma").let { it.copy(id = master.tambahPbf(it)) }
        val mitra = pbf("PT Mitra Medika Utama").let { it.copy(id = master.tambahPbf(it)) }
        val nusantara = pbf("PT Nusantara Farma Distribusi").let { it.copy(id = master.tambahPbf(it)) }
        val ruang = listOf("Depo Farmasi Rawat Jalan", "Depo Farmasi Rawat Inap", "IGD", "Kamar Operasi", "ICU")
            .map { Ruangan(nama = it).let { r -> r.copy(id = master.tambahRuangan(r)) } }
        val (depoJalan, depoInap, igd, _, icu) = ruang

        val pct = obat(Obat(kode = "", nama = "Paracetamol", bentuk = "Tablet", kekuatan = "500 mg", golongan = Golongan.BEBAS,
            satuanKecil = "tablet", satuanTengah = "strip", isiTengah = 10, satuanBesar = "dus", isiBesar = 100, stokMin = 500, stokMaks = 4000))
        val amx = obat(Obat(kode = "", nama = "Amoxicillin", bentuk = "Kapsul", kekuatan = "500 mg",
            satuanKecil = "kapsul", satuanTengah = "strip", isiTengah = 10, satuanBesar = "dus", isiBesar = 100, stokMin = 300, stokMaks = 2500))
        val aml5 = obat(Obat(kode = "", nama = "Amlodipine", bentuk = "Tablet", kekuatan = "5 mg", lasa = true,
            satuanKecil = "tablet", satuanTengah = "strip", isiTengah = 10, satuanBesar = "dus", isiBesar = 30, stokMin = 200, stokMaks = 1500))
        val aml10 = obat(Obat(kode = "", nama = "Amlodipine", bentuk = "Tablet", kekuatan = "10 mg", lasa = true,
            satuanKecil = "tablet", satuanTengah = "strip", isiTengah = 10, satuanBesar = "dus", isiBesar = 30, stokMin = 100, stokMaks = 1000))
        val ome = obat(Obat(kode = "", nama = "Omeprazole", bentuk = "Kapsul", kekuatan = "20 mg",
            satuanKecil = "kapsul", satuanTengah = "strip", isiTengah = 10, satuanBesar = "dus", isiBesar = 30, stokMin = 200, stokMaks = 1500))
        val cap = obat(Obat(kode = "", nama = "Captopril", bentuk = "Tablet", kekuatan = "25 mg",
            satuanKecil = "tablet", satuanTengah = "strip", isiTengah = 10, satuanBesar = "dus", isiBesar = 100, stokMin = 300, stokMaks = 2000))
        val met = obat(Obat(kode = "", nama = "Metformin", bentuk = "Tablet", kekuatan = "500 mg",
            satuanKecil = "tablet", satuanTengah = "strip", isiTengah = 10, satuanBesar = "dus", isiBesar = 100, stokMin = 500, stokMaks = 3000))
        val glm = obat(Obat(kode = "", nama = "Glimepiride", bentuk = "Tablet", kekuatan = "2 mg",
            satuanKecil = "tablet", satuanTengah = "strip", isiTengah = 10, satuanBesar = "dus", isiBesar = 50, stokMin = 100, stokMaks = 600))
        val ctz = obat(Obat(kode = "", nama = "Cetirizine", bentuk = "Tablet", kekuatan = "10 mg",
            satuanKecil = "tablet", satuanTengah = "strip", isiTengah = 10, satuanBesar = "dus", isiBesar = 100, stokMin = 100, stokMaks = 1000))
        val amb = obat(Obat(kode = "", nama = "Ambroxol", bentuk = "Sirup 60 mL", kekuatan = "15 mg/5 mL", golongan = Golongan.BEBAS_TERBATAS,
            satuanKecil = "botol", satuanBesar = "karton", isiBesar = 40, stokMin = 40, stokMaks = 200))
        val rl = obat(Obat(kode = "", nama = "Ringer Laktat", bentuk = "Cairan infus", kekuatan = "500 mL",
            satuanKecil = "botol", satuanBesar = "karton", isiBesar = 20, stokMin = 100, stokMaks = 600))
        val ctx = obat(Obat(kode = "", nama = "Ceftriaxone", namaTallMan = "cefTRIAXone", bentuk = "Serbuk injeksi", kekuatan = "1 g", lasa = true,
            satuanKecil = "vial", satuanBesar = "dus", isiBesar = 10, stokMin = 50, stokMaks = 300))
        val cfx = obat(Obat(kode = "", nama = "Cefotaxime", namaTallMan = "cefoTAXime", bentuk = "Serbuk injeksi", kekuatan = "1 g", lasa = true,
            satuanKecil = "vial", satuanBesar = "dus", isiBesar = 10, stokMin = 30, stokMaks = 200))
        val ins = obat(Obat(kode = "", nama = "Insulin Glargine", bentuk = "Injeksi pen 3 mL", kekuatan = "100 unit/mL", highAlert = true,
            satuanKecil = "pen", satuanBesar = "dus", isiBesar = 5, stokMin = 10, stokMaks = 60, suhuSimpan = "Lemari es 2–8°C, jangan dibekukan"))
        val kcl = obat(Obat(kode = "", nama = "Kalium Klorida (KCl)", bentuk = "Injeksi pekat 25 mL", kekuatan = "7,46%", highAlert = true,
            satuanKecil = "flakon", satuanBesar = "dus", isiBesar = 25, stokMin = 25, stokMaks = 150,
            suhuSimpan = "Suhu ruang. Simpan terpisah, beri label elektrolit pekat"))
        val dzp = obat(Obat(kode = "", nama = "Diazepam", bentuk = "Tablet", kekuatan = "5 mg", golongan = Golongan.PSIKOTROPIKA,
            satuanKecil = "tablet", satuanTengah = "strip", isiTengah = 10, satuanBesar = "dus", isiBesar = 100, stokMin = 50, stokMaks = 300,
            suhuSimpan = "Suhu ruang. Lemari khusus psikotropika, terkunci"))

        val edPct1 = ed(120); val edPct2 = ed(700); val edAmx = ed(720); val edAml5 = ed(700); val edAml10 = ed(720)
        val edOme1 = ed(80); val edOme2 = ed(710); val edCap1 = ed(-10); val edCap2 = ed(730); val edMet = ed(760)
        val edGlm = ed(700); val edAmb = ed(700); val edRl = ed(720); val edCtx = ed(740); val edCfx = ed(700)
        val edIns = ed(400); val edKcl = ed(800); val edDzp = ed(400)

        val terima = JenisDokumen.TERIMA
        val distribusi = JenisDokumen.DISTRIBUSI
        val selesai = StatusDokumen.FINAL

        dokumen(terima, selesai, pukul(-760, 9, 30), paij, roofi, kensato, pbf = sehat, faktur = "SSF/INV/0182", sp = "SP/IF/0153", baris = listOf(
            Baris(pct, "PCT2604", edPct1, 20, Tingkat.BESAR),
            Baris(ome, "OMP2603", edOme1, 20, Tingkat.BESAR),
            Baris(cap, "CAP2301", edCap1, 5, Tingkat.BESAR),
            Baris(dzp, "DZP2307", edDzp, 1, Tingkat.BESAR),
        ))
        dokumen(distribusi, selesai, pukul(-300, 10, 0), paij, roofi, kensato, ruangan = depoJalan, baris = listOf(
            keluar(pct, "PCT2604", edPct1, 1200),
            keluar(ome, "OMP2603", edOme1, 420),
            keluar(cap, "CAP2301", edCap1, 300),
        ))
        dokumen(terima, selesai, pukul(-45, 9, 0), paij, roofi, kensato, pbf = mitra, faktur = "MMU/INV/2741", sp = "SP/IF/0391", baris = listOf(
            Baris(pct, "PCT2610", edPct2, 20, Tingkat.BESAR),
            Baris(amx, "AMX2609", edAmx, 15, Tingkat.BESAR),
            Baris(aml5, "AML5A26", edAml5, 30, Tingkat.BESAR),
            Baris(aml10, "AML10B26", edAml10, 20, Tingkat.BESAR),
            Baris(ome, "OMP2609", edOme2, 30, Tingkat.BESAR),
            Baris(cap, "CAP2609", edCap2, 10, Tingkat.BESAR),
            Baris(met, "MET2610", edMet, 20, Tingkat.BESAR),
            Baris(glm, "GLM2606", edGlm, 4, Tingkat.BESAR),
            Baris(amb, "AMB2609", edAmb, 3, Tingkat.BESAR),
            Baris(rl, "RL2608", edRl, 15, Tingkat.BESAR),
            Baris(ctx, "CTX2609", edCtx, 20, Tingkat.BESAR),
            Baris(cfx, "CFX2607", edCfx, 5, Tingkat.BESAR),
            Baris(ins, "INS2605", edIns, 6, Tingkat.BESAR, catatan = "Masa simpan insulin dari pabrik memang pendek, untuk kebutuhan rutin"),
            Baris(kcl, "KCL2609", edKcl, 4, Tingkat.BESAR),
        ))
        dokumen(distribusi, selesai, pukul(-30, 10, 0), paij, roofi, kensato, ruangan = depoJalan, baris = listOf(
            keluar(pct, "PCT2604", edPct1, 500),
            keluar(aml5, "AML5A26", edAml5, 300),
            keluar(met, "MET2610", edMet, 600),
            keluar(glm, "GLM2606", edGlm, 60),
            keluar(ome, "OMP2603", edOme1, 100),
        ))
        dokumen(terima, StatusDokumen.DITOLAK, pukul(-20, 11, 0), paij, roofi, kensato, pbf = nusantara, faktur = "NFD/INV/5471",
            alasanTolak = "Nomor batch di faktur AML10C72, berbeda dengan fisik AML10C27. Minta PBF memperbaiki faktur",
            baris = listOf(Baris(aml10, "AML10C27", ed(800), 10, Tingkat.BESAR)))
        dokumen(distribusi, selesai, pukul(-14, 13, 0), paij, roofi, kensato, ruangan = depoInap, baris = listOf(
            keluar(rl, "RL2608", edRl, 100),
            keluar(ctx, "CTX2609", edCtx, 60),
            keluar(ins, "INS2605", edIns, 10),
            keluar(kcl, "KCL2609", edKcl, 20),
            keluar(pct, "PCT2604", edPct1, 200),
        ))
        dokumen(JenisDokumen.OPNAME, selesai, pukul(-7, 15, 0), paij, roofi, kensato, keterangan = "Stok opname rutin rak antibiotik",
            baris = listOf(
                Baris(amx, "AMX2609", edAmx, 1495, Tingkat.KECIL, stokSistem = 1500,
                    catatan = "Kurang 5 kapsul, sudah dihitung ulang dua kali bersama apoteker"),
            ))
        dokumen(distribusi, selesai, pukul(-3, 9, 0), paij, roofi, kensato, ruangan = igd, baris = listOf(
            keluar(rl, "RL2608", edRl, 40),
            keluar(ctx, "CTX2609", edCtx, 20),
            keluar(glm, "GLM2606", edGlm, 50),
            keluar(amb, "AMB2609", edAmb, 20),
        ))

        dokumen(terima, StatusDokumen.MENUNGGU, tadi(50), paij, null, null, pbf = nusantara, faktur = "NFD/INV/5520", sp = "SP/IF/0412",
            keterangan = "Barang datang lengkap, kemasan baik", baris = listOf(
                Baris(amx, "AMX2611", ed(300), 5, Tingkat.BESAR, catatan = "Kebutuhan naik, PBF hanya punya batch ini"),
                Baris(glm, "GLM2611", ed(720), 2, Tingkat.BESAR),
            ))
        dokumen(distribusi, StatusDokumen.MENUNGGU, tadi(20), paij, null, null, ruangan = icu, baris = listOf(
            keluar(ctx, "CTX2609", edCtx, 10),
            keluar(kcl, "KCL2609", edKcl, 10),
        ))
        dokumen(JenisDokumen.PEMUSNAHAN, StatusDokumen.DITERUSKAN, tadi(90), paij, roofi, null, ba = "BA/IF/2026/012",
            keterangan = "Kedaluwarsa", baris = listOf(Baris(cap, "CAP2301", edCap1, 200, Tingkat.KECIL)))
        val waktuMinta = tadi(120)
        permintaanDao.tambah(
            Permintaan(
                obatId = ctz.id, jumlah = Konversi.keKecil(5, Tingkat.BESAR, ctz.kemasan), alasan = "Stok habis",
                catatan = "Banyak dipakai poli THT dan kulit", status = StatusPermintaan.TERBUKA,
                dibuatOleh = kensato.id, waktuDibuat = waktuMinta,
            )
        )
        audit.catat(
            AuditLog(
                waktu = waktuMinta, penggunaId = kensato.id, namaPengguna = kensato.nama, aksi = "MINTA_OBAT",
                detail = "Meminta Cetirizine 10 mg 5 dus: Stok habis",
            )
        )
    }
}
