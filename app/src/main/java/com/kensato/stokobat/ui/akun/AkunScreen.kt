package com.kensato.stokobat.ui.akun

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.ManageSearch
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kensato.stokobat.domain.Izin
import com.kensato.stokobat.domain.Peran
import com.kensato.stokobat.ui.*
import com.kensato.stokobat.ui.theme.*
import com.kensato.stokobat.util.Info
import com.kensato.stokobat.util.Pesan
import com.kensato.stokobat.util.Sesi
import com.kensato.stokobat.util.Tampilan
import com.kensato.stokobat.util.VmDasar

class AkunVm : VmDasar() {
    var menyimpan by mutableStateOf(false)
        private set

    fun keluar() {
        val p = Sesi.pengguna.value ?: return
        jalankan({ repo.keluar(p) }, akhir = { Sesi.keluar() })
    }

    fun gantiPassword(lama: String, baru: String, ulangi: String, selesai: () -> Unit) {
        if (menyimpan) return
        menyimpan = true
        jalankan({ repo.gantiPassword(lama, baru, ulangi, Sesi.aktif) }, akhir = { menyimpan = false }) { Pesan.kirim(it); selesai() }
    }
}

@Composable
fun LayarAkun(onMaster: () -> Unit, onAudit: () -> Unit, onPengguna: () -> Unit, vm: AkunVm = viewModel()) {
    val saya = Sesi.pengguna.collectAsStateWithLifecycle().value ?: return
    val skala by Tampilan.skala.collectAsStateWithLifecycle()
    var gantiSandi by remember { mutableStateOf(false) }

    LayarDasar(judul = "Akun", subjudul = Info.NAMA_RS) { p ->
        Column(
            Modifier.isiLayar(p).verticalScroll(rememberScrollState()).padding(Jarak.isiLayar),
        ) {
            Kartu {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AvatarPeran(saya.nama, saya.peran, ukuran = 56.dp)
                    Spacer(Modifier.width(Jarak.sedang))
                    Column(Modifier.weight(1f)) {
                        Text(saya.nama, style = MaterialTheme.typography.titleLarge, color = Tinta)
                        Text(saya.jabatan, style = MaterialTheme.typography.bodyLarge, color = TintaRedup)
                        Text(saya.username, style = MaterialTheme.typography.bodyMedium, color = TintaRedup)
                    }
                }
                if (saya.peran == Peran.KEPALA) {
                    LabelKecil(if (saya.ketua) "Ketua" else "Wakil", Aksen, if (saya.ketua) Icons.Filled.Star else null)
                }
            }

            Spacer(Modifier.height(Jarak.bagian))
            JudulBagian("Keamanan")
            AwalDaftar()
            TombolMenu("Ganti password", Icons.Filled.VpnKey, { gantiSandi = true })

            Spacer(Modifier.height(Jarak.bagian))
            JudulBagian("Tampilan")
            AwalDaftar()
            BarisDaftar {
                Row(
                    Modifier.fillMaxWidth().toggleable(value = skala > 1.1f, role = Role.Switch, onValueChange = { Tampilan.ganti() }),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.FormatSize, contentDescription = null, tint = Tinta, modifier = Modifier.size(26.dp))
                    Spacer(Modifier.width(Jarak.sedang))
                    Text("Huruf lebih besar", style = MaterialTheme.typography.titleMedium, color = Tinta, modifier = Modifier.weight(1f))
                    Switch(
                        checked = skala > 1.1f, onCheckedChange = null,
                        colors = SwitchDefaults.colors(checkedTrackColor = Aksen, uncheckedBorderColor = GarisTegas, uncheckedThumbColor = GarisTegas),
                    )
                }
            }

            if (Izin.kelolaPengguna(saya.peran) || Izin.masterData(saya.peran) || Izin.jejakAudit(saya.peran)) {
                Spacer(Modifier.height(Jarak.bagian))
                JudulBagian("Pengelolaan")
                AwalDaftar()
                if (Izin.kelolaPengguna(saya.peran)) {
                    TombolMenu("Kelola pengguna", Icons.Filled.ManageAccounts, onPengguna)
                }
                if (Izin.masterData(saya.peran)) TombolMenu("Master data", Icons.Filled.Settings, onMaster)
                if (Izin.jejakAudit(saya.peran)) TombolMenu("Jejak audit", Icons.Filled.ManageSearch, onAudit)
            }

            Spacer(Modifier.height(Jarak.bagian))
            TombolKedua("Keluar dari aplikasi", vm::keluar, ikon = Icons.AutoMirrored.Filled.Logout, warna = Bahaya)
            Spacer(Modifier.height(Jarak.sedang))
        }
    }

    if (gantiSandi) {
        DialogGantiPassword(
            menyimpan = vm.menyimpan,
            onSimpan = { lama, baru, ulangi -> vm.gantiPassword(lama, baru, ulangi) { gantiSandi = false } },
            onBatal = { gantiSandi = false },
        )
    }
}

@Composable
private fun DialogGantiPassword(menyimpan: Boolean, onSimpan: (String, String, String) -> Unit, onBatal: () -> Unit) {
    var lama by remember { mutableStateOf("") }
    var baru by remember { mutableStateOf("") }
    var ulangi by remember { mutableStateOf("") }
    val beda = ulangi.isNotEmpty() && ulangi != baru

    DialogKonfirmasi(
        judul = "Ganti password",
        isi = null,
        teksYa = if (menyimpan) "Menyimpan…" else "Simpan",
        onYa = { if (!menyimpan) onSimpan(lama, baru, ulangi) },
        onBatal = onBatal,
        tambahan = {
            IsianSandi("Password lama", lama, { lama = it }, imeAction = ImeAction.Next)
            IsianSandi("Password baru", baru, { baru = it }, imeAction = ImeAction.Next)
            IsianSandi("Ulangi password baru", ulangi, { ulangi = it }, onSelesai = { if (!menyimpan) onSimpan(lama, baru, ulangi) })
            if (beda) Text("Password baru belum sama", style = MaterialTheme.typography.bodyMedium, color = Bahaya)
        },
    )
}

