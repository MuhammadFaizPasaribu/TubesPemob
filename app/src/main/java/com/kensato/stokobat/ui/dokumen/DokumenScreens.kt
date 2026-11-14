@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.kensato.stokobat.ui.dokumen

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kensato.stokobat.data.DokumenRingkas
import com.kensato.stokobat.data.ItemDetail
import com.kensato.stokobat.data.kemasan
import com.kensato.stokobat.domain.Fefo
import com.kensato.stokobat.domain.Izin
import com.kensato.stokobat.domain.JenisDokumen
import com.kensato.stokobat.domain.Konversi
import com.kensato.stokobat.domain.Peran
import com.kensato.stokobat.domain.StatusDokumen
import com.kensato.stokobat.ui.*
import com.kensato.stokobat.ui.theme.*
import com.kensato.stokobat.util.Fmt
import com.kensato.stokobat.util.Pesan
import com.kensato.stokobat.util.Sesi
import com.kensato.stokobat.util.VmDasar
import com.kensato.stokobat.util.Waktu
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn

class DokumenVm : VmDasar() {
    val menunggu = repo.dokumenMenunggu().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val semua = repo.semuaDokumen().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun dokumen(id: Long): Flow<DokumenRingkas?> = repo.dokumen(id)
    fun item(id: Long): Flow<List<ItemDetail>> = repo.itemDokumen(id)

    var memproses by mutableStateOf(false)
        private set

    fun setujui(id: Long) = proses { repo.setujui(id, Sesi.aktif) }
    fun tolak(id: Long, alasan: String) = proses { repo.tolak(id, alasan, Sesi.aktif) }
    fun batalkan(id: Long) = proses { repo.batalkan(id, Sesi.aktif) }
    fun arsipkan(ids: List<Long>, arsip: Boolean) = proses { repo.arsipkan(ids, arsip, Sesi.aktif) }

    private fun proses(aksi: suspend () -> String) {
        if (memproses) return
        memproses = true
        jalankan(aksi, akhir = { memproses = false }) { Pesan.kirim(it) }
    }
}

@Composable
fun LayarVerifikasi(onKembali: (() -> Unit)?, onBuka: (Long) -> Unit, vm: DokumenVm = viewModel()) {
    val semua by vm.menunggu.collectAsStateWithLifecycle()
    val saya = Sesi.pengguna.collectAsStateWithLifecycle().value
    val peran = saya?.peran
    val kepala = peran == Peran.KEPALA
    val daftar = semua?.filter { Izin.bolehPutuskan(peran, it.dokumen.status) }
    LayarDasar(
        judul = if (kepala) "Persetujuan" else "Verifikasi",
        subjudul = daftar?.let { "${it.size} dokumen" },
        onKembali = onKembali,
    ) { p ->
        LazyColumn(Modifier.isiLayar(p), contentPadding = Jarak.isiLayar) {
            when {
                daftar == null -> item { BarisMemuat("Memuat…") }
                daftar.isEmpty() -> item { Kosong("Tidak ada dokumen.", Icons.Filled.TaskAlt) }
                else -> {
                    item { AwalDaftar() }
                    items(daftar, key = { it.dokumen.id }) { r ->
                        KartuDokumen(r, buatanSaya = r.dokumen.dibuatOleh == saya?.id) { onBuka(r.dokumen.id) }
                    }
                }
            }
        }
    }
}

enum class SaringStatus(val label: String, val status: Set<String>?, val rinci: Boolean = false) {
    SEMUA("Semua", null),
    MENUNGGU("Menunggu", StatusDokumen.BELUM_FINAL),
    DI_APOTEKER("Di apoteker", setOf(StatusDokumen.MENUNGGU), rinci = true),
    DI_KEPALA("Di kepala", setOf(StatusDokumen.DITERUSKAN), rinci = true),
    FINAL("Disetujui", setOf(StatusDokumen.FINAL)),
    DITOLAK("Ditolak", setOf(StatusDokumen.DITOLAK)),
    DIBATALKAN("Dibatalkan", setOf(StatusDokumen.DIBATALKAN));

    companion object {
        fun dari(nama: String?): SaringStatus = entries.firstOrNull { it.name == nama } ?: SEMUA
    }
}

@Composable
fun LayarRiwayat(onKembali: (() -> Unit)?, onBuka: (Long) -> Unit, saringAwal: String? = null, vm: DokumenVm = viewModel()) {
    val daftar by vm.semua.collectAsStateWithLifecycle()
    val saya = Sesi.pengguna.collectAsStateWithLifecycle().value
    val lihatSemua = Izin.lihatSemuaDokumen(saya?.peran)
    var saring by rememberSaveable(saringAwal) { mutableStateOf(SaringStatus.dari(saringAwal)) }
    var lihatArsip by rememberSaveable { mutableStateOf(false) }
    var cari by rememberSaveable { mutableStateOf("") }
    var tanyaArsip by remember { mutableStateOf(false) }
    val pilihan = SaringStatus.entries.filter { lihatSemua || !it.rinci }
    val milikSaya = daftar.orEmpty().filter { r -> lihatSemua || r.dokumen.dibuatOleh == saya?.id }
    val jumlahArsip = if (lihatSemua) 0 else milikSaya.count { it.dokumen.diarsipkan }
    val kunci = cari.trim().lowercase()
    val tersaring = milikSaya.filter { r ->
        val sesuaiTempat = when {
            lihatSemua -> saring.status?.contains(r.dokumen.status) ?: true
            lihatArsip -> r.dokumen.diarsipkan
            else -> !r.dokumen.diarsipkan && (saring.status?.contains(r.dokumen.status) ?: true)
        }
        sesuaiTempat && (kunci.isEmpty() || teksCari(r).contains(kunci))
    }
    val bisaDiarsip = if (lihatSemua || lihatArsip) emptyList() else tersaring.filter { it.dokumen.status == StatusDokumen.FINAL }
    LayarDasar(
        judul = if (lihatSemua) "Semua dokumen" else "Dokumen saya",
        onKembali = onKembali,
    ) { p ->
        LazyColumn(Modifier.isiLayar(p), contentPadding = Jarak.isiLayar) {
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pilihan.forEach { s ->
                        ChipPilih(s.label, saring == s && !lihatArsip) { saring = s; lihatArsip = false }
                    }
                    if (!lihatSemua) ChipPilih("Arsip ($jumlahArsip)", lihatArsip) { lihatArsip = true }
                }
            }
            item {
                Isian(
                    "Cari nomor dokumen, faktur, PBF, atau ruangan", cari, { cari = it },
                    ikon = Icons.Filled.Search, modifier = Modifier.padding(top = Jarak.kecil),
                )
            }
            if (saring == SaringStatus.FINAL && bisaDiarsip.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(Jarak.kecil))
                    TombolKedua(
                        "Arsipkan semua yang disetujui (${bisaDiarsip.size})", { tanyaArsip = true },
                        enabled = !vm.memproses, ikon = Icons.Filled.Archive,
                    )
                }
            }
            item {
                Text(
                    "${tersaring.size} dokumen", style = Angka.isi, color = Tinta,
                    modifier = Modifier.padding(top = Jarak.sedang, bottom = Jarak.kecil),
                )
            }
            when {
                daftar == null -> item { BarisMemuat("Memuat…") }
                tersaring.isEmpty() -> item {
                    Kosong(if (lihatArsip && kunci.isEmpty()) "Arsip masih kosong." else "Tidak ada dokumen untuk saringan ini.", Icons.Filled.History)
                }
                else -> {
                    item { AwalDaftar() }
                    items(tersaring, key = { it.dokumen.id }) { r ->
                        KartuDokumen(r, buatanSaya = r.dokumen.dibuatOleh == saya?.id, sederhana = !lihatSemua) { onBuka(r.dokumen.id) }
                    }
                }
            }
        }
    }

    if (tanyaArsip) {
        DialogKonfirmasi(
            judul = "Arsipkan ${bisaDiarsip.size} dokumen?",
            isi = "Dokumen yang sudah disetujui dipindah ke Arsip. Isinya tidak berubah dan bisa dikeluarkan lagi kapan saja.",
            teksYa = "Arsipkan",
            onYa = { tanyaArsip = false; vm.arsipkan(bisaDiarsip.map { it.dokumen.id }, true) },
            onBatal = { tanyaArsip = false },
        )
    }
}

private fun teksCari(r: DokumenRingkas): String = listOfNotNull(
    r.dokumen.noDokumen, JenisDokumen.label(r.dokumen.jenis), r.dokumen.noFaktur, r.dokumen.noBeritaAcara,
    r.namaPbf, r.namaRuangan, Fmt.tanggal(r.dokumen.tanggal),
).joinToString(" ").lowercase()

private fun tujuan(r: DokumenRingkas): String = when (r.dokumen.jenis) {
    JenisDokumen.TERIMA -> "Dari ${r.namaPbf ?: "-"}" + (r.dokumen.noFaktur?.let { ", faktur $it" } ?: "")
    JenisDokumen.RETUR -> "Retur ke ${r.namaPbf ?: "-"}"
    JenisDokumen.DISTRIBUSI -> "Ke ${r.namaRuangan ?: "-"}"
    JenisDokumen.PEMUSNAHAN -> "Berita acara ${r.dokumen.noBeritaAcara ?: "-"}"
    else -> "Hitung fisik"
}

@Composable
fun KartuDokumen(r: DokumenRingkas, buatanSaya: Boolean, sederhana: Boolean = false, onClick: () -> Unit) {
    val d = r.dokumen
    val g = gayaDokumen(d.status, sederhana)
    val perhatian = d.perluPerhatian && d.status in StatusDokumen.BELUM_FINAL && !sederhana
    BarisDaftar(onClick = onClick, penanda = if (perhatian) Waspada else null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(ikonJenis(d.jenis), contentDescription = null, tint = Tinta, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(JenisDokumen.label(d.jenis), style = MaterialTheme.typography.titleMedium, color = Tinta)
                Text(d.noDokumen, style = Angka.kecil, color = TintaRedup)
            }
        }
        Text(tujuan(r), style = MaterialTheme.typography.bodyLarge, color = Tinta)
        ChipStatus(g)
        Text(
            "${r.jumlahItem} baris obat, dibuat ${Fmt.tanggalJam(d.waktuDibuat)} oleh ${if (buatanSaya) "Anda" else r.namaPembuat}",
            style = MaterialTheme.typography.bodyMedium, color = TintaRedup,
        )
        if (perhatian) LabelKecil("Perlu diperiksa teliti", Waspada, Icons.Filled.Warning)
    }
}

@Composable
fun LayarDokumen(dokumenId: Long, onKembali: () -> Unit, vm: DokumenVm = viewModel()) {
    val ringkas by remember(dokumenId) { vm.dokumen(dokumenId) }.collectAsStateWithLifecycle(null)
    val item by remember(dokumenId) { vm.item(dokumenId) }.collectAsStateWithLifecycle(emptyList())
    val saya = Sesi.pengguna.collectAsStateWithLifecycle().value
    var sudahPeriksa by rememberSaveable { mutableStateOf(false) }
    var tanya by remember { mutableStateOf<String?>(null) }
    var alasanTolak by rememberSaveable { mutableStateOf("") }
    val r = ringkas

    val status = r?.dokumen?.status
    val belumFinal = status != null && status in StatusDokumen.BELUM_FINAL
    val pembuat = r != null && saya != null && r.dokumen.dibuatOleh == saya.id
    val sederhana = !Izin.lihatSemuaDokumen(saya?.peran)
    val bisaPutuskan = belumFinal && saya != null && Izin.bolehPutuskan(saya.peran, status!!) && !pembuat
    val tahapApoteker = status == StatusDokumen.MENUNGGU
    val bisaArsip = pembuat && status == StatusDokumen.FINAL && Izin.catatTransaksi(saya?.peran)
    val teksTunggu = when {
        sederhana -> "Menunggu persetujuan."
        tahapApoteker -> "Menunggu pemeriksaan apoteker."
        else -> "Sudah lolos apoteker, menunggu persetujuan kepala instalasi."
    }

    LayarDasar(
        judul = r?.let { JenisDokumen.label(it.dokumen.jenis) } ?: "Dokumen",
        subjudul = r?.dokumen?.noDokumen,
        onKembali = onKembali,
        bawah = if (belumFinal && saya != null) {
            {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    when {
                        bisaPutuskan -> {
                            BarisCentang("Saya sudah memeriksa obat dan dokumen ini", sudahPeriksa, { sudahPeriksa = it })
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                TombolKedua("Tolak", { tanya = "tolak" }, Modifier.weight(1f), enabled = !vm.memproses, ikon = Icons.Filled.Close, warna = Bahaya)
                                TombolUtama(
                                    if (tahapApoteker) "Teruskan" else "Setujui", { tanya = "setujui" }, Modifier.weight(1.4f),
                                    enabled = sudahPeriksa && !vm.memproses,
                                    ikon = if (tahapApoteker) Icons.AutoMirrored.Filled.Send else Icons.Filled.Check,
                                )
                            }
                        }
                        pembuat -> {
                            Text(teksTunggu, style = MaterialTheme.typography.bodyMedium, color = TintaRedup)
                            TombolKedua("Batalkan dokumen ini", { tanya = "batal" }, enabled = !vm.memproses, ikon = Icons.Filled.Block, warna = Bahaya)
                        }
                        else -> Text(teksTunggu, style = MaterialTheme.typography.bodyLarge, color = TintaRedup)
                    }
                }
            }
        } else if (bisaArsip && r != null) {
            {
                if (r.dokumen.diarsipkan) {
                    TombolKedua("Keluarkan dari arsip", { vm.arsipkan(listOf(r.dokumen.id), false) }, enabled = !vm.memproses, ikon = Icons.Filled.Unarchive)
                } else {
                    TombolKedua("Arsipkan dokumen ini", { vm.arsipkan(listOf(r.dokumen.id), true) }, enabled = !vm.memproses, ikon = Icons.Filled.Archive)
                }
            }
        } else {
            null
        },
    ) { p ->
        if (r == null) {
            Box(Modifier.isiLayar(p)) { BarisMemuat("Memuat…") }
        } else {
            LazyColumn(Modifier.isiLayar(p), contentPadding = Jarak.isiLayar, verticalArrangement = Arrangement.spacedBy(Jarak.sedang)) {
                item { KartuKepala(r, sederhana) }
                if (r.dokumen.perluPerhatian && belumFinal && !sederhana) {
                    item {
                        KotakPesan(
                            "Ada obat high alert, psikotropika, ED pendek, atau selisih opname.",
                            Nada.PERINGATAN,
                        )
                    }
                }
                item { JudulBagian("${item.size} baris obat") }
                items(item, key = { it.item.id }) { i -> KartuItem(r.dokumen.jenis, i) }
            }
        }
    }

    val d = r?.dokumen
    if (d != null) {
        when (tanya) {
            "setujui" -> if (d.status == StatusDokumen.MENUNGGU) {
                DialogKonfirmasi(
                    judul = "Teruskan ${d.noDokumen}?",
                    isi = null,
                    teksYa = "Teruskan",
                    onYa = { tanya = null; vm.setujui(d.id) },
                    onBatal = { tanya = null },
                )
            } else {
                DialogKonfirmasi(
                    judul = "Setujui ${d.noDokumen}?",
                    isi = when {
                        d.jenis == JenisDokumen.TERIMA -> "Stok akan bertambah sesuai dokumen ini."
                        d.jenis == JenisDokumen.OPNAME -> "Stok akan disesuaikan dengan hasil hitung fisik."
                        else -> "Stok akan berkurang sesuai dokumen ini."
                    },
                    teksYa = "Setujui",
                    onYa = { tanya = null; vm.setujui(d.id) },
                    onBatal = { tanya = null },
                )
            }
            "tolak" -> DialogKonfirmasi(
                judul = "Tolak ${d.noDokumen}?",
                isi = null,
                teksYa = "Tolak",
                warnaYa = Bahaya,
                onYa = { if (alasanTolak.isNotBlank()) { tanya = null; vm.tolak(d.id, alasanTolak) } else Pesan.kirim("Alasan penolakan wajib diisi") },
                onBatal = { tanya = null },
                tambahan = { Isian("Alasan penolakan", alasanTolak, { alasanTolak = it }, satuBaris = false) },
            )
            "batal" -> DialogKonfirmasi(
                judul = "Batalkan ${d.noDokumen}?",
                isi = null,
                teksYa = "Ya, batalkan",
                warnaYa = Bahaya,
                onYa = { tanya = null; vm.batalkan(d.id) },
                onBatal = { tanya = null },
            )
        }
    }
}

@Composable
private fun KartuKepala(r: DokumenRingkas, sederhana: Boolean) {
    val d = r.dokumen
    Kartu {
        ChipStatus(gayaDokumen(d.status, sederhana))
        BarisInfo("Nomor dokumen", d.noDokumen, tebal = true)
        BarisInfo("Tanggal", Fmt.tanggalPanjang(d.tanggal))
        when (d.jenis) {
            JenisDokumen.TERIMA -> {
                BarisInfo("Dari PBF", r.namaPbf ?: "-")
                BarisInfo("Nomor faktur", d.noFaktur ?: "-")
                d.noSuratPesanan?.let { BarisInfo("Nomor surat pesanan", it) }
            }
            JenisDokumen.DISTRIBUSI -> BarisInfo("Ruangan tujuan", r.namaRuangan ?: "-")
            JenisDokumen.RETUR -> BarisInfo("PBF tujuan retur", r.namaPbf ?: "-")
            JenisDokumen.PEMUSNAHAN -> BarisInfo("Nomor berita acara", d.noBeritaAcara ?: "-")
        }
        if (d.keterangan.isNotBlank()) {
            BarisInfo(if (d.jenis == JenisDokumen.RETUR || d.jenis == JenisDokumen.PEMUSNAHAN) "Alasan" else "Catatan", d.keterangan)
        }
        BarisInfo("Dibuat oleh", "${r.namaPembuat}, ${Fmt.tanggalJam(d.waktuDibuat)}")
        if (!sederhana) {
            if (r.namaPemeriksa != null && d.waktuPeriksa != null) {
                BarisInfo("Diperiksa apoteker", "${r.namaPemeriksa}, ${Fmt.tanggalJam(d.waktuPeriksa)}")
            }
            if (r.namaVerifikator != null && d.waktuVerifikasi != null) {
                BarisInfo(
                    if (d.status == StatusDokumen.DITOLAK) "Ditolak oleh" else "Disetujui kepala",
                    "${r.namaVerifikator}, ${Fmt.tanggalJam(d.waktuVerifikasi)}",
                )
            }
        } else if (d.waktuVerifikasi != null && d.status != StatusDokumen.DIBATALKAN) {
            BarisInfo(if (d.status == StatusDokumen.DITOLAK) "Ditolak" else "Disetujui", Fmt.tanggalJam(d.waktuVerifikasi))
        }
        d.alasanTolak?.let { KotakPesan(it, Nada.BAHAYA, judul = "Alasan penolakan") }
    }
}

@Composable
private fun KartuItem(jenis: String, i: ItemDetail) {
    val k = i.kemasan
    val x = i.item
    val hariIni = Waktu.hariIni()
    Kartu {
        NamaObat(i.namaTallMan ?: i.namaObat, i.kekuatan, null, i.lasa, i.highAlert, i.golongan)
        Text("Batch ${x.noBatch}  ED ${Fmt.tanggal(x.ed)}", style = Angka.isi, color = Tinta)
        if (Fefo.kedaluwarsa(x.ed, hariIni)) LabelKecil("Kedaluwarsa", Bahaya, Icons.Filled.EventBusy)
        when (jenis) {
            JenisDokumen.OPNAME -> {
                val sistem = x.stokSistem ?: 0
                val selisih = x.jumlah - sistem
                Row {
                    KolomAngka("Sistem", Fmt.angka(sistem), Modifier.weight(1f))
                    KolomAngka("Fisik", Fmt.angka(x.jumlah), Modifier.weight(1f))
                    KolomAngka(
                        "Selisih", if (selisih > 0) "+${Fmt.angka(selisih)}" else Fmt.angka(selisih), Modifier.weight(1f),
                        warna = if (selisih == 0) Tinta else Bahaya, besar = true,
                    )
                }
                if (x.catatan.isNotBlank()) Text("Alasan: ${x.catatan}", style = MaterialTheme.typography.bodyMedium)
            }
            JenisDokumen.TERIMA -> {
                Text(
                    if (x.satuanInput == i.satuanKecil) "${Fmt.angka(x.jumlah)} ${i.satuanKecil}"
                    else "${x.jumlahInput} ${x.satuanInput} = ${Fmt.angka(x.jumlah)} ${i.satuanKecil}",
                    style = MaterialTheme.typography.titleLarge, color = Aksen,
                )
                if (x.catatan.isNotBlank()) {
                    LabelKecil("ED kurang dari 2 tahun", Waspada, Icons.Filled.Warning)
                    Text("Alasan: ${x.catatan}", style = MaterialTheme.typography.bodyMedium)
                }
            }
            else -> {
                Text(Konversi.uraikan(x.jumlah, k), style = MaterialTheme.typography.titleLarge, color = Tinta)
                if (k.pilihan().size > 1) Text("= ${Fmt.angka(x.jumlah)} ${i.satuanKecil}", style = MaterialTheme.typography.bodyMedium, color = TintaRedup)
                if (x.catatan.isNotBlank()) Text(x.catatan, style = MaterialTheme.typography.bodyMedium, color = TintaRedup)
            }
        }
    }
}
