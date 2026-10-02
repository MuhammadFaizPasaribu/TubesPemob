@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.kensato.stokobat.ui.masuk

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.People
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kensato.stokobat.data.Pengguna
import com.kensato.stokobat.data.apoteker
import com.kensato.stokobat.domain.Keamanan
import com.kensato.stokobat.domain.Peran
import com.kensato.stokobat.ui.*
import com.kensato.stokobat.ui.theme.*
import com.kensato.stokobat.util.Info
import com.kensato.stokobat.util.Sesi
import com.kensato.stokobat.util.VmDasar
import com.kensato.stokobat.util.Waktu
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Masuk tanpa mengetik nama: pilih kartu nama, lalu tekan PIN 6 angka.
 * Lebih cepat dan mudah untuk semua umur daripada username + kata sandi.
 */
class MasukVm : VmDasar() {
    val daftar = repo.daftarPengguna().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    var dipilih by mutableStateOf<Pengguna?>(null)
        private set
    var pin by mutableStateOf("")
        private set
    var pesanSalah by mutableStateOf<String?>(null)
        private set
    var memproses by mutableStateOf(false)
        private set

    /** Sisa detik tombol PIN dikunci. Selama > 0, tombol angka tidak bisa ditekan. */
    var sisaDetik by mutableIntStateOf(0)
        private set
    val terkunci: Boolean get() = sisaDetik > 0
    private var hitungMundur: Job? = null

    fun pilih(p: Pengguna?) {
        dipilih = p
        pin = ""
        pesanSalah = null
        // Kalau akun ini masih terkunci (misalnya baru salah 5 kali), tombol langsung dikunci.
        if (p != null) kunciSampai(repo.terkunciSampai(p.id)) else berhentiHitung()
    }

    fun ketik(angka: Char) {
        if (memproses || terkunci || pin.length >= Keamanan.PANJANG_PIN) return
        pin += angka
        if (pin.length == Keamanan.PANJANG_PIN) masuk()
    }

    fun hapus() {
        if (!memproses && !terkunci) pin = pin.dropLast(1)
    }

    private fun masuk() {
        val p = dipilih ?: return
        memproses = true
        pesanSalah = null
        viewModelScope.launch {
            try {
                val hasil = repo.masuk(p.id, pin)
                // Bersihkan layar PIN, jadi setelah keluar aplikasi kembali ke daftar akun.
                dipilih = null
                pin = ""
                Sesi.masuk(hasil)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                pesanSalah = e.message ?: "Gagal masuk"
                pin = ""
                // Setelah salah, tombol dikunci sebentar supaya pesan sempat dibaca dan PIN tidak ditebak cepat.
                // Kalau sudah salah 5 kali, kunci mengikuti batas 30 detik dari Repository.
                kunciSampai(maxOf(repo.terkunciSampai(p.id), Waktu.sekarang() + JEDA_SALAH_MS))
            } finally {
                memproses = false
            }
        }
    }

    private fun kunciSampai(batas: Long) {
        berhentiHitung()
        if (batas <= Waktu.sekarang()) return
        hitungMundur = viewModelScope.launch {
            while (true) {
                val sisa = batas - Waktu.sekarang()
                if (sisa <= 0) break
                sisaDetik = ((sisa + 999) / 1000).toInt()
                delay(250)
            }
            sisaDetik = 0
        }
    }

    private fun berhentiHitung() {
        hitungMundur?.cancel()
        hitungMundur = null
        sisaDetik = 0
    }

    private companion object {
        const val JEDA_SALAH_MS = 3_000L
    }
}

@Composable
fun LayarMasuk(vm: MasukVm = viewModel()) {
    val daftar by vm.daftar.collectAsStateWithLifecycle()
    val dipilih = vm.dipilih
    BackHandler(enabled = dipilih != null) { vm.pilih(null) }

    Scaffold(containerColor = Kertas, snackbarHost = { SnackbarHost(LocalSnackbar.current) }) { p ->
        Column(
            Modifier.isiLayar(p).verticalScroll(rememberScrollState()).padding(horizontal = Jarak.tepi, vertical = Jarak.bagian),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(Icons.Filled.Inventory2, contentDescription = null, tint = Aksen, modifier = Modifier.size(44.dp))
            Spacer(Modifier.height(Jarak.kecil))
            Text(Info.NAMA_APLIKASI, style = MaterialTheme.typography.headlineMedium, color = Tinta, textAlign = TextAlign.Center)
            Text("${Info.GUDANG} ${Info.NAMA_RS}", style = MaterialTheme.typography.bodyLarge, color = TintaRedup, textAlign = TextAlign.Center)
            Spacer(Modifier.height(Jarak.bagian))

            if (dipilih == null) {
                Text("Pilih akun Anda", style = MaterialTheme.typography.titleLarge, color = Tinta, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(Jarak.kecil))
                if (daftar.isEmpty()) {
                    BarisMemuat("Menyiapkan data contoh…")
                } else {
                    Column(Modifier.fillMaxWidth()) {
                        daftar.forEachIndexed { i, pengguna ->
                            BarisPengguna(pengguna, onClick = { vm.pilih(pengguna) })
                            if (i < daftar.lastIndex) PemisahBaris(awal = 68.dp)
                        }
                    }
                }
                Spacer(Modifier.height(Jarak.bagian))
                Text(
                    "PIN akun demo: Kensato 111111 dan Roofi 222222 (apoteker), Paij 333333 dan Gilbert 444444 (petugas).",
                    style = MaterialTheme.typography.bodyMedium, color = TintaRedup, modifier = Modifier.fillMaxWidth(),
                )
            } else {
                BarisPengguna(dipilih)
                Spacer(Modifier.height(Jarak.bagian))
                Text("Masukkan PIN 6 angka", style = MaterialTheme.typography.titleLarge, color = Tinta)
                Spacer(Modifier.height(Jarak.sedang))
                TitikPin(vm.pin.length)
                // Tinggi area pesan dibuat tetap supaya tombol angka tidak bergeser saat pesan muncul.
                Box(Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(vertical = Jarak.kecil), contentAlignment = Alignment.Center) {
                    when {
                        vm.memproses -> BarisMemuat("Memeriksa PIN…")
                        vm.terkunci -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            vm.pesanSalah?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = Bahaya, textAlign = TextAlign.Center) }
                            Text(
                                "Tombol angka bisa ditekan lagi dalam ${vm.sisaDetik} detik",
                                style = Angka.kecil, color = TintaRedup, textAlign = TextAlign.Center,
                            )
                        }
                        vm.pesanSalah != null -> Text(vm.pesanSalah ?: "", style = MaterialTheme.typography.bodyLarge, color = Bahaya, textAlign = TextAlign.Center)
                    }
                }
                PadPin(onAngka = vm::ketik, onHapus = vm::hapus, enabled = !vm.memproses && !vm.terkunci)
                Spacer(Modifier.height(Jarak.sedang))
                TextButton(onClick = { vm.pilih(null) }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Filled.People, contentDescription = null, tint = Tinta)
                    Spacer(Modifier.width(8.dp))
                    Text("Bukan saya, ganti akun", style = MaterialTheme.typography.labelLarge, color = Tinta)
                }
            }
        }
    }
}

@Composable
private fun BarisPengguna(p: Pengguna, onClick: (() -> Unit)? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clip(MaterialTheme.shapes.small)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = Jarak.kecil),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Inisial mono dalam kotak bergaris tipis: pembeda peran cukup dengan warna garis dan tulisan peran.
        Box(
            Modifier.size(52.dp).border(1.5.dp, if (p.apoteker) Aksen else GarisTegas, MaterialTheme.shapes.small),
            contentAlignment = Alignment.Center,
        ) {
            Text(inisial(p.nama), color = if (p.apoteker) Aksen else Tinta, style = Angka.isi)
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(p.nama, style = MaterialTheme.typography.titleMedium, color = Tinta)
            Text(p.jabatan, style = MaterialTheme.typography.bodyMedium, color = TintaRedup)
        }
        if (onClick != null) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = TintaRedup)
    }
}

/** "Kensato Reza Syaputra" -> "KR" (gelar seperti "apt." dan ", S.Farm." diabaikan) */
private fun inisial(nama: String): String =
    nama.removePrefix("apt. ").substringBefore(",").split(" ").filter { it.isNotBlank() }
        .take(2).joinToString("") { it.first().uppercase() }
