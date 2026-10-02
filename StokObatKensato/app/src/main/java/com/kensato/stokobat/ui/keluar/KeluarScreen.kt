@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.kensato.stokobat.ui.keluar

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
import com.kensato.stokobat.data.BarisBatch
import com.kensato.stokobat.data.BarisKeluar
import com.kensato.stokobat.data.BatchSaldo
import com.kensato.stokobat.data.InfoStok
import com.kensato.stokobat.data.Obat
import com.kensato.stokobat.data.Pbf
import com.kensato.stokobat.data.Ruangan
import com.kensato.stokobat.data.kemasan
import com.kensato.stokobat.data.namaLengkap
import com.kensato.stokobat.data.namaTampil
import com.kensato.stokobat.data.tersedia
import com.kensato.stokobat.domain.Fefo
import com.kensato.stokobat.domain.HasilFefo
import com.kensato.stokobat.domain.JenisDokumen
import com.kensato.stokobat.domain.Konversi
import com.kensato.stokobat.domain.Tingkat
import com.kensato.stokobat.ui.*
import com.kensato.stokobat.ui.theme.*
import com.kensato.stokobat.util.Fmt
import com.kensato.stokobat.util.Pesan
import com.kensato.stokobat.util.Sesi
import com.kensato.stokobat.util.VmDasar
import com.kensato.stokobat.util.Waktu
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Isian satu baris obat keluar. Untuk distribusi, batch dipilih otomatis (FEFO). */
data class FormKeluar(
    val indeks: Int = -1,
    val obat: Obat? = null,
    val batch: BatchSaldo? = null,
    val jumlah: String = "",
    val tingkat: Tingkat = Tingkat.KECIL,
    val fefo: HasilFefo? = null,
    val batchDipindai: String? = null,
) {
    val jumlahAngka: Int get() = jumlah.toIntOrNull() ?: 0
    val jumlahKecil: Int get() = obat?.let { jumlahAngka.toLong() * it.kemasan.isi(tingkat) }?.toInt() ?: 0
}

private val ALASAN_RETUR = listOf("Kemasan rusak", "Tidak sesuai pesanan", "ED terlalu pendek", "Ditarik dari peredaran (recall)", "Lainnya")
private val ALASAN_MUSNAH = listOf("Kedaluwarsa", "Rusak atau pecah", "Ditarik dari peredaran (recall)", "Lainnya")

class KeluarVm : VmDasar() {
    val obat = repo.obatAktif().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val stok = repo.ringkasanStok().map { d -> d.associateBy { it.stok.obat.id } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())
    val ruangan = repo.semuaRuangan().map { d -> d.filter { it.aktif } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val pbf = repo.semuaPbf().map { d -> d.filter { it.aktif } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val kedaluwarsa = repo.batchKedaluwarsa().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    var jenis by mutableStateOf<String?>(null)
        private set
    var langkah by mutableStateOf(0)
        private set
    var ruanganId by mutableStateOf<Long?>(null)
    var pbfId by mutableStateOf<Long?>(null)
    var noBa by mutableStateOf("")
    var alasan by mutableStateOf<String?>(null)
    var alasanLain by mutableStateOf("")
    var catatan by mutableStateOf("")
    var yakin by mutableStateOf(false)
    val daftar = mutableStateListOf<FormKeluar>()
    var form by mutableStateOf<FormKeluar?>(null)
        private set
    var mengirim by mutableStateOf(false)
        private set
    var selesai by mutableStateOf<String?>(null)
        private set

    val distribusi: Boolean get() = jenis == JenisDokumen.DISTRIBUSI
    val opsiAlasan: List<String> get() = if (jenis == JenisDokumen.RETUR) ALASAN_RETUR else ALASAN_MUSNAH
    val alasanFinal: String get() = if (alasan == "Lainnya") alasanLain.trim() else alasan.orEmpty()

    val tujuanLengkap: Boolean
        get() = when (jenis) {
            JenisDokumen.DISTRIBUSI -> ruanganId != null
            JenisDokumen.RETUR -> pbfId != null && alasanFinal.isNotEmpty()
            else -> noBa.isNotBlank() && alasanFinal.isNotEmpty()
        }

    fun batchObat(obatId: Long): Flow<List<BatchSaldo>> = repo.batchObat(obatId)
    suspend fun pratinjau(obatId: Long, jumlahKecil: Int): HasilFefo = repo.pratinjauFefo(obatId, jumlahKecil)

    fun pilihJenis(j: String?) { jenis = j; langkah = 0 }
    fun maju() { if (langkah < 2) langkah++ }
    fun mundur() { if (langkah > 0) langkah-- else jenis = null }

    private fun satuanAwal(o: Obat): Tingkat =
        if (distribusi && o.kemasan.adaTengah) Tingkat.TENGAH else Tingkat.KECIL

    fun bukaForm(indeks: Int = -1) { form = if (indeks >= 0) daftar[indeks].copy(indeks = indeks) else FormKeluar() }
    fun tutupForm() { form = null }
    fun ubahForm(f: FormKeluar) { form = f }

    fun pilihObat(o: Obat) {
        val f = form ?: FormKeluar()
        form = f.copy(obat = o, batch = null, tingkat = satuanAwal(o), fefo = null, batchDipindai = null)
    }

    fun pindai(teks: String) = jalankan({ repo.pindai(teks) }) { h ->
        val f = form ?: FormKeluar()
        form = f.copy(obat = h.obat, batch = null, tingkat = satuanAwal(h.obat), fefo = null, batchDipindai = h.batch)
        Pesan.kirim("Terbaca: ${h.obat.namaLengkap}")
    }

    /** Hal yang belum lengkap pada form (selain kecukupan FEFO yang dicek saat disimpan). */
    fun kekurangan(f: FormKeluar): List<String> = buildList {
        val o = f.obat
        if (o == null) add("Pindai atau pilih obat")
        if (!distribusi && f.batch == null) add("Pilih batch yang dikeluarkan")
        if (f.jumlahAngka <= 0) add("Isi jumlah")
        val b = f.batch
        if (!distribusi && b != null && f.jumlahKecil > b.tersedia) add("Melebihi stok batch ini")
        val ganda = daftar.withIndex().any { (i, x) ->
            i != f.indeks && if (distribusi) x.obat?.id == o?.id else x.batch?.batch?.id == b?.batch?.id
        }
        if (o != null && ganda) add(if (distribusi) "Obat ini sudah ada di daftar. Ubah jumlahnya saja" else "Batch ini sudah ada di daftar")
    }

    fun simpanForm() {
        val f = form ?: return
        val o = f.obat ?: return
        if (kekurangan(f).isNotEmpty()) return
        if (!distribusi) {
            simpan(f.copy(fefo = null))
            return
        }
        jalankan({ repo.pratinjauFefo(o.id, f.jumlahKecil) }) { hasil ->
            if (!hasil.cukup) {
                Pesan.kirim("Stok ${o.namaLengkap} tidak cukup. Yang bisa dikeluarkan hanya ${Konversi.uraikan(hasil.total, o.kemasan)}")
            } else {
                simpan(f.copy(fefo = hasil))
            }
        }
    }

    private fun simpan(f: FormKeluar) {
        if (f.indeks >= 0) daftar[f.indeks] = f.copy(indeks = -1) else daftar.add(f.copy(indeks = -1))
        form = null
        yakin = false
    }

    fun hapus(indeks: Int) { daftar.removeAt(indeks); yakin = false }

    /** Pemusnahan: tambahkan semua batch kedaluwarsa sekaligus, jumlah = seluruh sisanya. */
    fun tambahSemuaKedaluwarsa() {
        val peta = obat.value.associateBy { it.id }
        var n = 0
        kedaluwarsa.value.filter { it.tersedia > 0 }.forEach { b ->
            val o = peta[b.batch.obatId] ?: return@forEach
            if (daftar.none { it.batch?.batch?.id == b.batch.id }) {
                daftar.add(FormKeluar(obat = o, batch = b, jumlah = b.tersedia.toString(), tingkat = Tingkat.KECIL))
                n++
            }
        }
        Pesan.kirim(if (n == 0) "Tidak ada batch kedaluwarsa yang perlu ditambahkan" else "$n batch kedaluwarsa ditambahkan")
        yakin = false
    }

    fun kirim() {
        val j = jenis ?: return
        if (mengirim) return
        mengirim = true
        val oleh = Sesi.aktif
        jalankan(
            {
                if (j == JenisDokumen.DISTRIBUSI) {
                    repo.ajukanDistribusi(ruanganId, daftar.mapNotNull { f -> f.obat?.let { BarisKeluar(it, f.jumlahAngka, f.tingkat) } }, catatan, oleh)
                } else {
                    val baris = daftar.mapNotNull { f ->
                        val o = f.obat ?: return@mapNotNull null
                        val b = f.batch ?: return@mapNotNull null
                        BarisBatch(o, b.batch, f.jumlahAngka, f.tingkat)
                    }
                    repo.ajukanKeluarBatch(j, pbfId, noBa, alasanFinal, baris, oleh)
                }
            },
            akhir = { mengirim = false },
        ) { no -> selesai = no }
    }

    fun ulang() {
        jenis = null; langkah = 0; ruanganId = null; pbfId = null; noBa = ""; alasan = null; alasanLain = ""
        catatan = ""; yakin = false; daftar.clear(); form = null; selesai = null
    }
}

/**
 * Keluarkan obat: distribusi ke ruangan (batch otomatis FEFO), retur ke PBF, atau pemusnahan.
 * Stok baru berkurang setelah apoteker menyetujui dokumen.
 */
@Composable
fun LayarKeluar(onKembali: () -> Unit, vm: KeluarVm = viewModel()) {
    val daftarObat by vm.obat.collectAsStateWithLifecycle()
    val stok by vm.stok.collectAsStateWithLifecycle()
    val ruangan by vm.ruangan.collectAsStateWithLifecycle()
    val pbf by vm.pbf.collectAsStateWithLifecycle()
    var tanyaBatal by remember { mutableStateOf(false) }
    var hapusIndeks by remember { mutableStateOf<Int?>(null) }
    val form = vm.form
    val selesai = vm.selesai
    val jenis = vm.jenis

    fun kembali() {
        when {
            form != null -> vm.tutupForm()
            selesai != null || jenis == null -> onKembali()
            vm.langkah > 0 -> vm.mundur()
            vm.daftar.isNotEmpty() -> tanyaBatal = true
            else -> vm.pilihJenis(null)
        }
    }
    BackHandler { kembali() }

    when {
        selesai != null -> LayarBerhasil(
            judul = "Keluarkan obat",
            noDokumen = selesai,
            pesan = "Stok akan berkurang setelah apoteker memeriksa dan menyetujui dokumen ini. Siapkan obat sesuai batch yang tertulis.",
            teksLagi = "Buat dokumen lain",
            onLagi = vm::ulang,
            onSelesai = onKembali,
        )
        form != null -> LayarFormKeluar(vm, form, daftarObat, stok)
        jenis == null -> LayarPilihJenis(vm, onKembali)
        else -> LayarDasar(
            judul = JenisDokumen.label(jenis),
            subjudul = "Keluarkan obat",
            onKembali = { kembali() },
            bawah = { TombolLangkah(vm) },
        ) { p ->
            Column(
                Modifier.isiLayar(p).verticalScroll(rememberScrollState()).padding(horizontal = Jarak.tepi, vertical = Jarak.sedang),
                verticalArrangement = Arrangement.spacedBy(Jarak.isian),
            ) {
                IndikatorLangkah(vm.langkah, listOf(if (vm.distribusi) "Ruangan tujuan" else "Tujuan dan alasan", "Isi obat", "Periksa dan kirim"))
                when (vm.langkah) {
                    0 -> LangkahTujuan(vm, ruangan, pbf)
                    1 -> LangkahIsi(vm, onHapus = { hapusIndeks = it })
                    else -> LangkahPeriksa(vm, ruangan, pbf)
                }
            }
        }
    }

    if (tanyaBatal) {
        DialogKonfirmasi(
            judul = "Batalkan dokumen ini?",
            isi = "Daftar obat yang belum dikirim akan hilang.",
            teksYa = "Ya, batalkan",
            warnaYa = Bahaya,
            onYa = { tanyaBatal = false; vm.ulang() },
            onBatal = { tanyaBatal = false },
        )
    }
    hapusIndeks?.let { i ->
        DialogKonfirmasi(
            judul = "Hapus dari daftar?",
            isi = "${vm.daftar.getOrNull(i)?.obat?.namaLengkap ?: "Obat ini"} akan dihapus dari daftar.",
            teksYa = "Hapus",
            warnaYa = Bahaya,
            onYa = { vm.hapus(i); hapusIndeks = null },
            onBatal = { hapusIndeks = null },
        )
    }
}

@Composable
private fun LayarPilihJenis(vm: KeluarVm, onKembali: () -> Unit) {
    LayarDasar(judul = "Keluarkan obat", subjudul = "Pilih jenis pengeluaran", onKembali = onKembali) { p ->
        Column(
            Modifier.isiLayar(p).verticalScroll(rememberScrollState()).padding(horizontal = Jarak.tepi, vertical = Jarak.sedang),
            verticalArrangement = Arrangement.spacedBy(Jarak.isian),
        ) {
            Text("Obat mau dikeluarkan ke mana?", style = MaterialTheme.typography.titleLarge)
            TombolMenu(
                "Distribusi ke ruangan", "Untuk depo, IGD, ICU, dan ruangan lain. Batch dipilih otomatis (ED terdekat dulu)",
                Icons.Filled.LocalShipping, { vm.pilihJenis(JenisDokumen.DISTRIBUSI) }, warna = Aksen,
            )
            TombolMenu(
                "Retur ke PBF", "Barang rusak, salah kirim, atau ditarik dari peredaran",
                Icons.Filled.Replay, { vm.pilihJenis(JenisDokumen.RETUR) }, warna = Tinta,
            )
            TombolMenu(
                "Pemusnahan", "Obat kedaluwarsa atau rusak, wajib ada berita acara",
                Icons.Filled.DeleteForever, { vm.pilihJenis(JenisDokumen.PEMUSNAHAN) }, warna = Bahaya,
            )
        }
    }
}

@Composable
private fun TombolLangkah(vm: KeluarVm) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when (vm.langkah) {
            0 -> {
                if (!vm.tujuanLengkap) {
                    Text(
                        when (vm.jenis) {
                            JenisDokumen.DISTRIBUSI -> "Pilih ruangan tujuan dulu"
                            JenisDokumen.RETUR -> "Pilih PBF dan alasan retur dulu"
                            else -> "Isi nomor berita acara dan alasan dulu"
                        },
                        style = MaterialTheme.typography.bodyMedium, color = TintaRedup,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TombolKedua("Kembali", vm::mundur, Modifier.weight(1f))
                    TombolUtama("Lanjut", vm::maju, Modifier.weight(1.4f), enabled = vm.tujuanLengkap, ikon = Icons.AutoMirrored.Filled.ArrowForward)
                }
            }
            1 -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TombolKedua("Kembali", vm::mundur, Modifier.weight(1f))
                TombolUtama("Lanjut: periksa", vm::maju, Modifier.weight(1.4f), enabled = vm.daftar.isNotEmpty())
            }
            else -> {
                if (!vm.yakin) {
                    Text("Centang pernyataan di atas untuk mengirim", style = MaterialTheme.typography.bodyMedium, color = TintaRedup)
                }
                TombolUtama(
                    if (vm.mengirim) "Mengirim…" else "Kirim untuk verifikasi",
                    vm::kirim, enabled = vm.yakin && !vm.mengirim, ikon = Icons.AutoMirrored.Filled.Send,
                )
            }
        }
    }
}

@Composable
private fun LangkahTujuan(vm: KeluarVm, ruangan: List<Ruangan>, pbf: List<Pbf>) {
    when (vm.jenis) {
        JenisDokumen.DISTRIBUSI -> {
            Pilihan("Ruangan tujuan", ruangan, ruangan.firstOrNull { it.id == vm.ruanganId }, { it.nama }, { vm.ruanganId = it.id })
            Isian(
                "Nomor permintaan atau catatan (jika ada)", vm.catatan, { vm.catatan = it }, satuBaris = false,
                keterangan = "Misalnya nomor amprahan dari ruangan",
            )
        }
        else -> {
            if (vm.jenis == JenisDokumen.RETUR) {
                Pilihan("PBF tujuan retur", pbf, pbf.firstOrNull { it.id == vm.pbfId }, { it.nama }, { vm.pbfId = it.id })
            } else {
                Isian(
                    "Nomor berita acara pemusnahan", vm.noBa, { vm.noBa = it.uppercase() }, jenis = JenisIsian.KODE,
                    ikon = Icons.Filled.Description,
                )
                KotakPesan(
                    "Pemusnahan disaksikan minimal dua petugas dan dibuatkan berita acara. " +
                        "Untuk psikotropika dan narkotika, wajib disaksikan petugas dinas kesehatan atau BPOM.",
                    Nada.INFO,
                )
            }
            Text("Alasan", style = MaterialTheme.typography.titleSmall)
            vm.opsiAlasan.forEach { a ->
                KartuPilihan(dipilih = vm.alasan == a, onPilih = { vm.alasan = a }) {
                    Text(a, style = MaterialTheme.typography.bodyLarge)
                }
            }
            if (vm.alasan == "Lainnya") Isian("Tulis alasannya", vm.alasanLain, { vm.alasanLain = it }, satuBaris = false)
        }
    }
}

@Composable
private fun LangkahIsi(vm: KeluarVm, onHapus: (Int) -> Unit) {
    if (vm.daftar.isEmpty()) {
        KotakPesan(
            if (vm.distribusi) "Belum ada obat. Tekan Tambah obat, lalu isi jumlah yang diminta ruangan."
            else "Belum ada obat. Tekan Tambah obat, lalu pilih batch yang akan dikeluarkan.",
            Nada.INFO,
        )
    }
    vm.daftar.forEachIndexed { i, f ->
        KartuBarisKeluar(f) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { vm.bukaForm(i) }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Filled.Edit, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Ubah")
                }
                TextButton(onClick = { onHapus(i) }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Filled.Delete, contentDescription = null, tint = Bahaya)
                    Spacer(Modifier.width(6.dp))
                    Text("Hapus", color = Bahaya)
                }
            }
        }
    }
    TombolKedua("Tambah obat", { vm.bukaForm() }, ikon = Icons.Filled.Add)
    if (vm.jenis == JenisDokumen.PEMUSNAHAN) {
        val kedaluwarsa by vm.kedaluwarsa.collectAsStateWithLifecycle()
        TombolKedua(
            "Tambahkan semua batch kedaluwarsa (${kedaluwarsa.size})", vm::tambahSemuaKedaluwarsa,
            enabled = kedaluwarsa.isNotEmpty(), ikon = Icons.Filled.EventBusy, warna = Bahaya,
        )
    }
}

@Composable
private fun LangkahPeriksa(vm: KeluarVm, ruangan: List<Ruangan>, pbf: List<Pbf>) {
    Kartu(judul = JenisDokumen.label(vm.jenis.orEmpty())) {
        when (vm.jenis) {
            JenisDokumen.DISTRIBUSI -> BarisInfo("Ruangan tujuan", ruangan.firstOrNull { it.id == vm.ruanganId }?.nama ?: "-")
            JenisDokumen.RETUR -> BarisInfo("PBF tujuan", pbf.firstOrNull { it.id == vm.pbfId }?.nama ?: "-")
            else -> BarisInfo("Nomor berita acara", vm.noBa)
        }
        if (!vm.distribusi) BarisInfo("Alasan", vm.alasanFinal)
        if (vm.catatan.isNotBlank()) BarisInfo("Catatan", vm.catatan)
    }
    JudulBagian("${vm.daftar.size} obat akan dikeluarkan")
    vm.daftar.forEach { KartuBarisKeluar(it) }
    if (vm.daftar.any { it.obat?.highAlert == true }) {
        KotakPesan("Ada obat high alert. Minta rekan memeriksa ulang sebelum diserahkan.", Nada.PERINGATAN)
    }
    BarisCentang(
        if (vm.distribusi) "Obat sudah disiapkan sesuai nama, batch, dan jumlah di atas"
        else "Obat sudah dipisahkan sesuai nama, batch, dan jumlah di atas",
        vm.yakin, { vm.yakin = it },
    )
    KotakPesan("Stok belum berkurang sebelum apoteker menyetujui dokumen ini.", Nada.INFO)
}

/** Kartu satu baris keluar: jumlah besar dan jelas, plus batch yang harus diambil. */
@Composable
private fun KartuBarisKeluar(f: FormKeluar, aksi: (@Composable () -> Unit)? = null) {
    val o = f.obat ?: return
    val hariIni = Waktu.hariIni()
    Kartu {
        NamaObat(o.namaTampil, o.kekuatan, o.bentuk, o.lasa, o.highAlert, o.golongan)
        Text(Konversi.kalimat(f.jumlahAngka, f.tingkat, o.kemasan), style = Angka.judul, color = Tinta)
        val fefo = f.fefo
        val b = f.batch
        if (fefo != null) {
            Text("Ambil dari batch (ED terdekat dulu):", style = MaterialTheme.typography.bodyMedium, color = TintaRedup)
            fefo.ambil.forEach { a ->
                Text(
                    "${a.noBatch}  ED ${Fmt.tanggal(a.ed)}  ${Konversi.uraikan(a.jumlah, o.kemasan)}",
                    style = Angka.isi, color = Tinta,
                )
            }
        } else if (b != null) {
            Text("Batch ${b.batch.noBatch}  ED ${Fmt.tanggal(b.batch.ed)}", style = Angka.isi, color = Tinta)
            if (Fefo.kedaluwarsa(b.batch.ed, hariIni)) LabelKecil("Kedaluwarsa", BahayaLatar, Bahaya, Icons.Filled.EventBusy)
        }
        aksi?.invoke()
    }
}

/** Form satu obat keluar. */
@Composable
private fun LayarFormKeluar(vm: KeluarVm, form: FormKeluar, daftarObat: List<Obat>, stok: Map<Long, InfoStok>) {
    var pilihObat by remember { mutableStateOf(false) }
    val pindai = rememberPemindai { vm.pindai(it) }
    val kurang = vm.kekurangan(form)
    val o = form.obat
    val hariIni = Waktu.hariIni()
    val batch by remember(o?.id) { o?.let { vm.batchObat(it.id) } ?: flowOf(emptyList()) }
        .collectAsStateWithLifecycle(emptyList())
    val adaStok = batch.filter { it.saldo > 0 }

    // Batch dari hasil pindai otomatis dipilih kalau ada.
    LaunchedEffect(adaStok, form.batchDipindai) {
        val dicari = form.batchDipindai
        if (!vm.distribusi && form.batch == null && dicari != null) {
            adaStok.firstOrNull { it.batch.noBatch.equals(dicari, ignoreCase = true) }?.let { vm.ubahForm(form.copy(batch = it)) }
        }
    }
    val pratinjau by produceState<HasilFefo?>(null, o?.id, form.jumlahKecil) {
        value = if (vm.distribusi && o != null && form.jumlahKecil > 0) runCatching { vm.pratinjau(o.id, form.jumlahKecil) }.getOrNull() else null
    }

    LayarDasar(
        judul = if (form.indeks >= 0) "Ubah obat" else "Tambah obat",
        subjudul = JenisDokumen.label(vm.jenis.orEmpty()),
        onKembali = vm::tutupForm,
        bawah = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val alasan = kurang.firstOrNull() ?: pratinjau?.takeIf { !it.cukup }?.let { "Stok tidak cukup" }
                if (alasan != null) Text("Belum bisa disimpan: $alasan", style = MaterialTheme.typography.bodyMedium, color = Bahaya)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TombolKedua("Batal", vm::tutupForm, Modifier.weight(1f))
                    TombolUtama("Simpan ke daftar", vm::simpanForm, Modifier.weight(1.4f), enabled = alasan == null, ikon = Icons.Filled.Check)
                }
            }
        },
    ) { p ->
        Column(
            Modifier.isiLayar(p).verticalScroll(rememberScrollState()).padding(horizontal = Jarak.tepi, vertical = Jarak.sedang),
            verticalArrangement = Arrangement.spacedBy(Jarak.isian),
        ) {
            Kartu(judul = "1. Obat") {
                if (o == null) {
                    TombolUtama("Pindai barcode", pindai, ikon = Icons.Filled.QrCodeScanner)
                    IsianKodeBarcode(onCari = vm::pindai)
                    TombolKedua("Pilih dari daftar obat", { pilihObat = true }, ikon = Icons.AutoMirrored.Filled.List)
                } else {
                    NamaObat(o.namaTampil, o.kekuatan, "${o.bentuk} · ${o.kemasan.keterangan()}", o.lasa, o.highAlert, o.golongan)
                    val bisa = adaStok.filter { !Fefo.kedaluwarsa(it.batch.ed, hariIni) }.sumOf { maxOf(0, it.tersedia) }
                    BarisIkon(Icons.Filled.Inventory2, if (vm.distribusi) "Bisa dikeluarkan" else "Stok di gudang", Konversi.uraikan(if (vm.distribusi) bisa else adaStok.sumOf { it.saldo }, o.kemasan))
                    TextButton(onClick = { vm.ubahForm(FormKeluar(indeks = form.indeks)) }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Filled.SwapHoriz, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Ganti obat")
                    }
                }
            }
            if (o != null && !vm.distribusi) {
                Kartu(judul = "2. Pilih batch") {
                    if (adaStok.isEmpty()) Kosong("Obat ini tidak punya stok.")
                    adaStok.forEach { b ->
                        val ed = Fefo.kedaluwarsa(b.batch.ed, hariIni)
                        KartuPilihan(dipilih = form.batch?.batch?.id == b.batch.id, onPilih = { vm.ubahForm(form.copy(batch = b)) }, enabled = b.tersedia > 0) {
                            Text("Batch ${b.batch.noBatch}", style = MaterialTheme.typography.titleSmall)
                            Text("ED ${Fmt.tanggal(b.batch.ed)} (${Fmt.sisaEd(b.batch.ed, hariIni)})", style = MaterialTheme.typography.bodyLarge, color = if (ed) Bahaya else Tinta)
                            Text("Stok: ${Konversi.uraikan(b.tersedia, o.kemasan)}", style = MaterialTheme.typography.bodyMedium)
                            if (b.dipesan > 0) Text("${Konversi.uraikan(b.dipesan, o.kemasan)} sedang menunggu verifikasi dokumen lain", style = MaterialTheme.typography.bodyMedium, color = TintaRedup)
                        }
                    }
                }
            }
            if (o != null && (vm.distribusi || form.batch != null)) {
                Kartu(judul = if (vm.distribusi) "2. Jumlah yang diminta" else "3. Jumlah") {
                    IsianJumlah(
                        o.kemasan, form.jumlah, { vm.ubahForm(form.copy(jumlah = it)) },
                        form.tingkat, { vm.ubahForm(form.copy(tingkat = it)) },
                    )
                    val b = form.batch
                    if (b != null) {
                        TombolKedua("Ambil semua sisa batch ini", { vm.ubahForm(form.copy(jumlah = b.tersedia.toString(), tingkat = Tingkat.KECIL)) }, ikon = Icons.Filled.DoneAll)
                    }
                }
            }
            val hasil = pratinjau
            if (o != null && vm.distribusi && hasil != null) {
                Kartu(judul = "3. Ambil dari batch ini (FEFO)") {
                    hasil.ambil.forEach { a ->
                        BarisInfo("Batch ${a.noBatch} · ED ${Fmt.tanggal(a.ed)}", Konversi.uraikan(a.jumlah, o.kemasan), tebal = true)
                    }
                    if (hasil.cukup) {
                        KotakPesan("Batch dengan ED paling dekat diambil lebih dulu supaya tidak ada obat yang kedaluwarsa di gudang.", Nada.BERHASIL)
                    } else {
                        KotakPesan("Stok tidak cukup. Kurang ${Konversi.uraikan(hasil.kurang, o.kemasan)}. Kurangi jumlahnya.", Nada.BAHAYA)
                    }
                }
            }
        }
    }

    if (pilihObat) {
        DialogPilihObat(
            daftar = daftarObat,
            onPilih = { vm.pilihObat(it); pilihObat = false },
            onTutup = { pilihObat = false },
            keterangan = { ob ->
                val s = stok[ob.id]
                if (s == null || s.stok.saldo <= 0) "Stok habis" else "Ada ${Konversi.uraikan(if (vm.distribusi) s.bisaDipakai else s.stok.saldo, ob.kemasan)}"
            },
        )
    }
}
