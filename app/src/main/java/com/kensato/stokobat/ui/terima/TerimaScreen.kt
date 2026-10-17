@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.kensato.stokobat.ui.terima

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kensato.stokobat.data.Batch
import com.kensato.stokobat.data.BatchSaldo
import com.kensato.stokobat.data.BarisTerima
import com.kensato.stokobat.data.HeaderTerima
import com.kensato.stokobat.data.Obat
import com.kensato.stokobat.data.Pbf
import com.kensato.stokobat.data.Permintaan
import com.kensato.stokobat.data.kemasan
import com.kensato.stokobat.data.namaLengkap
import com.kensato.stokobat.data.namaTampil
import com.kensato.stokobat.data.perluPerhatian
import com.kensato.stokobat.domain.CekEd
import com.kensato.stokobat.domain.Konversi
import com.kensato.stokobat.domain.StatusEd
import com.kensato.stokobat.domain.StatusPermintaan
import com.kensato.stokobat.domain.Tingkat
import com.kensato.stokobat.ui.*
import com.kensato.stokobat.ui.theme.*
import com.kensato.stokobat.util.Fmt
import com.kensato.stokobat.util.Pesan
import com.kensato.stokobat.util.Sesi
import com.kensato.stokobat.util.VmDasar
import com.kensato.stokobat.util.Waktu
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private val ALASAN_ED = listOf("Stok kosong, butuh segera", "PBF hanya punya batch ini", "Pemakaian cepat, habis sebelum ED")

data class FormTerima(
    val indeks: Int = -1,
    val obat: Obat? = null,
    val noBatch: String = "",
    val ed: Long? = null,
    val jumlah: String = "",
    val tingkat: Tingkat = Tingkat.BESAR,
    val alasanEd: String = "",
    val sesuai: Boolean = false,
    val gtinPindai: String? = null,
    val terkunci: Boolean = false,
) {
    val jumlahAngka: Int get() = jumlah.toIntOrNull() ?: 0

    fun kekurangan(tanggalTerima: Long, daftar: List<FormTerima>, edBatchLama: Long? = null): List<String> = buildList {
        val o = obat
        if (o == null) add("Pindai barcode atau pilih obat")
        if (noBatch.isBlank()) add("Isi nomor batch")
        if (ed == null) {
            add("Pilih bulan dan tahun kedaluwarsa")
        } else {
            when (CekEd.penerimaan(ed, tanggalTerima)) {
                StatusEd.DITOLAK -> add("Obat sudah kedaluwarsa, jangan diterima")
                StatusEd.PERINGATAN -> if (alasanEd.isBlank()) add("Tulis alasan menerima ED kurang dari 2 tahun")
                StatusEd.AMAN -> Unit
            }
            if (edBatchLama != null && ed != edBatchLama) add("ED berbeda dengan batch yang sudah tercatat. Periksa lagi kemasannya")
        }
        if (jumlahAngka <= 0) add("Isi jumlah yang diterima")
        if (!sesuai) add("Centang pemeriksaan fisik")
        if (o != null && daftar.withIndex().any { (i, b) ->
                i != indeks && b.obat?.id == o.id && b.noBatch.trim().equals(noBatch.trim(), ignoreCase = true)
            }
        ) add("Obat dengan batch ini sudah ada di daftar. Ubah jumlahnya saja")
    }
}

class TerimaVm : VmDasar() {
    val obat = repo.obatAktif().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val pbf = repo.semuaPbf().map { d -> d.filter { it.aktif } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val diminta = repo.semuaPermintaan()
        .map { d -> d.filter { it.permintaan.status == StatusPermintaan.TERBUKA }.map { it.obat.id }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    var langkah by mutableStateOf(0)
        private set
    var pbfId by mutableStateOf<Long?>(null)
        private set
    var fakturLama by mutableStateOf<List<String>>(emptyList())
        private set
    var noFaktur by mutableStateOf("")
    var noSp by mutableStateOf("")
    var tanggal by mutableStateOf(Waktu.hariIni())
    var catatan by mutableStateOf("")
    var yakin by mutableStateOf(false)
    val daftar = mutableStateListOf<FormTerima>()
    var form by mutableStateOf<FormTerima?>(null)
        private set
    var mengirim by mutableStateOf(false)
        private set
    var selesai by mutableStateOf<String?>(null)
        private set

    var idPermintaan by mutableStateOf<Long?>(null)
        private set
    var permintaan by mutableStateOf<Permintaan?>(null)
        private set
    var obatDiminta by mutableStateOf<Obat?>(null)
        private set
    var gagalPermintaan by mutableStateOf<String?>(null)
        private set
    private var permintaanDimuat: Long? = null

    val dariPermintaan: Boolean get() = idPermintaan != null
    val tanggalSalah: Boolean get() = tanggal > Waktu.hariIni()
    val fakturDobel: Boolean get() = noFaktur.isNotBlank() && noFaktur.trim() in fakturLama
    val headerLengkap: Boolean get() = pbfId != null && noFaktur.isNotBlank() && !tanggalSalah && !fakturDobel

    fun muatPermintaan(id: Long) {
        if (permintaanDimuat == id) return
        permintaanDimuat = id
        idPermintaan = id
        viewModelScope.launch {
            try {
                val (p, o) = repo.permintaanUntukTerima(id)
                permintaan = p
                obatDiminta = o
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                gagalPermintaan = e.message ?: "Permintaan ini tidak bisa dibuka"
            }
        }
    }

    fun pilihPbf(id: Long) {
        pbfId = id
        fakturLama = emptyList()
        jalankan({ repo.fakturPbf(id) }) { if (pbfId == id) fakturLama = it }
    }

    fun batchObat(obatId: Long): Flow<List<BatchSaldo>> = repo.batchObat(obatId)

    fun maju() {
        if (langkah < 2) langkah++
        if (langkah == 1 && dariPermintaan && daftar.isEmpty()) bukaForm()
    }

    fun mundur() { if (langkah > 0) langkah-- }

    fun bukaForm(indeks: Int = -1) {
        form = if (indeks >= 0) daftar[indeks].copy(indeks = indeks) else formAwal()
    }

    private fun formAwal(): FormTerima {
        val p = permintaan ?: return FormTerima()
        val o = obatDiminta ?: return FormTerima()
        val k = o.kemasan
        val t = k.pilihan().firstOrNull { p.jumlah % k.isi(it) == 0 } ?: Tingkat.KECIL
        return FormTerima(obat = o, jumlah = (p.jumlah / k.isi(t)).toString(), tingkat = t, terkunci = true)
    }

    fun tutupForm() { form = null }
    fun ubahForm(f: FormTerima) { form = f }

    fun ubahBatch(teks: String, ada: List<BatchSaldo>) {
        val f = form ?: return
        val no = teks.uppercase()
        val cocok = ada.firstOrNull { it.batch.noBatch.equals(no.trim(), ignoreCase = true) }
        form = f.copy(noBatch = no, ed = cocok?.batch?.ed ?: f.ed)
    }

    fun pilihBatch(b: Batch) {
        val f = form ?: return
        form = f.copy(noBatch = b.noBatch, ed = b.ed)
    }

    fun pilihObat(o: Obat) {
        val f = form ?: FormTerima()
        form = f.copy(obat = o, tingkat = o.kemasan.pilihan().first(), gtinPindai = null)
    }

    fun pindai(teks: String) = jalankan({ repo.pindai(teks) }) { h ->
        val f = form ?: formAwal()
        if (f.terkunci && f.obat?.id != h.obat.id) {
            Pesan.kirim("Barcode ini ${h.obat.namaLengkap}, bukan obat yang diminta")
            return@jalankan
        }
        form = f.copy(
            obat = h.obat,
            tingkat = if (f.obat?.id == h.obat.id) f.tingkat else h.obat.kemasan.pilihan().first(),
            noBatch = h.batch ?: f.noBatch,
            ed = h.ed ?: f.ed,
            gtinPindai = h.gtin,
        )
        Pesan.kirim("Terbaca: ${h.obat.namaLengkap}" + (h.batch?.let { ", batch $it" } ?: ""))
    }

    fun simpanForm() {
        val f = form ?: return
        if (f.kekurangan(tanggal, daftar).isNotEmpty()) return
        val bersih = f.copy(noBatch = f.noBatch.trim().uppercase(), indeks = -1)
        if (f.indeks >= 0) daftar[f.indeks] = bersih else daftar.add(bersih)
        form = null
        yakin = false
    }

    fun hapus(indeks: Int) {
        daftar.removeAt(indeks)
        yakin = false
    }

    fun kirim() {
        if (mengirim) return
        mengirim = true
        val header = HeaderTerima(pbfId, noFaktur, noSp, tanggal, catatan)
        val baris = daftar.mapNotNull { f ->
            f.obat?.let { BarisTerima(it, f.noBatch, f.ed, f.jumlahAngka, f.tingkat, f.alasanEd, f.gtinPindai) }
        }
        val idMinta = idPermintaan
        jalankan({ repo.ajukanPenerimaan(header, baris, Sesi.aktif, idMinta) }, akhir = { mengirim = false }) { no -> selesai = no }
    }

    fun ulang() {
        langkah = 0; pbfId = null; fakturLama = emptyList(); noFaktur = ""; noSp = ""; tanggal = Waktu.hariIni(); catatan = ""
        yakin = false; daftar.clear(); form = null; selesai = null
        idPermintaan = null; permintaan = null; obatDiminta = null
    }
}

@Composable
fun LayarTerima(permintaanId: Long?, onKembali: () -> Unit, vm: TerimaVm = viewModel()) {
    LaunchedEffect(permintaanId) { if (permintaanId != null) vm.muatPermintaan(permintaanId) }
    val daftarObat by vm.obat.collectAsStateWithLifecycle()
    val daftarPbf by vm.pbf.collectAsStateWithLifecycle()
    val diminta by vm.diminta.collectAsStateWithLifecycle()
    var tanyaBatal by remember { mutableStateOf(false) }
    var hapusIndeks by remember { mutableStateOf<Int?>(null) }
    val form = vm.form
    val selesai = vm.selesai
    val gagal = vm.gagalPermintaan
    val subjudul = if (vm.dariPermintaan) "Untuk permintaan kepala instalasi" else null

    fun kembali() {
        when {
            form != null -> vm.tutupForm()
            selesai != null || gagal != null -> onKembali()
            vm.langkah > 0 -> vm.mundur()
            vm.daftar.isNotEmpty() || vm.noFaktur.isNotBlank() -> tanyaBatal = true
            else -> onKembali()
        }
    }
    BackHandler { kembali() }

    when {
        selesai != null -> LayarBerhasil(
            judul = "Terima obat",
            noDokumen = selesai,
            teksLagi = "Terima obat lain",
            onLagi = vm::ulang,
            onSelesai = onKembali,
            teksSelesai = if (vm.dariPermintaan) "Selesai" else "Kembali ke beranda",
        )
        gagal != null -> LayarDasar(judul = "Terima obat", onKembali = onKembali) { p ->
            Column(
                Modifier.isiLayar(p).padding(Jarak.isiLayar),
                verticalArrangement = Arrangement.spacedBy(Jarak.isian),
            ) {
                KotakPesan(gagal, Nada.PERINGATAN)
                TombolUtama("Kembali", onKembali)
            }
        }
        vm.dariPermintaan && vm.permintaan == null -> LayarDasar(judul = "Terima obat", onKembali = onKembali) { p ->
            Column(Modifier.isiLayar(p).padding(Jarak.isiLayar)) { BarisMemuat("Memuat permintaan…") }
        }
        form != null -> LayarFormTerima(vm, form, daftarObat, diminta)
        else -> LayarDasar(
            judul = "Terima obat",
            subjudul = subjudul,
            onKembali = { kembali() },
            bawah = { TombolLangkah(vm) },
        ) { p ->
            Column(
                Modifier.isiLayar(p).verticalScroll(rememberScrollState()).padding(Jarak.isiLayar),
                verticalArrangement = Arrangement.spacedBy(Jarak.isian),
            ) {
                IndikatorLangkah(vm.langkah, listOf("Data faktur", "Isi obat", "Periksa dan kirim"))
                InfoPermintaan(vm)
                when (vm.langkah) {
                    0 -> LangkahFaktur(vm, daftarPbf)
                    1 -> LangkahObat(vm, onHapus = { hapusIndeks = it })
                    else -> LangkahPeriksa(vm, daftarPbf)
                }
            }
        }
    }

    if (tanyaBatal) {
        DialogKonfirmasi(
            judul = "Batalkan penerimaan?",
            isi = "Isian yang belum dikirim akan hilang.",
            teksYa = "Ya, batalkan",
            warnaYa = Bahaya,
            onYa = { tanyaBatal = false; onKembali() },
            onBatal = { tanyaBatal = false },
        )
    }
    hapusIndeks?.let { i ->
        val nama = vm.daftar.getOrNull(i)?.obat?.namaLengkap ?: "obat ini"
        DialogKonfirmasi(
            judul = "Hapus dari daftar?",
            isi = "$nama akan dihapus dari daftar penerimaan.",
            teksYa = "Hapus",
            warnaYa = Bahaya,
            onYa = { vm.hapus(i); hapusIndeks = null },
            onBatal = { hapusIndeks = null },
        )
    }
}

@Composable
private fun InfoPermintaan(vm: TerimaVm) {
    val p = vm.permintaan ?: return
    val o = vm.obatDiminta ?: return
    if (!vm.dariPermintaan) return
    Kartu(judul = "Permintaan kepala instalasi") {
        NamaObat(o.namaTampil, o.kekuatan, null, o.lasa, o.highAlert, o.golongan)
        Text("Diminta ${Konversi.uraikan(p.jumlah, o.kemasan)}", style = MaterialTheme.typography.titleMedium, color = Tinta)
        LabelKecil("Obat dan jumlah terkunci sesuai permintaan", Aksen, Icons.Filled.Lock)
    }
}

@Composable
private fun TombolLangkah(vm: TerimaVm) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when (vm.langkah) {
            0 -> {
                TombolUtama("Lanjut: isi obat", vm::maju, enabled = vm.headerLengkap, ikon = Icons.AutoMirrored.Filled.ArrowForward)
            }
            1 -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TombolKedua("Kembali", vm::mundur, Modifier.weight(1f))
                TombolUtama("Lanjut: periksa", vm::maju, Modifier.weight(1.4f), enabled = vm.daftar.isNotEmpty())
            }
            else -> {
                TombolUtama(
                    if (vm.mengirim) "Mengirim…" else "Kirim untuk persetujuan",
                    vm::kirim, enabled = vm.yakin && !vm.mengirim, ikon = Icons.AutoMirrored.Filled.Send,
                )
            }
        }
    }
}

@Composable
private fun LangkahFaktur(vm: TerimaVm, daftarPbf: List<Pbf>) {
    Pilihan("PBF pemasok", daftarPbf, daftarPbf.firstOrNull { it.id == vm.pbfId }, { it.nama }, { vm.pilihPbf(it.id) })
    Isian(
        "Nomor faktur", vm.noFaktur, { vm.noFaktur = it.uppercase() }, jenis = JenisIsian.KODE,
        ikon = Icons.Filled.Receipt,
        keterangan = when {
            vm.fakturDobel -> "Faktur ini sudah pernah dicatat dari PBF yang sama"
            vm.fakturLama.isNotEmpty() -> "Faktur terakhir dari PBF ini: ${vm.fakturLama.first()}"
            else -> "Salin dari faktur PBF, contoh SSF/INV/0182"
        },
        salah = vm.fakturDobel,
    )
    Isian(
        "Nomor surat pesanan (jika ada)", vm.noSp, { vm.noSp = it.uppercase() }, jenis = JenisIsian.KODE,
        ikon = Icons.Filled.Description, keterangan = "Salin dari surat pesanan, contoh SP/IF/0391",
    )
    IsianTanggal("Tanggal barang diterima", vm.tanggal, { vm.tanggal = it })
    if (vm.tanggalSalah) KotakPesan("Tanggal terima tidak boleh tanggal yang akan datang.", Nada.BAHAYA)
    Isian(
        "Catatan (jika ada)", vm.catatan, { vm.catatan = it }, satuBaris = false,
        keterangan = "Contoh: barang datang lengkap, kemasan baik",
    )
}

@Composable
private fun LangkahObat(vm: TerimaVm, onHapus: (Int) -> Unit) {
    if (vm.daftar.isEmpty()) {
        if (vm.dariPermintaan) {
            TombolUtama("Isi batch dan ED obat yang diminta", { vm.bukaForm() }, ikon = Icons.Filled.Edit)
        } else {
            Text("Belum ada obat.", style = MaterialTheme.typography.bodyLarge, color = TintaRedup)
        }
    }
    vm.daftar.forEachIndexed { i, f ->
        KartuBaris(f, vm.tanggal) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { vm.bukaForm(i) }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Filled.Edit, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Ubah")
                }
                if (!f.terkunci) {
                    TextButton(onClick = { onHapus(i) }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Filled.Delete, contentDescription = null, tint = Bahaya)
                        Spacer(Modifier.width(6.dp))
                        Text("Hapus", color = Bahaya)
                    }
                }
            }
        }
    }
    if (!vm.dariPermintaan) TombolKedua("Tambah obat", { vm.bukaForm() }, ikon = Icons.Filled.Add)
}

@Composable
private fun LangkahPeriksa(vm: TerimaVm, daftarPbf: List<Pbf>) {
    Kartu(judul = "Faktur") {
        BarisInfo("PBF", daftarPbf.firstOrNull { it.id == vm.pbfId }?.nama ?: "-")
        BarisInfo("Nomor faktur", vm.noFaktur)
        if (vm.noSp.isNotBlank()) BarisInfo("Nomor surat pesanan", vm.noSp)
        BarisInfo("Tanggal terima", Fmt.tanggalPanjang(vm.tanggal))
    }
    JudulBagian("${vm.daftar.size} obat akan masuk stok")
    vm.daftar.forEach { f -> KartuBaris(f, vm.tanggal) }
    val perhatian = vm.daftar.any { f ->
        f.obat?.perluPerhatian == true || (f.ed != null && CekEd.penerimaan(f.ed, vm.tanggal) == StatusEd.PERINGATAN)
    }
    if (perhatian) {
        KotakPesan("Ada obat high alert, psikotropika, atau ED pendek.", Nada.PERINGATAN)
    }
    BarisCentang(
        "Saya sudah mencocokkan nama obat, batch, ED, dan jumlah dengan faktur dan fisik barang",
        vm.yakin, { vm.yakin = it },
    )
}

@Composable
private fun KartuBaris(f: FormTerima, tanggalTerima: Long, aksi: (@Composable () -> Unit)? = null) {
    val o = f.obat ?: return
    Kartu {
        NamaObat(o.namaTampil, o.kekuatan, o.bentuk, o.lasa, o.highAlert, o.golongan)
        Text(Konversi.kalimat(f.jumlahAngka, f.tingkat, o.kemasan), style = Angka.judul, color = Tinta)
        Text(
            "Batch ${f.noBatch}  ED ${f.ed?.let { Fmt.tanggal(it) } ?: "-"}",
            style = Angka.isi, color = Tinta,
        )
        if (f.ed != null && CekEd.penerimaan(f.ed, tanggalTerima) == StatusEd.PERINGATAN) {
            LabelKecil("ED kurang dari 2 tahun", Waspada, Icons.Filled.Warning)
            Text("Alasan: ${f.alasanEd}", style = MaterialTheme.typography.bodyMedium, color = TintaRedup)
        }
        if (f.terkunci) LabelKecil("Sesuai permintaan kepala", Aksen, Icons.Filled.Lock)
        if (f.gtinPindai != null) LabelKecil("Dicocokkan dengan barcode", Aksen, Icons.Filled.QrCodeScanner)
        aksi?.invoke()
    }
}

@Composable
private fun LayarFormTerima(vm: TerimaVm, form: FormTerima, daftarObat: List<Obat>, diminta: Set<Long>) {
    var pilihObat by remember { mutableStateOf(false) }
    val pindai = rememberPemindai { vm.pindai(it) }
    val o = form.obat
    val aliranBatch = remember(o?.id) { if (o == null) flowOf(emptyList<BatchSaldo>()) else vm.batchObat(o.id) }
    val batchAda by aliranBatch.collectAsStateWithLifecycle(emptyList())
    val batchLama = batchAda.firstOrNull { it.batch.noBatch.equals(form.noBatch.trim(), ignoreCase = true) }?.batch
    val kurang = form.kekurangan(vm.tanggal, vm.daftar, batchLama?.ed)

    LayarDasar(
        judul = if (form.indeks >= 0) "Ubah obat" else "Tambah obat",
        subjudul = "Terima obat",
        onKembali = vm::tutupForm,
        bawah = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (kurang.isNotEmpty()) {
                    Text("Belum lengkap: ${kurang.first()}", style = MaterialTheme.typography.bodyMedium, color = Bahaya)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TombolKedua("Batal", vm::tutupForm, Modifier.weight(1f))
                    TombolUtama("Simpan ke daftar", vm::simpanForm, Modifier.weight(1.4f), enabled = kurang.isEmpty(), ikon = Icons.Filled.Check)
                }
            }
        },
    ) { p ->
        Column(
            Modifier.isiLayar(p).verticalScroll(rememberScrollState()).padding(Jarak.isiLayar),
            verticalArrangement = Arrangement.spacedBy(Jarak.isian),
        ) {
            Kartu(judul = "1. Obat") {
                if (o == null) {
                    TombolUtama("Pindai barcode", pindai, ikon = Icons.Filled.QrCodeScanner)
                    IsianKodeBarcode(onCari = vm::pindai)
                    TombolKedua("Pilih dari daftar obat", { pilihObat = true }, ikon = Icons.AutoMirrored.Filled.List)
                } else {
                    NamaObat(o.namaTampil, o.kekuatan, "${o.bentuk} · ${o.kemasan.keterangan()}", o.lasa, o.highAlert, o.golongan)
                    BarisIkon(Icons.Filled.Thermostat, "Cara simpan", o.suhuSimpan)
                    if (form.terkunci) LabelKecil("Sesuai permintaan kepala", Aksen, Icons.Filled.Lock)
                    if (form.gtinPindai != null) {
                        LabelKecil("Cocok dengan barcode kemasan", Aksen, Icons.Filled.Verified)
                    } else {
                        TextButton(onClick = pindai, modifier = Modifier.heightIn(min = 48.dp)) {
                            Icon(Icons.Filled.QrCodeScanner, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Pindai barcode untuk isi batch dan ED")
                        }
                    }
                    if (!form.terkunci) {
                        if (o.id in diminta) {
                            KotakPesan("Obat ini sedang diminta kepala. Catat lewat kartu permintaan di Beranda supaya permintaannya ikut selesai.")
                        }
                        TextButton(onClick = { vm.ubahForm(form.copy(obat = null, gtinPindai = null)) }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Icon(Icons.Filled.SwapHoriz, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Ganti obat")
                        }
                    }
                }
            }
            if (o != null) {
                Kartu(judul = "2. Batch dan kedaluwarsa") {
                    Isian(
                        "Nomor batch", form.noBatch, { vm.ubahBatch(it, batchAda) },
                        jenis = JenisIsian.KODE, keterangan = "Lihat tulisan Batch, Lot, atau No. Bets di kemasan",
                    )
                    val saran = batchAda.sortedByDescending { it.batch.ed }.take(4)
                    if (batchLama == null && saran.isNotEmpty()) {
                        Text("Batch yang sudah tercatat, ketuk kalau sama:", style = MaterialTheme.typography.bodyMedium, color = TintaRedup)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            saran.forEach { b ->
                                ChipPilih("${b.batch.noBatch} · ED ${Fmt.tanggal(b.batch.ed)}", false) { vm.pilihBatch(b.batch) }
                            }
                        }
                    }
                    if (batchLama != null && form.ed == batchLama.ed) {
                        BarisInfo("Tanggal kedaluwarsa (ED)", Fmt.tanggal(batchLama.ed), angka = true)
                        Text(
                            "ED mengikuti batch ${batchLama.noBatch} yang sudah tercatat",
                            style = MaterialTheme.typography.bodyMedium, color = TintaRedup,
                        )
                    } else {
                        IsianEd(form.ed, { vm.ubahForm(form.copy(ed = it)) }, keterangan = "Lihat tulisan Exp atau ED di kemasan")
                        if (batchLama != null) {
                            KotakPesan(
                                "Batch ${batchLama.noBatch} sudah tercatat dengan ED ${Fmt.tanggal(batchLama.ed)}. Periksa lagi kemasannya.",
                                Nada.PERINGATAN,
                            )
                        }
                    }
                    when (form.ed?.let { CekEd.penerimaan(it, vm.tanggal) }) {
                        StatusEd.DITOLAK -> KotakPesan("Obat ini sudah kedaluwarsa.", Nada.BAHAYA)
                        StatusEd.PERINGATAN -> {
                            KotakPesan("ED kurang dari 2 tahun. Isi alasannya.", Nada.PERINGATAN)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                ALASAN_ED.forEach { a -> ChipPilih(a, form.alasanEd == a) { vm.ubahForm(form.copy(alasanEd = a)) } }
                            }
                            Isian("Alasan menerima", form.alasanEd, { vm.ubahForm(form.copy(alasanEd = it)) }, satuBaris = false)
                        }
                        StatusEd.AMAN -> KotakPesan("ED aman, lebih dari 2 tahun.", Nada.BERHASIL)
                        null -> Unit
                    }
                }
                Kartu(judul = "3. Jumlah diterima") {
                    if (form.terkunci) {
                        Text(Konversi.kalimat(form.jumlahAngka, form.tingkat, o.kemasan), style = Angka.judul, color = Tinta)
                        LabelKecil("Sesuai permintaan kepala", Aksen, Icons.Filled.Lock)
                    } else {
                        IsianJumlah(
                            o.kemasan, form.jumlah, { vm.ubahForm(form.copy(jumlah = it)) },
                            form.tingkat, { vm.ubahForm(form.copy(tingkat = it)) },
                        )
                        val kecil = form.jumlahAngka.toLong() * o.kemasan.isi(form.tingkat)
                        if (o.stokMaks > 0 && kecil > o.stokMaks) {
                            KotakPesan(
                                "Melebihi stok maksimum (${Fmt.angka(o.stokMaks)} ${o.satuanKecil}).",
                                Nada.PERINGATAN,
                            )
                        }
                    }
                }
                Kartu(judul = "4. Pemeriksaan fisik") {
                    BarisCentang(
                        "Fisik sesuai faktur dan kemasan baik", form.sesuai, { vm.ubahForm(form.copy(sesuai = it)) },
                    )
                }
            }
        }
    }

    if (pilihObat) {
        DialogPilihObat(
            daftar = daftarObat,
            onPilih = { vm.pilihObat(it); pilihObat = false },
            onTutup = { pilihObat = false },
            keterangan = { it.kemasan.keterangan() },
        )
    }
}
