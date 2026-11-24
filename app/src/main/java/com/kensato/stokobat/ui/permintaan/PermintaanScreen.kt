@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.kensato.stokobat.ui.permintaan

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.MoveToInbox
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kensato.stokobat.data.Obat
import com.kensato.stokobat.data.PermintaanRingkas
import com.kensato.stokobat.data.kemasan
import com.kensato.stokobat.data.namaLengkap
import com.kensato.stokobat.data.namaTampil
import com.kensato.stokobat.domain.AlasanPermintaan
import com.kensato.stokobat.domain.Izin
import com.kensato.stokobat.domain.Konversi
import com.kensato.stokobat.domain.StatusPermintaan
import com.kensato.stokobat.domain.Tingkat
import com.kensato.stokobat.ui.*
import com.kensato.stokobat.ui.theme.*
import com.kensato.stokobat.util.Fmt
import com.kensato.stokobat.util.Pesan
import com.kensato.stokobat.util.Sesi
import com.kensato.stokobat.util.VmDasar
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class PermintaanVm : VmDasar() {
    val daftar = repo.semuaPermintaan().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val obat = repo.obatAktif().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val kondisi = repo.ringkasanStok().map { daftar ->
        daftar.associate { s ->
            s.stok.obat.id to when {
                s.kosong -> "Stok habis"
                s.adaKedaluwarsa -> "Ada yang kedaluwarsa"
                s.menipis -> "Di bawah minimum"
                s.edMerah -> "ED < 3 bulan"
                else -> null
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    var memproses by mutableStateOf(false)
        private set

    fun minta(o: Obat, jumlah: Int, tingkat: Tingkat, alasan: String, catatan: String, selesai: () -> Unit) {
        if (memproses) return
        memproses = true
        jalankan({ repo.mintaObat(o, jumlah, tingkat, alasan, catatan, Sesi.aktif) }, akhir = { memproses = false }) {
            Pesan.kirim(it); selesai()
        }
    }

    fun batalkan(id: Long) {
        if (memproses) return
        memproses = true
        jalankan({ repo.batalkanPermintaan(id, Sesi.aktif) }, akhir = { memproses = false }) { Pesan.kirim(it) }
    }
}

@Composable
fun LayarPermintaan(onKembali: () -> Unit, onTerima: (Long) -> Unit, vm: PermintaanVm = viewModel()) {
    val daftar by vm.daftar.collectAsStateWithLifecycle()
    val semuaObat by vm.obat.collectAsStateWithLifecycle()
    val kondisi by vm.kondisi.collectAsStateWithLifecycle()
    val saya = Sesi.pengguna.collectAsStateWithLifecycle().value
    val bolehMinta = Izin.mintaObat(saya?.peran)
    val petugas = Izin.catatTransaksi(saya?.peran)
    var pilihObat by remember { mutableStateOf(false) }
    var form by remember { mutableStateOf<Obat?>(null) }
    var batal by remember { mutableStateOf<PermintaanRingkas?>(null) }

    LayarDasar(judul = "Permintaan obat", onKembali = onKembali) { p ->
        LazyColumn(Modifier.isiLayar(p), contentPadding = Jarak.isiLayar) {
            if (bolehMinta) {
                item {
                    TombolUtama("Buat permintaan baru", { pilihObat = true }, ikon = Icons.Filled.AddShoppingCart)
                    Spacer(Modifier.height(Jarak.sedang))
                }
            }
            val isi = daftar
            when {
                isi == null -> item { BarisMemuat("Memuat…") }
                isi.isEmpty() -> item { Kosong("Belum ada permintaan obat.", Icons.Filled.TaskAlt) }
                else -> {
                    val aktif = isi.filter { it.permintaan.status in StatusPermintaan.AKTIF }
                    val selesai = isi - aktif.toSet()
                    item { JudulBagian("Masih terbuka (${aktif.size})") }
                    if (aktif.isEmpty()) item { Kosong("Tidak ada permintaan terbuka.", Icons.Filled.TaskAlt) }
                    if (aktif.isNotEmpty()) item { AwalDaftar() }
                    items(aktif, key = { it.permintaan.id }) { r ->
                        val terbuka = r.permintaan.status == StatusPermintaan.TERBUKA
                        KartuPermintaan(r) {
                            if (petugas && terbuka) {
                                TombolUtama("Terima obat ini", { onTerima(r.permintaan.id) }, ikon = Icons.Filled.MoveToInbox)
                            }
                            if (bolehMinta && terbuka) {
                                TombolKedua("Batalkan permintaan", { batal = r }, enabled = !vm.memproses, warna = Bahaya)
                            }
                        }
                    }
                    if (selesai.isNotEmpty()) {
                        item { Spacer(Modifier.height(Jarak.bagian)); JudulBagian("Sudah selesai") }
                        item { AwalDaftar() }
                        items(selesai, key = { it.permintaan.id }) { r -> KartuPermintaan(r) }
                    }
                }
            }
        }
    }

    if (pilihObat) {
        DialogPilihObat(
            daftar = semuaObat,
            onPilih = { pilihObat = false; form = it },
            onTutup = { pilihObat = false },
            keterangan = { kondisi[it.id] },
        )
    }
    form?.let { o -> DialogMintaObat(o, vm, onTutup = { form = null }) }
    batal?.let { r ->
        DialogKonfirmasi(
            judul = "Batalkan permintaan?",
            isi = "${r.obat.namaLengkap}, ${Konversi.uraikan(r.permintaan.jumlah, r.obat.kemasan)}",
            teksYa = "Batalkan",
            warnaYa = Bahaya,
            onYa = { batal = null; vm.batalkan(r.permintaan.id) },
            onBatal = { batal = null },
        )
    }
}

@Composable
fun KartuPermintaan(r: PermintaanRingkas, onClick: (() -> Unit)? = null, aksi: (@Composable () -> Unit)? = null) {
    val p = r.permintaan
    BarisDaftar(onClick = onClick, penanda = if (p.status == StatusPermintaan.TERBUKA) Waspada else null) {
        NamaObat(r.obat.namaTampil, r.obat.kekuatan, null, r.obat.lasa, r.obat.highAlert, r.obat.golongan)
        Text("Diminta ${Konversi.uraikan(p.jumlah, r.obat.kemasan)}", style = MaterialTheme.typography.titleMedium, color = Tinta)
        Text(
            p.alasan + if (p.catatan.isNotBlank()) ". ${p.catatan}" else "",
            style = MaterialTheme.typography.bodyLarge, color = Tinta,
        )
        Text("Dari ${r.namaPembuat}, ${Fmt.tanggalJam(p.waktuDibuat)}", style = MaterialTheme.typography.bodyMedium, color = TintaRedup)
        ChipStatus(gayaPermintaan(p.status))
        p.keteranganStatus?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = TintaRedup) }
        aksi?.invoke()
    }
}

private fun gayaPermintaan(status: String): GayaStatus = when (status) {
    StatusPermintaan.TERBUKA -> GayaStatus("Belum diterima", Icons.Filled.HourglassEmpty, Waspada)
    StatusPermintaan.DIPROSES -> GayaStatus("Menunggu persetujuan", Icons.Filled.HourglassTop, Waspada)
    StatusPermintaan.SELESAI -> GayaStatus("Selesai", Icons.Filled.CheckCircle, Aksen)
    else -> GayaStatus("Dibatalkan", Icons.Filled.Block, TintaRedup)
}

@Composable
fun DialogMintaObat(o: Obat, vm: PermintaanVm, onTutup: () -> Unit) {
    val k = o.kemasan
    var jumlah by remember(o.id) { mutableStateOf("") }
    var tingkat by remember(o.id) { mutableStateOf(k.pilihan().first()) }
    var alasan by remember(o.id) { mutableStateOf(AlasanPermintaan.SEMUA.first()) }
    var catatan by remember(o.id) { mutableStateOf("") }

    DialogKonfirmasi(
        judul = "Minta ${o.namaLengkap}",
        isi = null,
        teksYa = if (vm.memproses) "Mengirim…" else "Kirim permintaan",
        onYa = { vm.minta(o, jumlah.toIntOrNull() ?: 0, tingkat, alasan, catatan, selesai = onTutup) },
        onBatal = onTutup,
        tambahan = {
            Column(
                Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                IsianJumlah(k, jumlah, { jumlah = it }, tingkat, { tingkat = it }, label = "Jumlah yang diminta")
                Text("Alasan", style = MaterialTheme.typography.titleSmall, color = Tinta)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AlasanPermintaan.SEMUA.forEach { a -> ChipPilih(a, alasan == a) { alasan = a } }
                }
                Isian("Catatan (jika ada)", catatan, { catatan = it }, satuBaris = false)
            }
        },
    )
}

@Composable
fun TombolMintaObat(o: Obat, vm: PermintaanVm = viewModel()) {
    var buka by remember { mutableStateOf(false) }
    TombolKedua("Minta petugas tambah stok", { buka = true }, ikon = Icons.Filled.AddShoppingCart)
    if (buka) DialogMintaObat(o, vm, onTutup = { buka = false })
}
