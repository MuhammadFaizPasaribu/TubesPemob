@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.kensato.stokobat.ui.beranda

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kensato.stokobat.data.RingkasanBeranda
import com.kensato.stokobat.data.apoteker
import com.kensato.stokobat.ui.*
import com.kensato.stokobat.ui.stok.FilterStok
import com.kensato.stokobat.ui.theme.*
import com.kensato.stokobat.util.Fmt
import com.kensato.stokobat.util.Sesi
import com.kensato.stokobat.util.VmDasar
import com.kensato.stokobat.util.Waktu
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn

class BerandaVm : VmDasar() {
    val ringkasan = repo.ringkasanBeranda()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RingkasanBeranda())
}

private data class Peringatan(val jumlah: Int, val teks: String, val nada: Nada, val tujuan: String)

/**
 * Beranda dibuat pendek, cukup satu layar: dua pekerjaan harian di atas (paling sering dipakai,
 * mudah dijangkau), lalu daftar hal yang perlu ditindak. Menu lain pindah ke navigasi bawah.
 */
@Composable
fun LayarBeranda(buka: (String) -> Unit, vm: BerandaVm = viewModel()) {
    val r by vm.ringkasan.collectAsStateWithLifecycle()
    val saya = Sesi.pengguna.collectAsStateWithLifecycle().value ?: return

    LayarDasar(
        judul = "Halo, " + saya.nama.removePrefix("apt. ").substringBefore(" "),
        subjudul = Fmt.tanggalPanjang(Waktu.hariIni()),
    ) { p ->
        Column(
            Modifier.isiLayar(p).verticalScroll(rememberScrollState()).padding(horizontal = Jarak.tepi, vertical = Jarak.tepi),
        ) {
            val daftar = listOf(
                Peringatan(r.kosong, "obat stoknya habis", Nada.BAHAYA, "stok?filter=${FilterStok.KOSONG.name}"),
                Peringatan(r.kedaluwarsa, "obat punya batch kedaluwarsa. Pisahkan lalu musnahkan", Nada.BAHAYA, "stok?filter=${FilterStok.KEDALUWARSA.name}"),
                Peringatan(r.edMerah, "obat ED-nya kurang dari 3 bulan", Nada.PERINGATAN, "stok?filter=${FilterStok.ED3.name}"),
                Peringatan(r.menipis, "obat di bawah stok minimum. Segera pesan", Nada.PERINGATAN, "stok?filter=${FilterStok.MENIPIS.name}"),
                Peringatan(r.edKuning, "obat ED-nya 3 sampai 6 bulan lagi", Nada.INFO, "stok?filter=${FilterStok.ED6.name}"),
                Peringatan(r.tidakBergerak, "obat tidak keluar 3 bulan (death stock)", Nada.INFO, "stok?filter=${FilterStok.DIAM.name}"),
            ).filter { it.jumlah > 0 }

            Text("Pekerjaan hari ini", style = MaterialTheme.typography.titleLarge, color = Tinta)
            Spacer(Modifier.height(Jarak.sedang))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.height(IntrinsicSize.Min)) {
                AksiBesar("Terima obat", "Barang datang dari PBF", Icons.Filled.MoveToInbox, { buka("terima") }, utama = true, modifier = Modifier.weight(1f).fillMaxHeight())
                AksiBesar("Keluarkan obat", "Ke ruangan, retur, atau musnah", Icons.Filled.LocalShipping, { buka("keluar") }, utama = false, modifier = Modifier.weight(1f).fillMaxHeight())
            }

            Spacer(Modifier.height(Jarak.bagian))
            Text("Perlu perhatian", style = MaterialTheme.typography.titleLarge, color = Tinta)
            Spacer(Modifier.height(Jarak.kecil))
            if (r.menunggu > 0) {
                BarisPeringatan(
                    jumlah = r.menunggu,
                    teks = if (saya.apoteker) "dokumen menunggu verifikasi Anda" else "dokumen menunggu verifikasi apoteker",
                    nada = Nada.PERINGATAN,
                    onClick = { buka(if (saya.apoteker) "verifikasi" else "riwayat") },
                )
            }
            daftar.forEach { BarisPeringatan(it.jumlah, it.teks, it.nada, onClick = { buka(it.tujuan) }) }
            if (daftar.isEmpty() && r.menunggu == 0) {
                Row(Modifier.padding(vertical = Jarak.sedang), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Aksen)
                    Spacer(Modifier.width(12.dp))
                    Text("Stok aman. Tidak ada yang perlu ditindak hari ini.", style = MaterialTheme.typography.bodyLarge, color = Tinta)
                }
            }
            Spacer(Modifier.height(Jarak.sedang))
        }
    }
}

/** Satu baris peringatan: angka mono besar di kiri, kalimat di kanan, garis warna di tepi kiri. */
@Composable
private fun BarisPeringatan(jumlah: Int, teks: String, nada: Nada, onClick: () -> Unit) {
    val warna = when (nada) {
        Nada.BAHAYA -> Bahaya
        Nada.PERINGATAN -> Waspada
        Nada.BERHASIL -> Aksen
        Nada.INFO -> TintaRedup
    }
    BarisDaftar(onClick = onClick, penanda = if (nada == Nada.INFO) null else warna) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("$jumlah", style = Angka.sedang, color = warna, modifier = Modifier.widthIn(min = 56.dp))
            Spacer(Modifier.width(Jarak.kecil))
            Text(teks, style = MaterialTheme.typography.bodyLarge, color = Tinta, modifier = Modifier.weight(1f))
        }
    }
}
