@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.kensato.stokobat.ui.opname

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kensato.stokobat.data.BarisOpname
import com.kensato.stokobat.data.BatchSaldo
import com.kensato.stokobat.data.Obat
import com.kensato.stokobat.data.kemasan
import com.kensato.stokobat.data.namaTampil
import com.kensato.stokobat.domain.Kemasan
import com.kensato.stokobat.domain.Konversi
import com.kensato.stokobat.domain.Tingkat
import com.kensato.stokobat.ui.*
import com.kensato.stokobat.ui.theme.*
import com.kensato.stokobat.util.Fmt
import com.kensato.stokobat.util.Sesi
import com.kensato.stokobat.util.VmDasar
import com.kensato.stokobat.util.Waktu
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

private val ALASAN_SELISIH = listOf("Salah hitung sebelumnya", "Rusak atau pecah", "Hilang", "Lupa dicatat keluar")

class OpnameVm : VmDasar() {
    val obat = repo.obatAktif().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun obat(id: Long): Flow<Obat?> = repo.obat(id)
    fun batch(id: Long): Flow<List<BatchSaldo>> = repo.batchObat(id).map { d -> d.filter { it.saldo > 0 } }

    val hitung = mutableStateMapOf<Long, Map<Tingkat, String>>()
    val alasan = mutableStateMapOf<Long, String>()
    var bandingkan by mutableStateOf(false)
    var catatan by mutableStateOf("")
    var mengirim by mutableStateOf(false)
        private set
    var selesai by mutableStateOf<String?>(null)
        private set

    fun ubahHitung(batchId: Long, t: Tingkat, nilai: String) {
        hitung[batchId] = (hitung[batchId] ?: emptyMap()) + (t to nilai.filter { it.isDigit() }.take(6))
    }

    fun total(batchId: Long, k: Kemasan): Int? {
        val isi = hitung[batchId] ?: return null
        if (isi.values.all { it.isBlank() }) return null
        return isi.entries.sumOf { (t, v) -> (v.toIntOrNull() ?: 0) * k.isi(t) }
    }

    fun kirim(o: Obat, daftar: List<BatchSaldo>) {
        if (mengirim) return
        mengirim = true
        val baris = daftar.map { BarisOpname(it.batch, total(it.batch.id, o.kemasan), alasan[it.batch.id].orEmpty()) }
        jalankan({ repo.ajukanOpname(o, baris, catatan, Sesi.aktif) }, akhir = { mengirim = false }) { selesai = it }
    }
}

@Composable
fun LayarPilihOpname(onKembali: () -> Unit, onPilih: (Long) -> Unit, vm: OpnameVm = viewModel()) {
    val daftar by vm.obat.collectAsStateWithLifecycle()
    var cari by rememberSaveable { mutableStateOf("") }
    val tersaring = daftar.filter { cari.isBlank() || it.nama.contains(cari.trim(), true) || it.kode.contains(cari.trim(), true) }
    LayarDasar(judul = "Stok opname", onKembali = onKembali) { p ->
        LazyColumn(Modifier.isiLayar(p), contentPadding = Jarak.isiLayar, verticalArrangement = Arrangement.spacedBy(Jarak.sedang)) {
            item { Isian("Cari nama atau kode obat", cari, { cari = it }, ikon = Icons.Filled.Search) }
            items(tersaring, key = { it.id }) { o ->
                Kartu(onClick = { onPilih(o.id) }) {
                    NamaObat(o.namaTampil, o.kekuatan, "${o.bentuk} · ${o.kemasan.keterangan()}", o.lasa, o.highAlert, o.golongan)
                }
            }
        }
    }
}

@Composable
fun LayarOpname(obatId: Long, onKembali: () -> Unit, vm: OpnameVm = viewModel()) {
    val obat by remember(obatId) { vm.obat(obatId) }.collectAsStateWithLifecycle(null)
    val batch by remember(obatId) { vm.batch(obatId) }.collectAsStateWithLifecycle(emptyList())
    val o = obat
    val selesai = vm.selesai
    BackHandler(enabled = vm.bandingkan && selesai == null) { vm.bandingkan = false }

    if (selesai != null) {
        LayarBerhasil(
            judul = "Stok opname",
            noDokumen = selesai,
            teksLagi = "Hitung obat lain",
            onLagi = onKembali,
            onSelesai = onKembali,
        )
        return
    }

    val semuaTerisi = batch.isNotEmpty() && o != null && batch.all { vm.total(it.batch.id, o.kemasan) != null }
    val alasanKurang = o != null && batch.any { b ->
        val t = vm.total(b.batch.id, o.kemasan)
        t != null && t != b.saldo && vm.alasan[b.batch.id].isNullOrBlank()
    }

    LayarDasar(
        judul = "Stok opname",
        subjudul = o?.let { "${it.namaTampil} ${it.kekuatan}" },
        onKembali = { if (vm.bandingkan) vm.bandingkan = false else onKembali() },
        bawah = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!vm.bandingkan) {
                    TombolUtama("Selesai menghitung, lihat hasil", { vm.bandingkan = true }, enabled = semuaTerisi, ikon = Icons.Filled.Calculate)
                } else {
                    if (alasanKurang) Text("Tulis alasan untuk setiap batch yang berbeda", style = MaterialTheme.typography.bodyMedium, color = Bahaya)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TombolKedua("Hitung ulang", { vm.bandingkan = false }, Modifier.weight(1f))
                        TombolUtama(
                            if (vm.mengirim) "Mengirim…" else "Kirim", { if (o != null) vm.kirim(o, batch) },
                            Modifier.weight(1.4f), enabled = !alasanKurang && !vm.mengirim, ikon = Icons.AutoMirrored.Filled.Send,
                        )
                    }
                }
            }
        },
    ) { p ->
        Column(
            Modifier.isiLayar(p).verticalScroll(rememberScrollState()).padding(Jarak.isiLayar),
            verticalArrangement = Arrangement.spacedBy(Jarak.isian),
        ) {
            if (o == null) {
                BarisMemuat("Memuat…")
                return@Column
            }
            NamaObat(o.namaTampil, o.kekuatan, "${o.bentuk} · ${o.kemasan.keterangan()}", o.lasa, o.highAlert, o.golongan)
            IndikatorLangkah(if (vm.bandingkan) 1 else 0, listOf("Hitung fisik", "Bandingkan dan kirim"))
            if (batch.isEmpty()) {
                Kosong("Obat ini tidak punya stok di sistem.", Icons.Filled.Inventory2)
            }
            if (batch.any { it.dipesan > 0 }) {
                KotakPesan(
                    "Ada dokumen keluar untuk obat ini yang belum disetujui.",
                    Nada.PERINGATAN,
                )
            }
            batch.forEach { b ->
                if (!vm.bandingkan) KartuHitung(o, b, vm) else KartuSelisih(o, b, vm)
            }
            if (vm.bandingkan) {
                Isian("Catatan (jika ada)", vm.catatan, { vm.catatan = it }, satuBaris = false)
            }
        }
    }
}

@Composable
private fun KartuHitung(o: Obat, b: BatchSaldo, vm: OpnameVm) {
    val k = o.kemasan
    val isi = vm.hitung[b.batch.id] ?: emptyMap()
    Kartu(judul = "Batch ${b.batch.noBatch}") {
        Text("ED ${Fmt.tanggal(b.batch.ed)} (${Fmt.sisaEd(b.batch.ed, Waktu.hariIni())})", style = MaterialTheme.typography.bodyLarge)
        Text("Hitung yang ada di rak:", style = MaterialTheme.typography.bodyMedium, color = TintaRedup)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            k.pilihan().forEach { t ->
                OutlinedTextField(
                    value = isi[t].orEmpty(),
                    onValueChange = { vm.ubahHitung(b.batch.id, t, it) },
                    modifier = Modifier.weight(1f),
                    label = { Text(k.nama(t)) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.titleLarge.copy(textAlign = TextAlign.Center),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = GarisTegas, focusedBorderColor = Tinta),
                )
            }
        }
        val total = vm.total(b.batch.id, k)
        if (total != null) {
            Text("Total hitung: ${Fmt.angka(total)} ${k.kecil}", style = MaterialTheme.typography.titleMedium, color = Tinta)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KartuSelisih(o: Obat, b: BatchSaldo, vm: OpnameVm) {
    val k = o.kemasan
    val fisik = vm.total(b.batch.id, k) ?: 0
    val selisih = fisik - b.saldo
    Kartu(judul = "Batch ${b.batch.noBatch}", latar = if (selisih == 0) Permukaan else WaspadaLatar) {
        Row {
            KolomAngka("Sistem", Fmt.angka(b.saldo), Modifier.weight(1f))
            KolomAngka("Hitung fisik", Fmt.angka(fisik), Modifier.weight(1f))
            KolomAngka(
                "Selisih", if (selisih > 0) "+${Fmt.angka(selisih)}" else Fmt.angka(selisih), Modifier.weight(1f),
                warna = if (selisih == 0) Aksen else Bahaya, besar = true,
            )
        }
        if (selisih == 0) {
            LabelKecil("Cocok dengan sistem", Aksen, Icons.Filled.CheckCircle)
        } else {
            Text(
                (if (selisih > 0) "Lebih " else "Kurang ") + Konversi.uraikan(kotlin.math.abs(selisih), k),
                style = MaterialTheme.typography.bodyLarge,
            )
            Text("Pilih atau tulis alasan selisih:", style = MaterialTheme.typography.bodyMedium, color = TintaRedup)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Jarak.kecil), verticalArrangement = Arrangement.spacedBy(Jarak.kecil)) {
                ALASAN_SELISIH.forEach { a -> ChipPilih(a, vm.alasan[b.batch.id] == a) { vm.alasan[b.batch.id] = a } }
            }
            Isian("Alasan selisih", vm.alasan[b.batch.id].orEmpty(), { vm.alasan[b.batch.id] = it }, satuBaris = false)
        }
    }
}
