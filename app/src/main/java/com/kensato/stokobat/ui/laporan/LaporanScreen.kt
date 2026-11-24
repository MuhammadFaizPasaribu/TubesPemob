@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.kensato.stokobat.ui.laporan

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kensato.stokobat.data.AuditLog
import com.kensato.stokobat.data.BarisLaporan
import com.kensato.stokobat.data.akhir
import com.kensato.stokobat.ui.*
import com.kensato.stokobat.ui.theme.*
import com.kensato.stokobat.util.Fmt
import com.kensato.stokobat.util.BagikanFile
import com.kensato.stokobat.util.Info
import com.kensato.stokobat.util.Pesan
import com.kensato.stokobat.util.VmDasar
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

class LaporanVm : VmDasar() {
    var tahun by mutableStateOf(LocalDate.now().year)
        private set
    var bulan by mutableStateOf(LocalDate.now().monthValue)
        private set
    var baris by mutableStateOf<List<BarisLaporan>?>(null)
        private set
    val audit = repo.jejakAudit().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val bulanIni: Boolean get() = LocalDate.now().let { it.year == tahun && it.monthValue == bulan }
    val judul: String get() = "Laporan mutasi obat ${Fmt.bulan(tahun, bulan)}, ${Info.GUDANG} ${Info.NAMA_RS}"

    fun muat() = jalankan({ repo.laporanBulan(tahun, bulan) }) { baris = it }

    fun geser(selisihBulan: Long) {
        val d = LocalDate.of(tahun, bulan, 1).plusMonths(selisihBulan)
        tahun = d.year
        bulan = d.monthValue
        baris = null
        muat()
    }

    val namaFile: String get() = "laporan-mutasi-obat-$tahun-${bulan.toString().padStart(2, '0')}.csv"

    fun csv(): String = repo.csvLaporan(Fmt.bulan(tahun, bulan), baris.orEmpty())
}

@Composable
fun LayarLaporan(onKembali: (() -> Unit)?, onAudit: () -> Unit, onDokumen: () -> Unit, vm: LaporanVm = viewModel()) {
    val konteks = LocalContext.current
    var semuaObat by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { vm.muat() }
    val baris = vm.baris
    val tampil = baris.orEmpty().filter { semuaObat || it.masuk != 0 || it.keluar != 0 || it.penyesuaian != 0 }

    LayarDasar(judul = "Laporan", subjudul = "Mutasi stok bulanan", onKembali = onKembali) { p ->
        LazyColumn(Modifier.isiLayar(p), contentPadding = Jarak.isiLayar) {
            item {
                Kartu {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FilledTonalIconButton(onClick = { vm.geser(-1) }, modifier = Modifier.size(56.dp), shape = MaterialTheme.shapes.small) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Bulan sebelumnya")
                        }
                        Text(
                            Fmt.bulan(vm.tahun, vm.bulan), style = MaterialTheme.typography.titleLarge,
                            textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
                        )
                        FilledTonalIconButton(onClick = { vm.geser(1) }, enabled = !vm.bulanIni, modifier = Modifier.size(56.dp), shape = MaterialTheme.shapes.small) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Bulan berikutnya")
                        }
                    }
                    BarisCentang("Tampilkan juga obat yang tidak bergerak", semuaObat, { semuaObat = it })
                }
            }
            item {
                Row(Modifier.padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TombolKedua(
                        "Bagikan (CSV)", {
                            try {
                                BagikanFile.csv(konteks, vm.namaFile, vm.csv(), vm.judul)
                            } catch (e: Exception) {
                                Pesan.kirim("Laporan gagal dibagikan. ${e.message ?: "Coba lagi"}")
                            }
                        },
                        Modifier.weight(1f), enabled = !baris.isNullOrEmpty(), ikon = Icons.Filled.Share,
                    )
                    TombolKedua("Jejak audit", onAudit, Modifier.weight(1f), ikon = Icons.Filled.ManageSearch)
                }
            }
            item {
                Box(Modifier.padding(bottom = Jarak.sedang)) {
                    TombolKedua("Semua dokumen", onDokumen, ikon = Icons.AutoMirrored.Filled.ReceiptLong)
                }
            }
            when {
                baris == null -> item { BarisMemuat("Menghitung laporan…") }
                tampil.isEmpty() -> item { Kosong("Tidak ada mutasi pada bulan ini.", Icons.Filled.Assessment) }
                else -> {
                    item { AwalDaftar() }
                    items(tampil, key = { it.obatId }) { b -> KartuLaporan(b) }
                }
            }
        }
    }
}

@Composable
private fun KartuLaporan(b: BarisLaporan) {
    BarisDaftar {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text("${b.nama} ${b.kekuatan}", style = MaterialTheme.typography.titleMedium, color = Tinta)
                Text("${b.kode}, dalam ${b.satuanKecil}", style = MaterialTheme.typography.bodyMedium, color = TintaRedup)
            }
            KolomAngka("Akhir", Fmt.angka(b.akhir), besar = true)
        }
        Row {
            KolomAngka("Awal", Fmt.angka(b.awal), Modifier.weight(1f))
            KolomAngka("Masuk", "+" + Fmt.angka(b.masuk), Modifier.weight(1f), warna = if (b.masuk > 0) Aksen else TintaRedup)
            KolomAngka("Keluar", "−" + Fmt.angka(b.keluar), Modifier.weight(1f), warna = if (b.keluar > 0) Tinta else TintaRedup)
            KolomAngka(
                "Selisih", (if (b.penyesuaian > 0) "+" else "") + Fmt.angka(b.penyesuaian), Modifier.weight(1f),
                warna = if (b.penyesuaian != 0) Waspada else TintaRedup,
            )
        }
    }
}

@Composable
fun LayarAudit(onKembali: () -> Unit, vm: LaporanVm = viewModel()) {
    val daftar by vm.audit.collectAsStateWithLifecycle()
    var cari by rememberSaveable { mutableStateOf("") }
    val tersaring = daftar.orEmpty().filter {
        cari.isBlank() || it.detail.contains(cari.trim(), true) || it.namaPengguna.contains(cari.trim(), true)
    }
    LayarDasar(judul = "Jejak audit", subjudul = "300 catatan terakhir", onKembali = onKembali) { p ->
        LazyColumn(Modifier.isiLayar(p), contentPadding = Jarak.isiLayar) {
            item { Isian("Cari nama, nomor dokumen, atau obat", cari, { cari = it }, ikon = Icons.Filled.Search, modifier = Modifier.padding(bottom = 12.dp)) }
            when {
                daftar == null -> item { BarisMemuat("Memuat…") }
                tersaring.isEmpty() -> item { Kosong("Tidak ada catatan.", Icons.Filled.ManageSearch) }
                else -> {
                    item { AwalDaftar() }
                    items(tersaring, key = { it.id }) { a -> BarisAudit(a) }
                }
            }
        }
    }
}

private fun labelAksi(aksi: String): String = when (aksi) {
    "MASUK" -> "Masuk aplikasi"
    "KELUAR" -> "Keluar aplikasi"
    "AKUN_TERKUNCI" -> "Login dikunci sementara"
    "GANTI_PASSWORD" -> "Mengganti password"
    "SERAH_KETUA" -> "Menyerahkan jabatan ketua"
    "AJUKAN" -> "Mengajukan dokumen"
    "TERUSKAN" -> "Meneruskan ke kepala"
    "SETUJUI" -> "Menyetujui dokumen"
    "MINTA_OBAT" -> "Meminta obat ke petugas"
    "PERMINTAAN_SELESAI" -> "Permintaan obat selesai"
    "BATAL_PERMINTAAN" -> "Membatalkan permintaan obat"
    "ARSIPKAN" -> "Mengarsipkan dokumen"
    "KELUAR_ARSIP" -> "Mengeluarkan dokumen dari arsip"
    "TOLAK" -> "Menolak dokumen"
    "BATALKAN" -> "Membatalkan dokumen"
    "TAMBAH_OBAT", "UBAH_OBAT" -> "Mengubah master obat"
    "TAMBAH_PBF", "UBAH_PBF" -> "Mengubah data PBF"
    "TAMBAH_RUANGAN", "UBAH_RUANGAN" -> "Mengubah data ruangan"
    "TAMBAH_PENGGUNA", "UBAH_PENGGUNA" -> "Mengatur akun pengguna"
    else -> aksi
}

@Composable
private fun BarisAudit(a: AuditLog) {
    BarisDaftar {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(labelAksi(a.aksi), style = MaterialTheme.typography.titleSmall, color = Tinta, modifier = Modifier.weight(1f))
            Text(Fmt.tanggalJam(a.waktu), style = Angka.kecil, color = TintaRedup)
        }
        Text(a.namaPengguna, style = MaterialTheme.typography.bodyMedium, color = TintaRedup)
        Text(a.detail, style = MaterialTheme.typography.bodyLarge, color = Tinta)
    }
}
