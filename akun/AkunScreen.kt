package com.kensato.stokobat.ui.akun

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.ManageSearch
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kensato.stokobat.data.apoteker
import com.kensato.stokobat.domain.Peran
import com.kensato.stokobat.ui.*
import com.kensato.stokobat.ui.theme.*
import com.kensato.stokobat.util.Info
import com.kensato.stokobat.util.Sesi
import com.kensato.stokobat.util.Tampilan
import com.kensato.stokobat.util.VmDasar

class AkunVm : VmDasar() {
    /** Keluar langsung tanpa dialog: keluar bukan aksi yang merusak data, dan masuk lagi cukup dengan PIN. */
    fun keluar() {
        val p = Sesi.pengguna.value ?: return
        // Catat di jejak audit dulu (sekejap), lalu sesi diakhiri walaupun pencatatan gagal.
        jalankan({ repo.keluar(p) }, akhir = { Sesi.keluar() })
    }
}

/** Akun: siapa yang sedang masuk, pengaturan ukuran huruf, menu pengelolaan, dan tombol keluar. */
@Composable
fun LayarAkun(onMaster: () -> Unit, onAudit: () -> Unit, vm: AkunVm = viewModel()) {
    val saya = Sesi.pengguna.collectAsStateWithLifecycle().value ?: return
    val skala by Tampilan.skala.collectAsStateWithLifecycle()

    LayarDasar(judul = "Akun", subjudul = Info.NAMA_RS) { p ->
        Column(
            Modifier.isiLayar(p).verticalScroll(rememberScrollState()).padding(horizontal = Jarak.tepi, vertical = Jarak.sedang),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(56.dp).border(1.5.dp, if (saya.apoteker) Aksen else GarisTegas, MaterialTheme.shapes.small),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        saya.nama.split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() },
                        style = Angka.isi, color = if (saya.apoteker) Aksen else Tinta,
                    )
                }
                Spacer(Modifier.width(Jarak.sedang))
                Column(Modifier.weight(1f)) {
                    Text(saya.nama, style = MaterialTheme.typography.titleLarge, color = Tinta)
                    Text(saya.jabatan, style = MaterialTheme.typography.bodyLarge, color = TintaRedup)
                    Text("Hak akses: ${Peran.label(saya.peran).lowercase()}", style = MaterialTheme.typography.bodyMedium, color = TintaRedup)
                }
            }

            Spacer(Modifier.height(Jarak.bagian))
            JudulBagian("Tampilan")
            BarisDaftar {
                Row(
                    Modifier.fillMaxWidth().toggleable(value = skala > 1.1f, role = Role.Switch, onValueChange = { Tampilan.ganti() }),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.FormatSize, contentDescription = null, tint = Tinta, modifier = Modifier.size(26.dp))
                    Spacer(Modifier.width(Jarak.sedang))
                    Column(Modifier.weight(1f)) {
                        Text("Huruf lebih besar", style = MaterialTheme.typography.titleMedium, color = Tinta)
                        Text("Semua tulisan diperbesar 20%", style = MaterialTheme.typography.bodyMedium, color = TintaRedup)
                    }
                    Switch(
                        checked = skala > 1.1f, onCheckedChange = null,
                        colors = SwitchDefaults.colors(checkedTrackColor = Aksen, uncheckedBorderColor = GarisTegas, uncheckedThumbColor = GarisTegas),
                    )
                }
            }

            Spacer(Modifier.height(Jarak.bagian))
            JudulBagian("Pengelolaan")
            if (saya.apoteker) TombolMenu("Master data", "Data obat, PBF, dan ruangan", Icons.Filled.Settings, onMaster)
            TombolMenu("Jejak audit", "Siapa melakukan apa dan kapan", Icons.Filled.ManageSearch, onAudit)

            Spacer(Modifier.height(Jarak.bagian))
            TombolKedua("Keluar dari aplikasi", vm::keluar, ikon = Icons.AutoMirrored.Filled.Logout, warna = Bahaya)
            Spacer(Modifier.height(Jarak.kecil))
            Text(
                "Setelah keluar, aplikasi kembali ke daftar akun. Masuk lagi cukup dengan PIN.",
                style = MaterialTheme.typography.bodyMedium, color = TintaRedup,
            )
            Spacer(Modifier.height(Jarak.sedang))
        }
    }
}
