@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.kensato.stokobat.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kensato.stokobat.data.InfoStok
import com.kensato.stokobat.data.Obat
import com.kensato.stokobat.domain.Golongan
import com.kensato.stokobat.ui.stok.FilterStok
import com.kensato.stokobat.ui.theme.*
import java.io.Serializable

enum class UrutObat(val label: String) {
    NAMA("Nama A sampai Z"),
    SISA("Sisa paling sedikit"),
    ED("ED paling dekat"),
}

data class SaringObat(
    val status: FilterStok = FilterStok.SEMUA,
    val bentuk: Set<String> = emptySet(),
    val golongan: Set<String> = emptySet(),
    val highAlert: Boolean = false,
    val lasa: Boolean = false,
    val urut: UrutObat = UrutObat.NAMA,
) : Serializable {
    val jumlahAktif: Int
        get() = (if (status != FilterStok.SEMUA) 1 else 0) + bentuk.size + golongan.size +
            (if (highAlert) 1 else 0) + (if (lasa) 1 else 0)

    fun cocok(o: Obat): Boolean =
        (bentuk.isEmpty() || o.bentuk in bentuk) &&
            (golongan.isEmpty() || o.golongan in golongan) &&
            (!highAlert || o.highAlert) &&
            (!lasa || o.lasa)

    fun cocok(s: InfoStok): Boolean = status.cocok(s) && cocok(s.stok.obat)

    fun urutkan(daftar: List<InfoStok>): List<InfoStok> = when (urut) {
        UrutObat.NAMA -> daftar.sortedBy { it.stok.obat.nama.lowercase() }
        UrutObat.SISA -> daftar.sortedBy { it.bisaDipakai }
        UrutObat.ED -> daftar.sortedWith(compareBy(nullsLast<Long>()) { it.sisaHariEd })
    }
}

@Composable
fun TombolSaring(jumlahAktif: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val aktif = jumlahAktif > 0
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 56.dp),
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(if (aktif) 2.dp else 1.5.dp, if (aktif) Aksen else GarisTegas),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = if (aktif) AksenLatar else Permukaan, contentColor = Tinta),
        contentPadding = PaddingValues(horizontal = 16.dp),
    ) {
        Icon(Icons.Filled.Tune, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text(if (aktif) "Filter ($jumlahAktif)" else "Filter", style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun ChipPilih(teks: String, dipilih: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = dipilih,
        onClick = onClick,
        label = { Text(teks, style = MaterialTheme.typography.labelLarge) },
        leadingIcon = if (dipilih) {
            { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
        } else {
            null
        },
        shape = MaterialTheme.shapes.small,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = Permukaan, labelColor = Tinta,
            selectedContainerColor = AksenLatar, selectedLabelColor = Tinta, selectedLeadingIconColor = Aksen,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true, selected = dipilih,
            borderColor = GarisTegas, selectedBorderColor = Aksen, borderWidth = 1.dp, selectedBorderWidth = 1.5.dp,
        ),
        modifier = Modifier.heightIn(min = 48.dp),
    )
}

@Composable
fun BarisSaring(saring: SaringObat, jumlahHasil: Int, onBuka: () -> Unit, onUbah: (SaringObat) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Jarak.kecil)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TombolSaring(saring.jumlahAktif, onBuka)
            Spacer(Modifier.width(Jarak.sedang))
            Column(Modifier.weight(1f)) {
                Text("$jumlahHasil obat", style = Angka.isi, color = Tinta)
                Text("Urut: ${saring.urut.label.lowercase()}", style = MaterialTheme.typography.bodySmall, color = TintaRedup)
            }
        }
        if (saring.jumlahAktif > 0) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Jarak.kecil)) {
                if (saring.status != FilterStok.SEMUA) ChipHapus(saring.status.label) { onUbah(saring.copy(status = FilterStok.SEMUA)) }
                saring.bentuk.forEach { b -> ChipHapus(b) { onUbah(saring.copy(bentuk = saring.bentuk - b)) } }
                saring.golongan.forEach { g -> ChipHapus(Golongan.label(g)) { onUbah(saring.copy(golongan = saring.golongan - g)) } }
                if (saring.highAlert) ChipHapus("High alert") { onUbah(saring.copy(highAlert = false)) }
                if (saring.lasa) ChipHapus("LASA") { onUbah(saring.copy(lasa = false)) }
                TextButton(onClick = { onUbah(SaringObat(urut = saring.urut)) }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Hapus semua", color = Tinta)
                }
            }
        }
    }
}

@Composable
private fun ChipHapus(teks: String, onHapus: () -> Unit) {
    InputChip(
        selected = true,
        onClick = onHapus,
        label = { Text(teks, style = MaterialTheme.typography.labelMedium) },
        trailingIcon = { Icon(Icons.Filled.Close, contentDescription = "Hapus saringan $teks", modifier = Modifier.size(18.dp)) },
        shape = MaterialTheme.shapes.small,
        colors = InputChipDefaults.inputChipColors(selectedContainerColor = AksenLatar, selectedLabelColor = Tinta, selectedTrailingIconColor = Tinta),
        border = InputChipDefaults.inputChipBorder(enabled = true, selected = true, selectedBorderColor = Aksen, selectedBorderWidth = 1.dp),
        modifier = Modifier.heightIn(min = 48.dp),
    )
}

@Composable
fun LembarSaring(
    awal: SaringObat,
    bentukTersedia: List<String>,
    denganStatus: Boolean,
    jumlah: (SaringObat) -> Int,
    onTerapkan: (SaringObat) -> Unit,
    onTutup: () -> Unit,
) {
    var draf by remember { mutableStateOf(awal) }
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onTutup, sheetState = state, containerColor = Permukaan, shape = MaterialTheme.shapes.small) {
        Column(Modifier.fillMaxWidth().padding(horizontal = Jarak.tepi)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Filter obat", style = MaterialTheme.typography.titleLarge, color = Tinta, modifier = Modifier.weight(1f))
                TextButton(onClick = { draf = SaringObat() }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Atur ulang", color = Tinta, style = MaterialTheme.typography.labelLarge)
                }
            }
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(bottom = Jarak.sedang),
            ) {
                if (denganStatus) {
                    BagianSaring("Kondisi stok") {
                        FilterStok.entries.filter { !it.gabungan || it == draf.status }.forEach { f ->
                            ChipPilih("${f.label} (${jumlah(draf.copy(status = f))})", draf.status == f) { draf = draf.copy(status = f) }
                        }
                    }
                }
                if (bentukTersedia.isNotEmpty()) {
                    BagianSaring("Bentuk sediaan") {
                        bentukTersedia.forEach { b ->
                            val pilih = b in draf.bentuk
                            ChipPilih(b, pilih) { draf = draf.copy(bentuk = if (pilih) draf.bentuk - b else draf.bentuk + b) }
                        }
                    }
                }
                BagianSaring("Golongan") {
                    Golongan.SEMUA.forEach { g ->
                        val pilih = g in draf.golongan
                        ChipPilih(Golongan.label(g), pilih) { draf = draf.copy(golongan = if (pilih) draf.golongan - g else draf.golongan + g) }
                    }
                }
                BagianSaring("Butuh perhatian khusus") {
                    ChipPilih("High alert", draf.highAlert) { draf = draf.copy(highAlert = !draf.highAlert) }
                    ChipPilih("LASA, nama/rupa mirip", draf.lasa) { draf = draf.copy(lasa = !draf.lasa) }
                }
                if (denganStatus) {
                    BagianSaring("Urutkan") {
                        UrutObat.entries.forEach { u -> ChipPilih(u.label, draf.urut == u) { draf = draf.copy(urut = u) } }
                    }
                }
            }
            val n = jumlah(draf)
            TombolUtama(if (n == 0) "Tidak ada obat yang cocok" else "Tampilkan $n obat", { onTerapkan(draf) }, enabled = n > 0)
            Spacer(Modifier.height(Jarak.sedang))
        }
    }
}

@Composable
private fun BagianSaring(judul: String, isi: @Composable () -> Unit) {
    Column(Modifier.padding(top = Jarak.sedang), verticalArrangement = Arrangement.spacedBy(Jarak.kecil)) {
        Text(judul, style = MaterialTheme.typography.titleSmall, color = Tinta)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Jarak.kecil), verticalArrangement = Arrangement.spacedBy(Jarak.kecil)) { isi() }
    }
}
