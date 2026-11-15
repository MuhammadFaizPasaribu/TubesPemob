@file:OptIn(ExperimentalMaterial3Api::class)

package com.kensato.stokobat.ui.pengguna

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kensato.stokobat.data.IsiPengguna
import com.kensato.stokobat.data.Pengguna
import com.kensato.stokobat.data.SetelahSerah
import com.kensato.stokobat.data.akun
import com.kensato.stokobat.domain.AturanAkun
import com.kensato.stokobat.domain.Keamanan
import com.kensato.stokobat.domain.Peran
import com.kensato.stokobat.ui.*
import com.kensato.stokobat.ui.theme.*
import com.kensato.stokobat.util.Pesan
import com.kensato.stokobat.util.Sesi
import com.kensato.stokobat.util.VmDasar
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn

class PenggunaVm : VmDasar() {
    val daftar = repo.semuaPengguna().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    var menyimpan by mutableStateOf(false)
        private set

    fun simpan(isi: IsiPengguna, selesai: () -> Unit) {
        if (menyimpan) return
        menyimpan = true
        val saya = Sesi.aktif
        jalankan({
            val pesan = repo.simpanPengguna(isi, saya)
            if (isi.id == saya.id) Sesi.perbarui(repo.akun(saya.id))
            pesan
        }, akhir = { menyimpan = false }) { Pesan.kirim(it); selesai() }
    }

    fun serahkan(target: Pengguna, password: String, setelah: SetelahSerah, selesai: () -> Unit) {
        if (menyimpan) return
        menyimpan = true
        val saya = Sesi.aktif
        jalankan({
            val pesan = repo.serahkanKetua(target.id, password, setelah, saya)
            Sesi.perbarui(repo.akun(saya.id))
            pesan
        }, akhir = { menyimpan = false }) { Pesan.kirim(it); selesai() }
    }
}

private fun labelKepala(u: Pengguna): String? = when {
    u.peran != Peran.KEPALA -> null
    u.ketua -> "Ketua"
    else -> "Wakil"
}

@Composable
fun LayarPengguna(onKembali: () -> Unit, vm: PenggunaVm = viewModel()) {
    val daftar by vm.daftar.collectAsStateWithLifecycle()
    val saya = Sesi.pengguna.collectAsStateWithLifecycle().value ?: return
    var form by remember { mutableStateOf<IsiPengguna?>(null) }
    var serah by remember { mutableStateOf<Pengguna?>(null) }
    val pelaku = daftar?.firstOrNull { it.id == saya.id } ?: saya
    val levelBaru = AturanAkun.levelBoleh(pelaku.akun)

    LayarDasar(judul = "Kelola pengguna", onKembali = onKembali) { p ->
        LazyColumn(Modifier.isiLayar(p), contentPadding = Jarak.isiLayar) {
            if (levelBaru.isNotEmpty()) {
                item {
                    TombolUtama(
                        "Tambah pengguna",
                        {
                            form = IsiPengguna(
                                id = 0, nama = "", username = "", jabatan = "", peran = levelBaru.last(), aktif = true, passwordBaru = "",
                            )
                        },
                        ikon = Icons.Filled.PersonAdd,
                    )
                }
            }
            val d = daftar
            if (d == null) {
                item { BarisMemuat("Memuat…") }
            } else {
                Peran.SEMUA.forEach { peran ->
                    val anggota = d.filter { it.peran == peran }
                    item(key = "judul-$peran") {
                        Row(
                            Modifier.padding(top = Jarak.isian, bottom = Jarak.kecil),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TandaPeran(peran)
                            Spacer(Modifier.width(Jarak.kecil))
                            Text("${anggota.size} akun", style = MaterialTheme.typography.bodyMedium, color = TintaRedup)
                        }
                    }
                    if (anggota.isEmpty()) {
                        item(key = "kosong-$peran") {
                            Text("Belum ada akun di level ini.", style = MaterialTheme.typography.bodyLarge, color = TintaRedup)
                        }
                    } else {
                        item(key = "awal-$peran") { AwalDaftar() }
                        items(anggota, key = { it.id }) { u ->
                            val bisaDiubah = AturanAkun.bolehUbah(pelaku.akun, u.akun)
                            BarisAkun(u, diriSendiri = u.id == saya.id, bisaDiubah = bisaDiubah) {
                                form = IsiPengguna(
                                    id = u.id, nama = u.nama, username = u.username, jabatan = u.jabatan,
                                    peran = u.peran, aktif = u.aktif, passwordBaru = "",
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    form?.let { isi ->
        val target = daftar?.firstOrNull { it.id == isi.id }
        val diriSendiri = isi.id != 0L && isi.id == saya.id
        DialogPengguna(
            awal = isi,
            diriSendiri = diriSendiri,
            opsiLevel = if (diriSendiri) listOf(isi.peran) else levelBaru,
            menyimpan = vm.menyimpan,
            onSerahkan = if (target != null && AturanAkun.cekSerahKetua(pelaku.akun, target.akun) == null) {
                { form = null; serah = target }
            } else {
                null
            },
            onSimpan = { hasil -> vm.simpan(hasil) { form = null } },
            onBatal = { form = null },
        )
    }
    serah?.let { target ->
        DialogSerahKetua(
            target = target,
            menyimpan = vm.menyimpan,
            onSerahkan = { password, setelah -> vm.serahkan(target, password, setelah) { serah = null } },
            onBatal = { serah = null },
        )
    }
}

@Composable
private fun BarisAkun(u: Pengguna, diriSendiri: Boolean, bisaDiubah: Boolean, onClick: () -> Unit) {
    BarisDaftar(onClick = if (bisaDiubah) onClick else null, latar = if (u.aktif) Permukaan else Redam) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AvatarPeran(u.nama.removePrefix("apt. ").substringBefore(","), u.peran, ukuran = 48.dp)
            Spacer(Modifier.width(Jarak.sedang))
            Column(Modifier.weight(1f)) {
                Text(u.nama + if (diriSendiri) " (Anda)" else "", style = MaterialTheme.typography.titleMedium, color = Tinta)
                Text("${u.username} · ${u.jabatan}", style = MaterialTheme.typography.bodyMedium, color = TintaRedup)
            }
            if (!bisaDiubah) {
                Spacer(Modifier.width(Jarak.kecil))
                Icon(Icons.Filled.Lock, contentDescription = "Tidak bisa diubah", tint = TintaRedup)
            }
        }
        labelKepala(u)?.let { label ->
            LabelKecil(label, Aksen, if (u.ketua) Icons.Filled.Star else null)
        }
        if (!u.aktif) LabelKecil("Nonaktif, tidak bisa masuk", Bahaya, Icons.Filled.Block)
    }
}

@Composable
private fun DialogPengguna(
    awal: IsiPengguna,
    diriSendiri: Boolean,
    opsiLevel: List<String>,
    menyimpan: Boolean,
    onSerahkan: (() -> Unit)?,
    onSimpan: (IsiPengguna) -> Unit,
    onBatal: () -> Unit,
) {
    val baru = awal.id == 0L
    var nama by remember(awal.id) { mutableStateOf(awal.nama) }
    var username by remember(awal.id) { mutableStateOf(awal.username) }
    var jabatan by remember(awal.id) { mutableStateOf(awal.jabatan) }
    var peran by remember(awal.id) { mutableStateOf(awal.peran) }
    var aktif by remember(awal.id) { mutableStateOf(awal.aktif) }
    var password by remember(awal.id) { mutableStateOf("") }

    DialogKonfirmasi(
        judul = if (baru) "Tambah pengguna" else "Ubah akun",
        isi = null,
        teksYa = if (menyimpan) "Menyimpan…" else "Simpan",
        onYa = { if (!menyimpan) onSimpan(IsiPengguna(awal.id, nama, username, jabatan, peran, aktif, password)) },
        onBatal = onBatal,
        tambahan = {
            Column(
                Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Isian("Nama lengkap", nama, { nama = it }, imeAction = ImeAction.Next)
                Isian(
                    "Username", username, { teks -> username = teks.filterNot { it.isWhitespace() }.lowercase().take(Keamanan.USERNAME_MAKS) },
                    jenis = JenisIsian.POLOS, imeAction = ImeAction.Next,
                )
                Isian("Jabatan", jabatan, { jabatan = it }, imeAction = ImeAction.Next)
                Pilihan("Level", opsiLevel, peran, { Peran.label(it) }, { peran = it }, enabled = !diriSendiri && opsiLevel.size > 1)
                if (!diriSendiri) {
                    IsianSandi(if (baru) "Password awal" else "Password baru (kosongkan kalau tidak diganti)", password, { password = it })
                }
                if (!baru && !diriSendiri) {
                    BarisCentang("Akun aktif", aktif, { aktif = it })
                }
                if (onSerahkan != null) {
                    TombolKedua("Serahkan jabatan ketua", onSerahkan, ikon = Icons.Filled.SwapHoriz)
                }
            }
        },
    )
}

@Composable
private fun DialogSerahKetua(
    target: Pengguna,
    menyimpan: Boolean,
    onSerahkan: (String, SetelahSerah) -> Unit,
    onBatal: () -> Unit,
) {
    var setelah by remember(target.id) { mutableStateOf(SetelahSerah.JADI_WAKIL) }
    var password by remember(target.id) { mutableStateOf("") }

    DialogKonfirmasi(
        judul = "Serahkan jabatan ketua?",
        isi = "${target.nama} akan menjadi ketua.",
        teksYa = if (menyimpan) "Memproses…" else "Serahkan",
        warnaYa = Bahaya,
        onYa = { if (!menyimpan) onSerahkan(password, setelah) },
        onBatal = onBatal,
        tambahan = {
            Column(
                Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Akun Anda setelah ini", style = MaterialTheme.typography.titleSmall, color = Tinta)
                SetelahSerah.entries.forEach { s ->
                    KartuPilihan(dipilih = setelah == s, onPilih = { setelah = s }) {
                        Text(s.label, style = MaterialTheme.typography.bodyLarge, color = Tinta)
                    }
                }
                IsianSandi("Password Anda", password, { password = it }, onSelesai = { if (!menyimpan) onSerahkan(password, setelah) })
            }
        },
    )
}
