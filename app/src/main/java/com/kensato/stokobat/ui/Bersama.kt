@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.kensato.stokobat.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import com.kensato.stokobat.data.Obat
import com.kensato.stokobat.data.namaTampil
import com.kensato.stokobat.ui.theme.*
import com.kensato.stokobat.util.Pesan

@Composable
fun rememberPemindai(onHasil: (String) -> Unit): () -> Unit {
    val peluncur = rememberLauncherForActivityResult(ScanContract()) { hasil ->
        val isi = hasil.contents
        if (isi.isNullOrBlank()) Pesan.kirim("Pemindaian dibatalkan") else onHasil(isi)
    }
    return {
        peluncur.launch(
            ScanOptions()
                .setPrompt("Arahkan kamera ke barcode pada kemasan obat")
                .setBeepEnabled(true)
                .setOrientationLocked(false)
        )
    }
}

@Composable
fun IsianKodeBarcode(onCari: (String) -> Unit) {
    var kode by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Isian(
            "Atau ketik kode barcode", kode, { kode = it }, jenis = JenisIsian.KODE, ikon = Icons.Filled.Keyboard,
        )
        TombolKedua("Cari kode ini", { onCari(kode.trim()); kode = "" }, enabled = kode.isNotBlank(), ikon = Icons.Filled.Search)
    }
}

@Composable
fun DialogPilihObat(
    daftar: List<Obat>,
    onPilih: (Obat) -> Unit,
    onTutup: () -> Unit,
    keterangan: (Obat) -> String? = { null },
) {
    var cari by remember { mutableStateOf("") }
    var saring by remember { mutableStateOf(SaringObat()) }
    var bukaSaring by remember { mutableStateOf(false) }
    val dicari = daftar.filter { cocok(it, cari) }
    val hasil = dicari.filter { saring.cocok(it) }
    Dialog(onDismissRequest = onTutup, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = Kertas) {
            Column(Modifier.systemBarsPadding()) {
                Row(
                    Modifier.fillMaxWidth().background(Kepala).heightIn(min = 64.dp).padding(start = Jarak.tepi, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Pilih obat", style = MaterialTheme.typography.titleLarge, color = Color.White, modifier = Modifier.weight(1f))
                    TextButton(onClick = onTutup, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Tutup", color = Color.White, style = MaterialTheme.typography.labelLarge)
                    }
                }
                Column(Modifier.weight(1f).padding(horizontal = Jarak.tepi, vertical = Jarak.sedang)) {
                    Isian("Cari nama atau kode obat", cari, { cari = it }, ikon = Icons.Filled.Search)
                    Spacer(Modifier.height(Jarak.sedang))
                    BarisSaring(saring, hasil.size, onBuka = { bukaSaring = true }, onUbah = { saring = it })
                    Spacer(Modifier.height(Jarak.kecil))
                    LazyColumn(Modifier.weight(1f)) {
                        items(hasil, key = { it.id }) { o ->
                            BarisDaftar(onClick = { onPilih(o) }) {
                                NamaObat(
                                    o.namaTampil, o.kekuatan,
                                    listOfNotNull(o.bentuk, keterangan(o)).joinToString(", "),
                                    o.lasa, o.highAlert, o.golongan,
                                )
                            }
                        }
                        if (hasil.isEmpty()) item { Kosong(if (cari.isBlank()) "Tidak ada obat yang cocok dengan filter." else "Tidak ada obat yang cocok dengan \"$cari\"") }
                    }
                }
            }
        }
    }
    if (bukaSaring) {
        LembarSaring(
            awal = saring,
            bentukTersedia = daftar.map { it.bentuk }.distinct().sorted(),
            denganStatus = false,
            jumlah = { d -> dicari.count { d.cocok(it) } },
            onTerapkan = { saring = it; bukaSaring = false },
            onTutup = { bukaSaring = false },
        )
    }
}

private fun cocok(o: Obat, cari: String): Boolean {
    val c = cari.trim()
    return c.isEmpty() || o.nama.contains(c, ignoreCase = true) || o.kode.contains(c, ignoreCase = true)
}

@Composable
fun LayarBerhasil(
    judul: String,
    noDokumen: String,
    teksLagi: String,
    onLagi: () -> Unit,
    onSelesai: () -> Unit,
    teksSelesai: String = "Kembali ke beranda",
) {
    LayarDasar(judul = judul) { p ->
        Column(
            Modifier.isiLayar(p).verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Aksen, modifier = Modifier.size(56.dp))
            Text("Berhasil dikirim", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center, color = Tinta)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("NOMOR DOKUMEN", style = MaterialTheme.typography.labelSmall, color = TintaRedup)
                Text(noDokumen, style = Angka.sedang, color = Tinta, textAlign = TextAlign.Center)
            }
            TombolUtama(teksSelesai, onSelesai, ikon = Icons.Filled.Home)
            TombolKedua(teksLagi, onLagi, ikon = Icons.Filled.Add)
        }
    }
}
