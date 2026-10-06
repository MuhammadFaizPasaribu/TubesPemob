@file:OptIn(ExperimentalMaterial3Api::class)

package com.kensato.stokobat.ui.masuk

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kensato.stokobat.domain.Keamanan
import com.kensato.stokobat.ui.*
import com.kensato.stokobat.ui.theme.*
import com.kensato.stokobat.util.Info
import com.kensato.stokobat.util.Sesi
import com.kensato.stokobat.util.VmDasar
import com.kensato.stokobat.util.Waktu
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MasukVm : VmDasar() {
    var username by mutableStateOf("")
        private set
    var password by mutableStateOf("")
        private set
    var pesanSalah by mutableStateOf<String?>(null)
        private set
    var memproses by mutableStateOf(false)
        private set

    var sisaDetik by mutableIntStateOf(0)
        private set
    private var hitungMundur: Job? = null

    val bisaMasuk: Boolean get() = username.isNotBlank() && password.isNotEmpty() && !memproses && sisaDetik == 0

    fun ubahUsername(teks: String) {
        username = teks.filterNot { it.isWhitespace() }.take(Keamanan.USERNAME_MAKS)
        pesanSalah = null
        perbaruiKunci()
    }

    fun ubahPassword(teks: String) {
        password = teks.take(Keamanan.PASSWORD_MAKS)
        pesanSalah = null
    }

    fun masuk() {
        if (!bisaMasuk) return
        memproses = true
        pesanSalah = null
        val u = username
        val sandi = password
        viewModelScope.launch {
            try {
                val hasil = repo.masuk(u, sandi)
                username = ""
                password = ""
                Sesi.masuk(hasil)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                pesanSalah = e.message ?: "Gagal masuk"
                password = ""
                perbaruiKunci()
            } finally {
                memproses = false
            }
        }
    }

    private fun perbaruiKunci() {
        hitungMundur?.cancel()
        hitungMundur = null
        val batas = repo.terkunciSampai(username)
        if (batas <= Waktu.sekarang()) {
            sisaDetik = 0
            return
        }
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
}

@Composable
fun LayarMasuk(vm: MasukVm = viewModel()) {
    val fokus = LocalFocusManager.current
    val kirim = {
        fokus.clearFocus()
        vm.masuk()
    }

    Scaffold(
        containerColor = Kertas,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(LocalSnackbar.current) },
    ) { p ->
        Column(
            Modifier.fillMaxSize().padding(p).imePadding().navigationBarsPadding().verticalScroll(rememberScrollState()),
        ) {
            Row(
                Modifier.fillMaxWidth().background(WarnaPeran.Netral.kepala).statusBarsPadding().padding(horizontal = Jarak.tepi, vertical = Jarak.isian),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(48.dp).clip(MaterialTheme.shapes.small).background(Color.White.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Inventory2, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                }
                Spacer(Modifier.width(Jarak.sedang))
                Column(Modifier.weight(1f)) {
                    Text(Info.NAMA_APLIKASI, style = MaterialTheme.typography.titleLarge, color = Color.White)
                    Text("${Info.GUDANG} ${Info.NAMA_RS}", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.85f))
                }
            }

            Column(
                Modifier.fillMaxWidth().padding(Jarak.isiLayar),
                verticalArrangement = Arrangement.spacedBy(Jarak.sedang),
            ) {
                Text("Masuk", style = MaterialTheme.typography.titleLarge, color = Tinta)
                Isian(
                    "Username", vm.username, vm::ubahUsername,
                    jenis = JenisIsian.POLOS, ikon = Icons.Filled.Person, enabled = !vm.memproses, imeAction = ImeAction.Next,
                )
                IsianSandi("Password", vm.password, vm::ubahPassword, enabled = !vm.memproses, onSelesai = kirim)
                vm.pesanSalah?.let { KotakPesan(it, Nada.BAHAYA) }
                TombolUtama(
                    when {
                        vm.memproses -> "Memeriksa…"
                        vm.sisaDetik > 0 -> "Coba lagi dalam ${vm.sisaDetik} detik"
                        else -> "Masuk"
                    },
                    kirim, enabled = vm.bisaMasuk, ikon = Icons.AutoMirrored.Filled.Login,
                )
            }
        }
    }
}
