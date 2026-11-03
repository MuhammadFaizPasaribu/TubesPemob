@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.kensato.stokobat.ui.stok

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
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
import com.kensato.stokobat.data.BarisKartu
import com.kensato.stokobat.data.BatchSaldo
import com.kensato.stokobat.data.InfoStok
import com.kensato.stokobat.data.Obat
import com.kensato.stokobat.data.kemasan
import com.kensato.stokobat.data.namaTampil
import com.kensato.stokobat.domain.Fefo
import com.kensato.stokobat.domain.Golongan
import com.kensato.stokobat.domain.JenisDokumen
import com.kensato.stokobat.domain.KartuStok
import com.kensato.stokobat.domain.Konversi
import com.kensato.stokobat.ui.*
import com.kensato.stokobat.ui.permintaan.TombolMintaObat
import com.kensato.stokobat.ui.theme.*
import com.kensato.stokobat.util.Fmt
import com.kensato.stokobat.util.VmDasar
import com.kensato.stokobat.util.Waktu
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class StokVm : VmDasar() {
    val stok = repo.ringkasanStok().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun obat(id: Long): Flow<Obat?> = repo.obat(id)
    fun info(id: Long): Flow<InfoStok?> = repo.ringkasanStok().map { d -> d.firstOrNull { it.stok.obat.id == id } }
    fun batch(id: Long): Flow<List<BatchSaldo>> = repo.batchObat(id)
    fun kartu(id: Long): Flow<List<BarisKartu>> = repo.kartuStok(id)
}

@Composable
fun LayarStok(filterAwal: String?, onBukaObat: (Long) -> Unit, onOpname: (() -> Unit)?, vm: StokVm = viewModel()) {
    val stok by vm.stok.collectAsStateWithLifecycle()
    var cari by rememberSaveable { mutableStateOf("") }
    var saring by rememberSaveable { mutableStateOf(SaringObat(status = FilterStok.dari(filterAwal))) }
    var bukaSaring by remember { mutableStateOf(false) }
    val semua = stok.orEmpty()
    val dicari = semua.filter { s ->
        cari.isBlank() || s.stok.obat.nama.contains(cari.trim(), true) || s.stok.obat.kode.contains(cari.trim(), true)
    }
    val tersaring = saring.urutkan(dicari.filter { saring.cocok(it) })

    LayarDasar(
        tandaPeran = false,
        judul = "Stok obat",
        subjudul = "${semua.size} obat di ${com.kensato.stokobat.util.Info.GUDANG}",
        aksi = if (onOpname != null) {
            {
                TextButton(onClick = onOpname, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Filled.Checklist, contentDescription = null, tint = androidx.compose.ui.graphics.Color.White)
                    Spacer(Modifier.width(6.dp))
                    Text("Opname", color = androidx.compose.ui.graphics.Color.White, style = MaterialTheme.typography.labelLarge)
                }
            }
        } else {
            null
        },
    ) { p ->
        LazyColumn(Modifier.isiLayar(p), contentPadding = Jarak.isiLayar) {
            item { Isian("Cari nama atau kode obat", cari, { cari = it }, ikon = Icons.Filled.Search) }
            item {
                Box(Modifier.padding(top = Jarak.sedang, bottom = Jarak.kecil)) {
                    BarisSaring(saring, tersaring.size, onBuka = { bukaSaring = true }, onUbah = { saring = it })
                }
            }
            when {
                stok == null -> item { BarisMemuat("Memuat stok…") }
                tersaring.isEmpty() -> item { Kosong("Tidak ada obat yang cocok.", Icons.Filled.Inventory2) }
                else -> items(tersaring, key = { it.stok.obat.id }) { s -> KartuStokObat(s) { onBukaObat(s.stok.obat.id) } }
            }
        }
    }

    if (bukaSaring) {
        LembarSaring(
            awal = saring,
            bentukTersedia = semua.map { it.stok.obat.bentuk }.distinct().sorted(),
            denganStatus = true,
            jumlah = { d -> dicari.count { d.cocok(it) } },
            onTerapkan = { saring = it; bukaSaring = false },
            onTutup = { bukaSaring = false },
        )
    }
}

@Composable
private fun KartuStokObat(s: InfoStok, onClick: () -> Unit) {
    val o = s.stok.obat
    val penanda = when {
        s.kosong || s.adaKedaluwarsa || s.edMerah -> Bahaya
        s.menipis || s.edKuning -> Waspada
        else -> null
    }
    BarisDaftar(onClick = onClick, penanda = penanda) {
        Row(verticalAlignment = Alignment.Top) {
            Box(Modifier.weight(1f)) { NamaObat(o.namaTampil, o.kekuatan, o.bentuk, o.lasa, o.highAlert, o.golongan) }
            Spacer(Modifier.width(12.dp))
            KolomAngka("Sisa", Fmt.angka(s.bisaDipakai), warna = if (s.kosong) Bahaya else Tinta, besar = true)
        }
        Text(
            if (o.kemasan.pilihan().size > 1) "${o.satuanKecil}, atau ${Konversi.uraikan(s.bisaDipakai, o.kemasan)}" else o.satuanKecil,
            style = MaterialTheme.typography.bodyMedium, color = TintaRedup,
        )
        StatusStok(s)
    }
}

@Composable
private fun StatusStok(s: InfoStok) {
    val o = s.stok.obat
    FlowRowSederhana {
        if (s.kosong) LabelKecil("Stok habis", Bahaya, Icons.Filled.RemoveShoppingCart)
        if (s.menipis) LabelKecil("Di bawah minimum (${Fmt.angka(o.stokMin)})", Waspada, Icons.Filled.ArrowDownward)
        if (s.berlebih) LabelKecil("Di atas maksimum", Tinta, Icons.Filled.ArrowUpward)
        if (s.adaKedaluwarsa) LabelKecil("${Konversi.uraikan(s.stok.saldoKedaluwarsa, o.kemasan)} kedaluwarsa", Bahaya, Icons.Filled.EventBusy)
        if (s.edMerah || s.edKuning) {
            val ed = s.stok.edTerdekat ?: 0
            LabelKecil(
                "ED terdekat ${Fmt.tanggal(ed)}",
                if (s.edMerah) Bahaya else Waspada, Icons.Filled.Schedule,
            )
        }
        if (s.tidakBergerak) LabelKecil("Tidak keluar 3 bulan", Tinta, Icons.Filled.Bedtime)
        if (s.stok.dipesan > 0) LabelKecil("${Konversi.uraikan(s.stok.dipesan, o.kemasan)} menunggu persetujuan", Tinta, Icons.Filled.HourglassEmpty)
        if (!s.adaMasalah) LabelKecil("Aman", Aksen, Icons.Filled.CheckCircle)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlowRowSederhana(isi: @Composable () -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { isi() }
}

@Composable
fun LayarDetailObat(obatId: Long, onKembali: () -> Unit, onOpname: ((Long) -> Unit)?, bolehMinta: Boolean = false, vm: StokVm = viewModel()) {
    val obat by remember(obatId) { vm.obat(obatId) }.collectAsStateWithLifecycle(null)
    val info by remember(obatId) { vm.info(obatId) }.collectAsStateWithLifecycle(null)
    val batch by remember(obatId) { vm.batch(obatId) }.collectAsStateWithLifecycle(emptyList())
    val kartu by remember(obatId) { vm.kartu(obatId) }.collectAsStateWithLifecycle(emptyList())
    var tab by rememberSaveable { mutableStateOf(0) }
    val o = obat

    LayarDasar(judul = o?.let { "${it.namaTampil} ${it.kekuatan}" } ?: "Detail obat", subjudul = o?.kode, onKembali = onKembali) { p ->
        Column(Modifier.isiLayar(p)) {
            TabRow(selectedTabIndex = tab, containerColor = Permukaan) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Stok dan batch", style = MaterialTheme.typography.labelLarge) }, modifier = Modifier.heightIn(min = 56.dp))
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Kartu stok", style = MaterialTheme.typography.labelLarge) }, modifier = Modifier.heightIn(min = 56.dp))
            }
            when {
                o == null -> BarisMemuat("Memuat…")
                tab == 0 -> TabBatch(o, info, batch, onOpname = onOpname?.let { buka -> { buka(o.id) } }, bolehMinta = bolehMinta)
                else -> TabKartu(o, kartu, batch)
            }
        }
    }
}

@Composable
private fun TabBatch(o: Obat, info: InfoStok?, batch: List<BatchSaldo>, onOpname: (() -> Unit)?, bolehMinta: Boolean) {
    val hariIni = Waktu.hariIni()
    val adaStok = batch.filter { it.saldo > 0 }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = Jarak.isiLayar, verticalArrangement = Arrangement.spacedBy(Jarak.sedang)) {
        item {
            Kartu {
                NamaObat(o.namaTampil, o.kekuatan, o.bentuk, o.lasa, o.highAlert, o.golongan)
                if (info != null) {
                    Text("Bisa dipakai", style = MaterialTheme.typography.bodyMedium, color = TintaRedup)
                    Text(Konversi.uraikan(info.bisaDipakai, o.kemasan), style = MaterialTheme.typography.headlineSmall)
                    StatusStok(info)
                }
                BarisInfo("Kemasan", o.kemasan.keterangan())
                BarisInfo("Stok minimum / maksimum", "${Fmt.angka(o.stokMin)} / ${Fmt.angka(o.stokMaks)} ${o.satuanKecil}")
                BarisInfo("Cara simpan", o.suhuSimpan)
                BarisInfo("Golongan", Golongan.label(o.golongan))
                if (o.gtin != null) BarisInfo("GTIN (barcode)", o.gtin)
            }
        }
        item { JudulBagian("Batch di gudang (ED terdekat di atas)") }
        if (adaStok.isEmpty()) item { Kosong("Tidak ada stok.", Icons.Filled.Inventory2) }
        items(adaStok, key = { it.batch.id }) { b ->
            val lewat = Fefo.kedaluwarsa(b.batch.ed, hariIni)
            val sisa = b.batch.ed - hariIni
            Kartu(latar = if (lewat) BahayaLatar else Permukaan) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Batch", style = MaterialTheme.typography.bodyMedium, color = TintaRedup)
                        Text(b.batch.noBatch, style = Angka.isi, color = Tinta)
                    }
                    KolomAngka("Sisa", Fmt.angka(b.saldo), besar = true)
                }
                if (o.kemasan.pilihan().size > 1) {
                    Text("${o.satuanKecil}, atau ${Konversi.uraikan(b.saldo, o.kemasan)}", style = MaterialTheme.typography.bodyMedium, color = TintaRedup)
                }
                Text(
                    "ED ${Fmt.tanggal(b.batch.ed)} (${Fmt.sisaEd(b.batch.ed, hariIni)})",
                    style = Angka.kecil,
                    color = when {
                        lewat || sisa <= 90 -> Bahaya
                        sisa <= 180 -> Waspada
                        else -> Tinta
                    },
                )
                if (lewat) KotakPesan("Batch ini sudah kedaluwarsa.", Nada.BAHAYA)
                if (b.dipesan > 0) {
                    Text("${Konversi.uraikan(b.dipesan, o.kemasan)} sedang menunggu persetujuan keluar", style = MaterialTheme.typography.bodyMedium, color = TintaRedup)
                }
            }
        }
        if (onOpname != null) item { TombolKedua("Hitung fisik obat ini (stok opname)", onOpname, ikon = Icons.Filled.Checklist) }
        if (bolehMinta) item { TombolMintaObat(o) }
    }
}

@Composable
private fun TabKartu(o: Obat, kartu: List<BarisKartu>, batch: List<BatchSaldo>) {
    var batchId by rememberSaveable { mutableStateOf<Long?>(null) }
    val baris = remember(kartu, batchId) {
        val pilih = batchId
        if (pilih == null) {
            kartu
        } else {
            val f = kartu.filter { it.baris.mutasi.batchId == pilih }
            val sisa = KartuStok.sisaBerjalan(f.map { it.baris.mutasi.qty })
            f.mapIndexed { i, b -> b.copy(sisa = sisa[i]) }
        }.reversed()
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = Jarak.isiLayar) {
        item {
            Row(Modifier.padding(bottom = Jarak.sedang).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Jarak.kecil)) {
                ChipPilih("Semua batch", batchId == null) { batchId = null }
                batch.forEach { b -> ChipPilih(b.batch.noBatch, batchId == b.batch.id) { batchId = b.batch.id } }
            }
        }
        item {
            Text(
                "Satuan dalam ${o.satuanKecil}. Baris terbaru di atas. Kartu stok tidak bisa diubah atau dihapus.",
                style = MaterialTheme.typography.bodyMedium, color = TintaRedup,
                modifier = Modifier.padding(bottom = Jarak.kecil),
            )
        }
        if (baris.isEmpty()) item { Kosong("Belum ada mutasi.", Icons.Filled.History) }
        if (baris.isNotEmpty()) item { AwalDaftar() }
        items(baris, key = { it.baris.mutasi.id }) { k -> BarisKartuStok(k, o) }
    }
}

@Composable
private fun BarisKartuStok(k: BarisKartu, o: Obat) {
    val m = k.baris.mutasi
    val masuk = m.qty > 0
    BarisDaftar {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(ikonJenis(m.jenis), contentDescription = null, tint = if (masuk) Aksen else Tinta, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(JenisDokumen.label(m.jenis), style = MaterialTheme.typography.titleSmall, color = Tinta)
                Text(m.sumberTujuan, style = MaterialTheme.typography.bodyMedium, color = TintaRedup)
            }
        }
        Text("${Fmt.tanggalJam(m.waktu)}  ${m.noDokumen}", style = Angka.kecil, color = TintaRedup)
        Text("Batch ${k.baris.noBatch}  ED ${Fmt.tanggal(k.baris.ed)}", style = Angka.kecil, color = Tinta)
        Row {
            KolomAngka("Masuk", if (m.qty > 0) Fmt.angka(m.qty) else "-", Modifier.weight(1f), warna = if (m.qty > 0) Aksen else TintaRedup)
            KolomAngka("Keluar", if (m.qty < 0) Fmt.angka(-m.qty) else "-", Modifier.weight(1f), warna = if (m.qty < 0) Tinta else TintaRedup)
            KolomAngka("Sisa", Fmt.angka(k.sisa), Modifier.weight(1f), besar = true)
        }
        if (m.jenis == JenisDokumen.OPNAME && m.qty == 0) Text("Hasil hitung sama dengan sistem", style = MaterialTheme.typography.bodyMedium, color = Aksen)
        if (o.kemasan.pilihan().size > 1 && m.qty != 0) {
            Text("${Konversi.uraikan(kotlin.math.abs(m.qty), o.kemasan)}. Petugas: ${m.petugas}", style = MaterialTheme.typography.bodyMedium, color = TintaRedup)
        } else {
            Text("Petugas: ${m.petugas}", style = MaterialTheme.typography.bodyMedium, color = TintaRedup)
        }
    }
}
