@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.kensato.stokobat.ui.beranda

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kensato.stokobat.data.DokumenRingkas
import com.kensato.stokobat.data.InfoStok
import com.kensato.stokobat.data.Pengguna
import com.kensato.stokobat.data.PermintaanRingkas
import com.kensato.stokobat.domain.Izin
import com.kensato.stokobat.domain.Peran
import com.kensato.stokobat.domain.StatusDokumen
import com.kensato.stokobat.domain.StatusPermintaan
import com.kensato.stokobat.ui.*
import com.kensato.stokobat.ui.dokumen.KartuDokumen
import com.kensato.stokobat.ui.dokumen.SaringStatus
import com.kensato.stokobat.ui.permintaan.KartuPermintaan
import com.kensato.stokobat.ui.stok.FilterStok
import com.kensato.stokobat.ui.theme.*
import com.kensato.stokobat.util.Fmt
import com.kensato.stokobat.util.Sesi
import com.kensato.stokobat.util.VmDasar
import com.kensato.stokobat.util.Waktu
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn

class BerandaVm : VmDasar() {
    val stok = repo.ringkasanStok()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val dokumen = repo.semuaDokumen()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val permintaan = repo.semuaPermintaan()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

private data class Peringatan(val jumlah: Int, val teks: String, val nada: Nada, val tujuan: String)

private data class Ubin(val jumlah: Int, val label: String, val warna: Color, val tujuan: String)

private fun ubinStok(stok: List<InfoStok>, f: FilterStok, label: String, warna: Color): Ubin {
    val n = f.hitung(stok)
    return Ubin(n, label, if (n > 0) warna else Tinta, "stok?filter=${f.name}")
}

@Composable
fun LayarBeranda(buka: (String) -> Unit, vm: BerandaVm = viewModel()) {
    val stok by vm.stok.collectAsStateWithLifecycle()
    val dokumen by vm.dokumen.collectAsStateWithLifecycle()
    val permintaan by vm.permintaan.collectAsStateWithLifecycle()
    val saya = Sesi.pengguna.collectAsStateWithLifecycle().value ?: return
    val terbuka = permintaan.filter { it.permintaan.status in StatusPermintaan.AKTIF }

    LayarDasar(
        judul = "Halo, " + saya.nama.removePrefix("apt. ").substringBefore(" "),
        subjudul = Fmt.tanggalPanjang(Waktu.hariIni()),
    ) { p ->
        Column(
            Modifier.isiLayar(p).verticalScroll(rememberScrollState()).padding(Jarak.isiLayar),
        ) {
            KartuLevel(saya)
            when (saya.peran) {
                Peran.KEPALA -> BerandaKepala(saya, stok, dokumen, terbuka, buka)
                Peran.APOTEKER -> BerandaApoteker(saya, stok, dokumen, buka)
                else -> BerandaPetugas(saya, stok, dokumen, terbuka, buka)
            }
        }
    }
}

@Composable
private fun KartuLevel(saya: Pengguna) {
    Kartu {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AvatarPeran(saya.nama, saya.peran, ukuran = 48.dp)
            Spacer(Modifier.width(Jarak.sedang))
            Column(Modifier.weight(1f)) {
                Text(saya.nama, style = MaterialTheme.typography.titleMedium, color = Tinta)
                Text(saya.jabatan, style = MaterialTheme.typography.bodyMedium, color = TintaRedup)
            }
        }
    }
}

@Composable
private fun BerandaPetugas(
    saya: Pengguna, stok: List<InfoStok>, dokumen: List<DokumenRingkas>, permintaan: List<PermintaanRingkas>, buka: (String) -> Unit,
) {
    val milikSaya = dokumen.filter { it.dokumen.dibuatOleh == saya.id }
    val menunggu = milikSaya.count { it.dokumen.status in StatusDokumen.BELUM_FINAL }
    val ditolak = milikSaya.count { it.dokumen.status == StatusDokumen.DITOLAK }

    JudulBeranda("Ringkasan hari ini")
    BarisUbin(
        listOf(
            Ubin(menunggu, "Menunggu persetujuan", if (menunggu > 0) Waspada else Tinta, "riwayat?saring=${SaringStatus.MENUNGGU.name}"),
            ubinStok(stok, FilterStok.HABIS_ATAU_KEDALUWARSA, "Habis atau kedaluwarsa", Bahaya),
            ubinStok(stok, FilterStok.MENIPIS_ATAU_ED3, "Menipis atau ED dekat", Waspada),
        ),
        buka,
    )

    if (permintaan.isNotEmpty()) {
        JudulBeranda("Permintaan dari kepala instalasi")
        AwalDaftar()
        permintaan.take(3).forEach { r ->
            KartuPermintaan(r, onClick = { buka("permintaan") }) {
                if (r.permintaan.status == StatusPermintaan.TERBUKA) {
                    TombolUtama("Terima obat ini", { buka("terima/${r.permintaan.id}") }, ikon = Icons.Filled.MoveToInbox)
                }
            }
        }
        if (permintaan.size > 3) {
            Spacer(Modifier.height(12.dp))
            TombolKedua("Lihat semua (${permintaan.size})", { buka("permintaan") })
        }
    }

    JudulBeranda("Pekerjaan hari ini")
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.height(IntrinsicSize.Min)) {
        AksiBesar("Terima obat", "Barang datang dari PBF", Icons.Filled.MoveToInbox, { buka("terima") }, utama = true, modifier = Modifier.weight(1f).fillMaxHeight())
        AksiBesar("Keluarkan obat", "Ke ruangan, retur, atau musnah", Icons.Filled.LocalShipping, { buka("keluar") }, utama = false, modifier = Modifier.weight(1f).fillMaxHeight())
    }
    Spacer(Modifier.height(12.dp))
    TombolKedua("Stok opname: hitung fisik di rak", { buka("opname") }, ikon = Icons.Filled.Checklist)

    val tambahan = buildList {
        if (ditolak > 0) add(Peringatan(ditolak, "dokumen Anda ditolak", Nada.BAHAYA, "riwayat?saring=${SaringStatus.DITOLAK.name}"))
    }
    PerluPerhatian(stok, tambahan, buka)
}

@Composable
private fun BerandaApoteker(saya: Pengguna, stok: List<InfoStok>, dokumen: List<DokumenRingkas>, buka: (String) -> Unit) {
    val antrean = dokumen
        .filter { Izin.bolehPutuskan(saya.peran, it.dokumen.status) }
        .sortedBy { it.dokumen.waktuDibuat }
    val diKepala = dokumen.count { it.dokumen.status == StatusDokumen.DITERUSKAN }

    JudulBeranda("Ringkasan hari ini")
    BarisUbin(
        listOf(
            Ubin(antrean.size, "Perlu Anda periksa", if (antrean.isNotEmpty()) Waspada else Tinta, "verifikasi"),
            Ubin(diKepala, "Sudah diteruskan ke kepala", Tinta, "riwayat?saring=${SaringStatus.DI_KEPALA.name}"),
            ubinStok(stok, FilterStok.KEDALUWARSA_ATAU_ED3, "Kedaluwarsa atau ED dekat", Bahaya),
        ),
        buka,
    )

    AntreanDokumen("Antrean pemeriksaan", antrean, "Tidak ada dokumen yang perlu diperiksa.", "verifikasi", buka)
    PerluPerhatian(stok, emptyList(), buka)
}

@Composable
private fun BerandaKepala(
    saya: Pengguna, stok: List<InfoStok>, dokumen: List<DokumenRingkas>, permintaan: List<PermintaanRingkas>, buka: (String) -> Unit,
) {
    val perluSaya = dokumen.filter { Izin.bolehPutuskan(saya.peran, it.dokumen.status) }.sortedBy { it.dokumen.waktuDibuat }
    val diApoteker = dokumen.count { it.dokumen.status == StatusDokumen.MENUNGGU }

    JudulBeranda("Ringkasan hari ini")
    BarisUbin(
        listOf(
            Ubin(perluSaya.size, "Perlu persetujuan Anda", if (perluSaya.isNotEmpty()) Waspada else Tinta, "verifikasi"),
            Ubin(diApoteker, "Masih diperiksa apoteker", Tinta, "riwayat?saring=${SaringStatus.DI_APOTEKER.name}"),
            ubinStok(stok, FilterStok.HABIS_ATAU_KEDALUWARSA, "Habis atau kedaluwarsa", Bahaya),
        ),
        buka,
    )

    AntreanDokumen("Perlu persetujuan Anda", perluSaya, "Tidak ada dokumen yang perlu disetujui.", "verifikasi", buka)

    JudulBeranda("Permintaan obat ke petugas")
    if (permintaan.isEmpty()) {
        KotakPesan("Tidak ada permintaan terbuka.", Nada.BERHASIL)
    } else {
        AwalDaftar()
        permintaan.take(3).forEach { r -> KartuPermintaan(r, onClick = { buka("permintaan") }) }
    }
    Spacer(Modifier.height(12.dp))
    TombolKedua("Buat permintaan obat", { buka("permintaan") }, ikon = Icons.Filled.AddShoppingCart)

    JudulBeranda("Pantau dan kelola")
    AwalDaftar()
    TombolMenu("Semua dokumen", Icons.AutoMirrored.Filled.ReceiptLong, { buka("riwayat") })
    TombolMenu("Jejak audit", Icons.Filled.ManageSearch, { buka("audit") })
    TombolMenu("Kelola pengguna", Icons.Filled.ManageAccounts, { buka("pengguna") })
    TombolMenu("Master data", Icons.Filled.Settings, { buka("master") })

    PerluPerhatian(stok, emptyList(), buka)
}

@Composable
private fun JudulBeranda(teks: String) {
    Spacer(Modifier.height(Jarak.bagian))
    Text(teks, style = MaterialTheme.typography.titleLarge, color = Tinta)
    Spacer(Modifier.height(Jarak.kecil))
}

@Composable
private fun BarisUbin(ubin: List<Ubin>, buka: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.height(IntrinsicSize.Min)) {
        ubin.forEach { u -> UbinAngka(u.jumlah, u.label, u.warna, { buka(u.tujuan) }, Modifier.weight(1f).fillMaxHeight()) }
    }
}

@Composable
private fun AntreanDokumen(judul: String, daftar: List<DokumenRingkas>, teksKosong: String, ruteSemua: String, buka: (String) -> Unit) {
    JudulBeranda(judul)
    if (daftar.isEmpty()) {
        KotakPesan(teksKosong, Nada.BERHASIL)
    } else {
        AwalDaftar()
        daftar.take(3).forEach { r -> KartuDokumen(r, buatanSaya = false) { buka("dokumen/${r.dokumen.id}") } }
        if (daftar.size > 3) {
            Spacer(Modifier.height(12.dp))
            TombolKedua("Lihat semua (${daftar.size})", { buka(ruteSemua) })
        }
    }
}

@Composable
private fun PerluPerhatian(stok: List<InfoStok>, tambahan: List<Peringatan>, buka: (String) -> Unit) {
    fun baris(f: FilterStok, teks: String, nada: Nada) = Peringatan(f.hitung(stok), teks, nada, "stok?filter=${f.name}")
    val daftar = tambahan + listOf(
        baris(FilterStok.KOSONG, "obat stoknya habis", Nada.BAHAYA),
        baris(FilterStok.KEDALUWARSA, "obat punya batch kedaluwarsa", Nada.BAHAYA),
        baris(FilterStok.ED3, "obat ED-nya kurang dari 3 bulan", Nada.PERINGATAN),
        baris(FilterStok.MENIPIS, "obat di bawah stok minimum", Nada.PERINGATAN),
        baris(FilterStok.ED6, "obat ED-nya 3 sampai 6 bulan lagi", Nada.INFO),
        baris(FilterStok.DIAM, "obat tidak keluar 3 bulan (death stock)", Nada.INFO),
    ).filter { it.jumlah > 0 }

    JudulBeranda("Perlu perhatian")
    if (daftar.isEmpty()) {
        Row(Modifier.padding(vertical = Jarak.sedang), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = Aksen)
            Spacer(Modifier.width(12.dp))
            Text("Stok aman.", style = MaterialTheme.typography.bodyLarge, color = Tinta)
        }
    } else {
        AwalDaftar()
        daftar.forEach { BarisPeringatan(it.jumlah, it.teks, it.nada, onClick = { buka(it.tujuan) }) }
    }
}

@Composable
private fun UbinAngka(jumlah: Int, label: String, warna: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(onClick = onClick, modifier = modifier, shape = MaterialTheme.shapes.small, color = Permukaan) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("$jumlah", style = Angka.sedang, color = warna)
            Text(label, style = MaterialTheme.typography.bodyMedium, color = TintaRedup)
        }
    }
}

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
