@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.kensato.stokobat.ui.master

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kensato.stokobat.data.Obat
import com.kensato.stokobat.data.Pbf
import com.kensato.stokobat.data.Ruangan
import com.kensato.stokobat.data.kemasan
import com.kensato.stokobat.data.namaTampil
import com.kensato.stokobat.domain.Golongan
import com.kensato.stokobat.domain.Gs1
import com.kensato.stokobat.domain.Kemasan
import com.kensato.stokobat.ui.*
import com.kensato.stokobat.ui.theme.*
import com.kensato.stokobat.util.Pesan
import com.kensato.stokobat.util.Sesi
import com.kensato.stokobat.util.VmDasar
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn

/** Isian form obat. Angka disimpan sebagai teks dulu supaya mudah diketik. */
data class FormObat(
    val id: Long = 0,
    val kode: String = "",
    val nama: String = "",
    val namaTallMan: String = "",
    val bentuk: String = "",
    val kekuatan: String = "",
    val golongan: String = Golongan.KERAS,
    val kecil: String = "",
    val tengah: String = "",
    val isiTengah: String = "",
    val besar: String = "",
    val isiBesar: String = "",          // 1 besar berisi berapa tengah (atau berapa kecil kalau tidak ada tengah)
    val stokMin: String = "",
    val stokMaks: String = "",
    val highAlert: Boolean = false,
    val lasa: Boolean = false,
    val suhu: String = "Suhu ruang, di bawah 30°C",
    val gtin: String = "",
    val nie: String = "",
    val aktif: Boolean = true,
) {
    private val adaTengah: Boolean get() = tengah.isNotBlank()

    fun keObat(): Obat {
        val isiT = if (adaTengah) isiTengah.toIntOrNull() ?: 0 else 0
        val nBesar = isiBesar.toIntOrNull() ?: 0
        return Obat(
            id = id, kode = kode, nama = nama, namaTallMan = namaTallMan.ifBlank { null },
            bentuk = bentuk, kekuatan = kekuatan, golongan = golongan,
            satuanKecil = kecil, satuanTengah = tengah.ifBlank { null }, isiTengah = isiT,
            satuanBesar = besar.ifBlank { null },
            isiBesar = if (besar.isBlank()) 0 else if (adaTengah) nBesar * isiT else nBesar,
            stokMin = stokMin.toIntOrNull() ?: 0, stokMaks = stokMaks.toIntOrNull() ?: 0,
            highAlert = highAlert, lasa = lasa, suhuSimpan = suhu,
            gtin = gtin.ifBlank { null }, nie = nie.ifBlank { null }, aktif = aktif,
        )
    }

    val kemasan: Kemasan get() = keObat().kemasan

    companion object {
        fun dari(o: Obat) = FormObat(
            id = o.id, kode = o.kode, nama = o.nama, namaTallMan = o.namaTallMan.orEmpty(),
            bentuk = o.bentuk, kekuatan = o.kekuatan, golongan = o.golongan,
            kecil = o.satuanKecil, tengah = o.satuanTengah.orEmpty(),
            isiTengah = if (o.isiTengah > 0) o.isiTengah.toString() else "",
            besar = o.satuanBesar.orEmpty(),
            isiBesar = when {
                o.isiBesar <= 0 -> ""
                o.satuanTengah != null && o.isiTengah > 0 -> (o.isiBesar / o.isiTengah).toString()
                else -> o.isiBesar.toString()
            },
            stokMin = o.stokMin.toString(), stokMaks = o.stokMaks.toString(),
            highAlert = o.highAlert, lasa = o.lasa, suhu = o.suhuSimpan,
            gtin = o.gtin.orEmpty(), nie = o.nie.orEmpty(), aktif = o.aktif,
        )
    }
}

class MasterVm : VmDasar() {
    val obat = repo.semuaObat().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val pbf = repo.semuaPbf().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val ruangan = repo.semuaRuangan().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    var form by mutableStateOf<FormObat?>(null)
    var menyimpan by mutableStateOf(false)
        private set

    /** Form dimuat sekali, jadi isian tidak tertimpa saat database berubah. */
    fun muatForm(id: Long) {
        if (form?.id == id && form != null) return
        if (id == 0L) { form = FormObat(); return }
        jalankan({ repo.obat(id).first() }) { o -> form = o?.let { FormObat.dari(it) } }
    }

    fun simpanObat(selesai: () -> Unit) {
        val f = form ?: return
        if (menyimpan) return
        menyimpan = true
        jalankan({ repo.simpanObat(f.keObat(), Sesi.aktif) }, akhir = { menyimpan = false }) { Pesan.kirim(it); form = null; selesai() }
    }

    fun simpanPbf(p: Pbf, selesai: () -> Unit) = jalankan({ repo.simpanPbf(p, Sesi.aktif) }) { Pesan.kirim(it); selesai() }
    fun simpanRuangan(r: Ruangan, selesai: () -> Unit) = jalankan({ repo.simpanRuangan(r, Sesi.aktif) }) { Pesan.kirim(it); selesai() }
}

/** Master data: obat, PBF, dan ruangan. Hanya apoteker yang bisa menyimpan perubahan. */
@Composable
fun LayarMaster(onKembali: () -> Unit, onObat: (Long) -> Unit, vm: MasterVm = viewModel()) {
    var tab by rememberSaveable { mutableStateOf(0) }
    LayarDasar(
        judul = "Master data",
        subjudul = "Setiap perubahan tercatat di jejak audit",
        onKembali = onKembali,
        tabs = listOf(TabMenu("Obat", Icons.Filled.Medication), TabMenu("PBF", Icons.Filled.Storefront), TabMenu("Ruangan", Icons.Filled.MeetingRoom)),
        tabAktif = tab,
        onTab = { tab = it },
    ) { p ->
        Box(Modifier.isiLayar(p)) {
            when (tab) {
                0 -> TabObat(vm, onObat)
                1 -> TabPbf(vm)
                else -> TabRuangan(vm)
            }
        }
    }
}

@Composable
private fun TabObat(vm: MasterVm, onObat: (Long) -> Unit) {
    val daftar by vm.obat.collectAsStateWithLifecycle()
    var cari by rememberSaveable { mutableStateOf("") }
    var saring by rememberSaveable { mutableStateOf(SaringObat()) }
    var bukaSaring by remember { mutableStateOf(false) }
    val dicari = daftar.orEmpty().filter { cari.isBlank() || it.nama.contains(cari.trim(), true) || it.kode.contains(cari.trim(), true) }
    val tersaring = dicari.filter { saring.cocok(it) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = Jarak.tepi, vertical = Jarak.sedang)) {
        item { TombolUtama("Tambah obat baru", { onObat(0L) }, ikon = Icons.Filled.Add) }
        item { Spacer(Modifier.height(Jarak.isian)) }
        item { Isian("Cari nama atau kode obat", cari, { cari = it }, ikon = Icons.Filled.Search) }
        item {
            Box(Modifier.padding(top = Jarak.sedang, bottom = Jarak.kecil)) {
                BarisSaring(saring, tersaring.size, onBuka = { bukaSaring = true }, onUbah = { saring = it })
            }
        }
        items(tersaring, key = { it.id }) { o ->
            BarisDaftar(onClick = { onObat(o.id) }, latar = if (o.aktif) Color.Transparent else Redam) {
                NamaObat(o.namaTampil, o.kekuatan, "${o.kode}, ${o.kemasan.keterangan()}", o.lasa, o.highAlert, o.golongan)
                if (!o.aktif) LabelKecil("Nonaktif", Redam, Tinta, Icons.Filled.Block)
            }
        }
    }
    if (bukaSaring) {
        LembarSaring(
            awal = saring,
            bentukTersedia = daftar.orEmpty().map { it.bentuk }.distinct().sorted(),
            denganStatus = false,
            jumlah = { d -> dicari.count { d.cocok(it) } },
            onTerapkan = { saring = it; bukaSaring = false },
            onTutup = { bukaSaring = false },
        )
    }
}

@Composable
private fun TabPbf(vm: MasterVm) {
    val daftar by vm.pbf.collectAsStateWithLifecycle()
    var ubah by remember { mutableStateOf<Pbf?>(null) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = Jarak.tepi, vertical = Jarak.sedang)) {
        item { TombolUtama("Tambah PBF", { ubah = Pbf(nama = "") }, ikon = Icons.Filled.Add, modifier = Modifier.padding(bottom = Jarak.kecil)) }
        items(daftar, key = { it.id }) { p ->
            BarisDaftar(onClick = { ubah = p }, latar = if (p.aktif) Color.Transparent else Redam) {
                Text(p.nama, style = MaterialTheme.typography.titleMedium, color = Tinta)
                if (p.alamat.isNotBlank()) Text(p.alamat, style = MaterialTheme.typography.bodyMedium, color = TintaRedup)
                if (!p.aktif) LabelKecil("Nonaktif", Redam, Tinta, Icons.Filled.Block)
            }
        }
    }
    ubah?.let { awal ->
        var nama by remember(awal) { mutableStateOf(awal.nama) }
        var alamat by remember(awal) { mutableStateOf(awal.alamat) }
        var telepon by remember(awal) { mutableStateOf(awal.telepon) }
        var aktif by remember(awal) { mutableStateOf(awal.aktif) }
        DialogKonfirmasi(
            judul = if (awal.id == 0L) "Tambah PBF" else "Ubah PBF",
            isi = "Pedagang Besar Farmasi pemasok obat.",
            teksYa = "Simpan",
            onYa = { vm.simpanPbf(awal.copy(nama = nama, alamat = alamat, telepon = telepon, aktif = aktif)) { ubah = null } },
            onBatal = { ubah = null },
            tambahan = {
                Isian("Nama PBF", nama, { nama = it })
                Isian("Alamat", alamat, { alamat = it })
                Isian("Telepon", telepon, { telepon = it }, jenis = JenisIsian.ANGKA)
                BarisCentang("Masih aktif dipakai", aktif, { aktif = it })
            },
        )
    }
}

@Composable
private fun TabRuangan(vm: MasterVm) {
    val daftar by vm.ruangan.collectAsStateWithLifecycle()
    var ubah by remember { mutableStateOf<Ruangan?>(null) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = Jarak.tepi, vertical = Jarak.sedang)) {
        item { TombolUtama("Tambah ruangan", { ubah = Ruangan(nama = "") }, ikon = Icons.Filled.Add, modifier = Modifier.padding(bottom = Jarak.kecil)) }
        items(daftar, key = { it.id }) { r ->
            BarisDaftar(onClick = { ubah = r }, latar = if (r.aktif) Color.Transparent else Redam) {
                Text(r.nama, style = MaterialTheme.typography.titleMedium, color = Tinta)
                if (!r.aktif) LabelKecil("Nonaktif", Redam, Tinta, Icons.Filled.Block)
            }
        }
    }
    ubah?.let { awal ->
        var nama by remember(awal) { mutableStateOf(awal.nama) }
        var aktif by remember(awal) { mutableStateOf(awal.aktif) }
        DialogKonfirmasi(
            judul = if (awal.id == 0L) "Tambah ruangan" else "Ubah ruangan",
            isi = "Ruangan atau depo yang meminta obat dari gudang.",
            teksYa = "Simpan",
            onYa = { vm.simpanRuangan(awal.copy(nama = nama, aktif = aktif)) { ubah = null } },
            onBatal = { ubah = null },
            tambahan = {
                Isian("Nama ruangan", nama, { nama = it })
                BarisCentang("Masih aktif dipakai", aktif, { aktif = it })
            },
        )
    }
}

/** Form tambah/ubah obat. Pertanyaan kemasan dibuat seperti bahasa sehari-hari. */
@Composable
fun LayarFormObat(obatId: Long, onKembali: () -> Unit, vm: MasterVm = viewModel()) {
    LaunchedEffect(obatId) { vm.muatForm(obatId) }
    val f = vm.form
    val pindai = rememberPemindai { teks ->
        val gtin = Gs1.baca(teks)?.gtin
        val sekarang = vm.form
        if (gtin == null || sekarang == null) Pesan.kirim("Barcode tidak berisi kode produk") else vm.form = sekarang.copy(gtin = gtin)
    }

    LayarDasar(
        judul = if (obatId == 0L) "Tambah obat" else "Ubah obat",
        subjudul = "Master obat",
        onKembali = { vm.form = null; onKembali() },
        bawah = {
            TombolUtama(
                if (vm.menyimpan) "Menyimpan…" else "Simpan", { vm.simpanObat(onKembali) },
                enabled = f != null && !vm.menyimpan, ikon = Icons.Filled.Save,
            )
        },
    ) { p ->
        if (f == null) {
            Box(Modifier.isiLayar(p)) { BarisMemuat("Memuat…") }
            return@LayarDasar
        }
        fun ubah(baru: FormObat) { vm.form = baru }
        Column(
            Modifier.isiLayar(p).verticalScroll(rememberScrollState()).padding(horizontal = Jarak.tepi, vertical = Jarak.sedang),
            verticalArrangement = Arrangement.spacedBy(Jarak.isian),
        ) {
            Kartu(judul = "Identitas obat") {
                Isian("Kode obat", f.kode, { ubah(f.copy(kode = it.uppercase())) }, jenis = JenisIsian.KODE, keterangan = "Contoh OB017")
                Isian("Nama obat (generik)", f.nama, { ubah(f.copy(nama = it)) })
                Isian(
                    "Kekuatan", f.kekuatan, { ubah(f.copy(kekuatan = it)) },
                    keterangan = "Contoh 500 mg, 15 mg/5 mL, 1 g",
                )
                Isian("Bentuk sediaan", f.bentuk, { ubah(f.copy(bentuk = it)) }, keterangan = "Contoh Tablet, Kapsul, Sirup 60 mL")
                Pilihan("Golongan", Golongan.SEMUA, f.golongan, { Golongan.label(it) }, { ubah(f.copy(golongan = it)) })
            }
            Kartu(judul = "Kemasan") {
                Isian("Satuan terkecil", f.kecil, { ubah(f.copy(kecil = it.lowercase())) }, keterangan = "Contoh tablet, kapsul, botol, vial")
                Isian("Satuan tengah (jika ada)", f.tengah, { ubah(f.copy(tengah = it.lowercase())) }, keterangan = "Contoh strip atau blister. Kosongkan kalau tidak ada")
                if (f.tengah.isNotBlank()) {
                    Isian("1 ${f.tengah} berisi berapa ${f.kecil.ifBlank { "satuan terkecil" }}?", f.isiTengah, { ubah(f.copy(isiTengah = it.filter(Char::isDigit))) }, jenis = JenisIsian.ANGKA)
                }
                Isian("Satuan besar (jika ada)", f.besar, { ubah(f.copy(besar = it.lowercase())) }, keterangan = "Contoh dus, box, karton")
                if (f.besar.isNotBlank()) {
                    val isiApa = f.tengah.ifBlank { f.kecil.ifBlank { "satuan terkecil" } }
                    Isian("1 ${f.besar} berisi berapa $isiApa?", f.isiBesar, { ubah(f.copy(isiBesar = it.filter(Char::isDigit))) }, jenis = JenisIsian.ANGKA)
                }
                if (f.kecil.isNotBlank()) KotakPesan(f.kemasan.keterangan(), Nada.INFO, judul = "Hasilnya")
                if (f.id != 0L) {
                    Text(
                        "Stok disimpan dalam satuan terkecil, jadi mengubah isi kemasan tidak mengubah jumlah stok. Perubahan ini tercatat di jejak audit.",
                        style = MaterialTheme.typography.bodyMedium, color = TintaRedup,
                    )
                }
            }
            Kartu(judul = "Batas stok (dalam ${f.kecil.ifBlank { "satuan terkecil" }})") {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Isian("Minimum", f.stokMin, { ubah(f.copy(stokMin = it.filter(Char::isDigit))) }, Modifier.weight(1f), jenis = JenisIsian.ANGKA)
                    Isian("Maksimum", f.stokMaks, { ubah(f.copy(stokMaks = it.filter(Char::isDigit))) }, Modifier.weight(1f), jenis = JenisIsian.ANGKA)
                }
                Text("Di bawah minimum muncul peringatan \"segera pesan\" di beranda.", style = MaterialTheme.typography.bodyMedium, color = TintaRedup)
            }
            Kartu(judul = "Keamanan obat") {
                BarisCentang("High alert", f.highAlert, { ubah(f.copy(highAlert = it)) }, keterangan = "Obat yang berisiko tinggi kalau salah, misalnya insulin dan elektrolit pekat")
                BarisCentang("LASA (nama atau rupa mirip)", f.lasa, { ubah(f.copy(lasa = it)) }, keterangan = "Look-alike sound-alike, perlu diberi tanda khusus")
                if (f.lasa) {
                    Isian(
                        "Nama tall man (jika ada)", f.namaTallMan, { ubah(f.copy(namaTallMan = it)) },
                        keterangan = "Huruf besar di bagian yang berbeda, contoh cefTRIAXone",
                    )
                }
                Isian("Cara simpan", f.suhu, { ubah(f.copy(suhu = it)) }, satuBaris = false)
            }
            Kartu(judul = "Barcode dan izin edar") {
                Isian("GTIN (angka barcode, jika ada)", f.gtin, { ubah(f.copy(gtin = it.filter(Char::isDigit))) }, jenis = JenisIsian.ANGKA)
                TombolKedua("Isi GTIN dengan memindai kemasan", pindai, ikon = Icons.Filled.QrCodeScanner)
                Isian("Nomor izin edar (NIE, jika ada)", f.nie, { ubah(f.copy(nie = it.uppercase())) }, jenis = JenisIsian.KODE)
            }
            if (f.id != 0L) {
                Kartu {
                    BarisCentang("Obat masih aktif", f.aktif, { ubah(f.copy(aktif = it)) }, keterangan = "Obat nonaktif tidak muncul di pilihan terima dan keluarkan")
                }
            }
        }
    }
}
