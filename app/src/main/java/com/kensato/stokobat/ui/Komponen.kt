@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.kensato.stokobat.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kensato.stokobat.domain.Golongan
import com.kensato.stokobat.domain.JenisDokumen
import com.kensato.stokobat.domain.Kemasan
import com.kensato.stokobat.domain.Peran
import com.kensato.stokobat.domain.Konversi
import com.kensato.stokobat.domain.StatusDokumen
import com.kensato.stokobat.domain.Tingkat
import com.kensato.stokobat.ui.theme.*
import com.kensato.stokobat.util.Fmt
import com.kensato.stokobat.util.Waktu
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.YearMonth

val LocalSnackbar = staticCompositionLocalOf { SnackbarHostState() }

fun Modifier.isiLayar(padding: PaddingValues): Modifier =
    this.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding()

data class TabMenu(val label: String, val ikon: ImageVector, val badge: Int = 0)

fun ikonPeran(peran: String?): ImageVector = when (peran) {
    Peran.KEPALA -> Icons.Filled.AdminPanelSettings
    Peran.APOTEKER -> Icons.Filled.LocalPharmacy
    Peran.PETUGAS -> Icons.Filled.Inventory2
    else -> Icons.Filled.Person
}

@Composable
fun TandaPeran(peran: String?, diAtasKepala: Boolean = false, modifier: Modifier = Modifier) {
    val t = WarnaPeran.dari(peran)
    if (t.nama.isEmpty()) return
    val isi = if (diAtasKepala) Color.White else t.aksen
    Row(
        modifier
            .clip(MaterialTheme.shapes.small)
            .background(if (diAtasKepala) Color.White.copy(alpha = 0.16f) else t.aksenLatar)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(ikonPeran(peran), contentDescription = null, tint = isi, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(t.nama, style = MaterialTheme.typography.labelMedium, color = isi, maxLines = 1)
    }
}

@Composable
fun AvatarPeran(nama: String, peran: String?, ukuran: Dp = 52.dp) {
    val t = WarnaPeran.dari(peran)
    Box(
        Modifier.size(ukuran).clip(MaterialTheme.shapes.small).background(t.aksen),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            nama.split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() },
            style = Angka.isi, color = Color.White,
        )
    }
}

@Composable
fun LayarDasar(
    judul: String,
    subjudul: String? = null,
    onKembali: (() -> Unit)? = null,
    tabs: List<TabMenu> = emptyList(),
    tabAktif: Int = 0,
    onTab: (Int) -> Unit = {},
    aksi: (@Composable RowScope.() -> Unit)? = null,
    bawah: (@Composable () -> Unit)? = null,
    tandaPeran: Boolean = onKembali == null,
    isi: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        topBar = {
            Column(Modifier.background(Kepala).statusBarsPadding()) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(start = if (onKembali != null) 4.dp else Jarak.tepi, end = 12.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onKembali != null) {
                        IconButton(onClick = onKembali, modifier = Modifier.size(52.dp)) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali", tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                        Spacer(Modifier.width(4.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(judul, style = MaterialTheme.typography.titleLarge, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (subjudul != null) {
                            Text(subjudul, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (tandaPeran && peranAktif != null) {
                        Spacer(Modifier.width(8.dp))
                        TandaPeran(peranAktif, diAtasKepala = true)
                    }
                    if (aksi != null) {
                        CompositionLocalProvider(LocalContentColor provides Color.White) { aksi(this) }
                    }
                }
                if (tabs.isNotEmpty()) {
                    TabRow(
                        selectedTabIndex = tabAktif, containerColor = Permukaan, contentColor = Aksen,
                        divider = { HorizontalDivider(color = Garis) },
                    ) {
                        tabs.forEachIndexed { i, t ->
                            Tab(
                                selected = i == tabAktif,
                                onClick = { onTab(i) },
                                modifier = Modifier.heightIn(min = 56.dp),
                                selectedContentColor = Aksen,
                                unselectedContentColor = TintaRedup,
                                text = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(t.ikon, contentDescription = null, modifier = Modifier.size(20.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(t.label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                                        if (t.badge > 0) {
                                            Spacer(Modifier.width(6.dp))
                                            Text("${t.badge}", style = Angka.kecil, color = Waspada)
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }
        },
        bottomBar = {
            if (bawah != null) {
                Column(Modifier.background(Permukaan)) {
                    HorizontalDivider(color = Garis)
                    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Jarak.tepi, vertical = Jarak.sedang)) { bawah() }
                }
            }
        },
        snackbarHost = { SnackbarHost(LocalSnackbar.current) },
        containerColor = Kertas,
        content = isi,
    )
}

@Composable
fun TombolUtama(teks: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, ikon: ImageVector? = null) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().heightIn(min = 56.dp),
        shape = MaterialTheme.shapes.small,
        colors = ButtonDefaults.buttonColors(
            containerColor = Aksen, contentColor = Color.White,
            disabledContainerColor = Redam, disabledContentColor = TintaRedup,
        ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    ) {
        if (ikon != null) {
            Icon(ikon, contentDescription = null)
            Spacer(Modifier.width(10.dp))
        }
        Text(teks, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}

@Composable
fun TombolKedua(
    teks: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    ikon: ImageVector? = null,
    warna: Color = Tinta,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().heightIn(min = 56.dp),
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.5.dp, if (!enabled) Garis else if (warna == Tinta) GarisTegas else warna),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = Permukaan, contentColor = warna, disabledContentColor = TintaRedup),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
    ) {
        if (ikon != null) {
            Icon(ikon, contentDescription = null)
            Spacer(Modifier.width(10.dp))
        }
        Text(teks, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}

@Composable
fun AksiBesar(judul: String, keterangan: String, ikon: ImageVector, onClick: () -> Unit, utama: Boolean, modifier: Modifier = Modifier) {
    val isi = if (utama) Color.White else Tinta
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 128.dp),
        shape = MaterialTheme.shapes.small,
        color = if (utama) Aksen else Permukaan,
        contentColor = isi,
        border = if (utama) null else BorderStroke(1.5.dp, GarisTegas),
    ) {
        Column(Modifier.padding(horizontal = Jarak.sedang, vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(Jarak.kecil)) {
            Icon(ikon, contentDescription = null, tint = isi, modifier = Modifier.size(32.dp))
            Spacer(Modifier.weight(1f, fill = false))
            Text(judul, style = MaterialTheme.typography.titleMedium, color = isi)
            Text(keterangan, style = MaterialTheme.typography.bodyMedium, color = if (utama) Color.White else TintaRedup)
        }
    }
}

@Composable
fun BarisDaftar(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    penanda: Color? = null,
    latar: Color = Permukaan,
    isi: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth().background(latar)) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .then(
                    if (penanda != null) {
                        Modifier.drawBehind {
                            val jarak = 12.dp.toPx()
                            drawRoundRect(
                                color = penanda,
                                topLeft = Offset(0f, jarak),
                                size = Size(4.dp.toPx(), (size.height - 2 * jarak).coerceAtLeast(8.dp.toPx())),
                                cornerRadius = CornerRadius(2.dp.toPx()),
                            )
                        }
                    } else {
                        Modifier
                    },
                )
                .padding(horizontal = Jarak.sedang, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Jarak.kecil), content = isi)
            if (onClick != null) {
                Spacer(Modifier.width(Jarak.kecil))
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = TintaRedup)
            }
        }
        HorizontalDivider(Modifier.padding(start = Jarak.sedang), color = Garis)
    }
}

@Composable
fun AwalDaftar() = HorizontalDivider(color = Garis)

@Composable
fun TombolMenu(judul: String, ikon: ImageVector, onClick: () -> Unit, badge: Int = 0, warna: Color = Tinta) {
    BarisDaftar(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(ikon, contentDescription = null, tint = warna, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(Jarak.sedang))
            Column(Modifier.weight(1f)) {
                Text(judul, style = MaterialTheme.typography.titleMedium, color = Tinta)
            }
            if (badge > 0) {
                Column(horizontalAlignment = Alignment.End) {
                    Text("$badge", style = Angka.judul, color = Waspada)
                    Text("menunggu", style = MaterialTheme.typography.bodySmall, color = Waspada)
                }
            }
        }
    }
}

data class GayaStatus(val label: String, val ikon: ImageVector, val aksen: Color)

fun gayaDokumen(status: String, sederhana: Boolean = false): GayaStatus = when (status) {
    StatusDokumen.MENUNGGU ->
        GayaStatus(if (sederhana) "Menunggu persetujuan" else "Diperiksa apoteker", Icons.Filled.HourglassEmpty, Waspada)
    StatusDokumen.DITERUSKAN ->
        GayaStatus(if (sederhana) "Menunggu persetujuan" else "Lolos apoteker, menunggu kepala", Icons.Filled.HourglassTop, Waspada)
    StatusDokumen.FINAL -> GayaStatus("Disetujui, stok berubah", Icons.Filled.CheckCircle, Aksen)
    StatusDokumen.DITOLAK -> GayaStatus(if (sederhana) "Permintaan ditolak" else "Ditolak", Icons.Filled.Cancel, Bahaya)
    else -> GayaStatus("Dibatalkan", Icons.Filled.Block, TintaRedup)
}

fun ikonJenis(jenis: String): ImageVector = when (jenis) {
    JenisDokumen.TERIMA -> Icons.Filled.MoveToInbox
    JenisDokumen.DISTRIBUSI -> Icons.Filled.LocalShipping
    JenisDokumen.RETUR -> Icons.Filled.Replay
    JenisDokumen.PEMUSNAHAN -> Icons.Filled.DeleteForever
    else -> Icons.Filled.Checklist
}

@Composable
fun ChipStatus(g: GayaStatus, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(g.ikon, contentDescription = null, tint = g.aksen, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(6.dp))
        Text(g.label, style = MaterialTheme.typography.labelMedium, color = g.aksen)
    }
}

@Composable
fun LabelKecil(teks: String, aksen: Color, ikon: ImageVector? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (ikon != null) {
            Icon(ikon, contentDescription = null, tint = aksen, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
        }
        Text(teks, style = MaterialTheme.typography.labelMedium, color = aksen)
    }
}

@Composable
fun LabelObat(lasa: Boolean, highAlert: Boolean, golongan: String = Golongan.KERAS) {
    val khusus = golongan in Golongan.KHUSUS
    if (!lasa && !highAlert && !khusus) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (highAlert) LabelKecil("High alert", Bahaya, Icons.Filled.Warning)
        if (lasa) LabelKecil("LASA, nama/rupa mirip", Waspada, Icons.Filled.Visibility)
        if (khusus) LabelKecil(Golongan.label(golongan), Tinta, Icons.Filled.Lock)
    }
}

@Composable
fun NamaObat(
    nama: String,
    kekuatan: String,
    keterangan: String? = null,
    lasa: Boolean = false,
    highAlert: Boolean = false,
    golongan: String = Golongan.KERAS,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("$nama $kekuatan", style = MaterialTheme.typography.titleMedium, color = Tinta)
        if (keterangan != null) Text(keterangan, style = MaterialTheme.typography.bodyMedium, color = TintaRedup)
        LabelObat(lasa, highAlert, golongan)
    }
}

enum class Nada { INFO, BERHASIL, PERINGATAN, BAHAYA }

@Composable
fun KotakPesan(teks: String, nada: Nada = Nada.INFO, judul: String? = null, modifier: Modifier = Modifier) {
    val (latar, aksen, ikon) = when (nada) {
        Nada.INFO -> Triple(Color.Transparent, TintaRedup, Icons.Filled.Info)
        Nada.BERHASIL -> Triple(Color.Transparent, Aksen, Icons.Filled.CheckCircle)
        Nada.PERINGATAN -> Triple(WaspadaLatar, Waspada, Icons.Filled.Warning)
        Nada.BAHAYA -> Triple(BahayaLatar, Bahaya, Icons.Filled.Error)
    }
    val polos = nada == Nada.INFO || nada == Nada.BERHASIL
    Row(
        modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .background(latar)
            .padding(if (polos) PaddingValues(vertical = Jarak.mini) else PaddingValues(horizontal = Jarak.sedang, vertical = 20.dp)),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(ikon, contentDescription = null, tint = aksen, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(Jarak.mini)) {
            if (judul != null) Text(judul, style = MaterialTheme.typography.titleSmall, color = Tinta)
            Text(
                teks,
                style = if (nada == Nada.INFO) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
                color = if (nada == Nada.INFO) TintaRedup else Tinta,
            )
        }
    }
}

@Composable
fun IndikatorLangkah(sekarang: Int, judul: List<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("LANGKAH ${sekarang + 1} DARI ${judul.size}", style = MaterialTheme.typography.labelSmall, color = TintaRedup)
        Text(judul[sekarang], style = MaterialTheme.typography.titleLarge, color = Tinta)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            judul.indices.forEach { i ->
                Box(Modifier.weight(1f).height(4.dp).background(if (i <= sekarang) Aksen else Garis))
            }
        }
    }
}

@Composable
fun Kartu(
    modifier: Modifier = Modifier,
    judul: String? = null,
    latar: Color = Permukaan,
    onClick: (() -> Unit)? = null,
    isi: @Composable ColumnScope.() -> Unit,
) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .background(latar)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(horizontal = Jarak.tepi, vertical = Jarak.atas), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            if (judul != null) Text(judul.uppercase(), style = MaterialTheme.typography.labelSmall, color = TintaRedup)
            isi()
        }
        if (onClick != null) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = TintaRedup, modifier = Modifier.padding(end = Jarak.kecil))
        }
    }
}

@Composable
fun KartuPilihan(dipilih: Boolean, onPilih: () -> Unit, enabled: Boolean = true, isi: @Composable ColumnScope.() -> Unit) {
    val bentuk = MaterialTheme.shapes.small
    Row(
        Modifier
            .fillMaxWidth()
            .clip(bentuk)
            .background(if (!enabled) Redam else if (dipilih) AksenLatar else Permukaan)
            .border(if (dipilih) 2.dp else 1.dp, if (dipilih) Aksen else GarisTegas, bentuk)
            .clickable(enabled = enabled, role = Role.RadioButton, onClick = onPilih)
            .padding(horizontal = 12.dp, vertical = Jarak.sedang),
        verticalAlignment = Alignment.Top,
    ) {
        RadioButton(selected = dipilih, onClick = null, enabled = enabled, colors = RadioButtonDefaults.colors(selectedColor = Aksen, unselectedColor = GarisTegas))
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp), content = isi)
    }
}

@Composable
fun BarisInfo(label: String, nilai: String, modifier: Modifier = Modifier, tebal: Boolean = false, angka: Boolean = false) {
    Column(modifier.padding(vertical = 2.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = TintaRedup)
        Text(
            nilai,
            style = if (angka) Angka.isi else MaterialTheme.typography.bodyLarge,
            fontWeight = if (tebal) FontWeight.SemiBold else null,
            color = Tinta,
        )
    }
}

@Composable
fun KolomAngka(label: String, nilai: String, modifier: Modifier = Modifier, warna: Color = Tinta, besar: Boolean = false) {
    Column(modifier, horizontalAlignment = Alignment.End) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = TintaRedup)
        Text(nilai, style = if (besar) Angka.judul else Angka.isi, color = warna, textAlign = TextAlign.End)
    }
}

@Composable
fun BarisIkon(ikon: ImageVector, label: String, nilai: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(ikon, contentDescription = null, tint = Tinta, modifier = Modifier.size(26.dp))
        Spacer(Modifier.width(12.dp))
        BarisInfo(label, nilai)
    }
}

@Composable
fun BarisMemuat(teks: String) {
    Row(Modifier.heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(modifier = Modifier.size(28.dp), color = Aksen, strokeWidth = 3.dp)
        Spacer(Modifier.width(12.dp))
        Text(teks, style = MaterialTheme.typography.bodyLarge, color = Tinta)
    }
}

@Composable
fun BarisCentang(teks: String, dicentang: Boolean, onUbah: (Boolean) -> Unit, enabled: Boolean = true, keterangan: String? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(MaterialTheme.shapes.small)
            .toggleable(value = dicentang, enabled = enabled, role = Role.Checkbox, onValueChange = onUbah)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = dicentang, onCheckedChange = null, enabled = enabled,
            colors = CheckboxDefaults.colors(checkedColor = Aksen, uncheckedColor = GarisTegas, checkmarkColor = Color.White),
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(teks, style = MaterialTheme.typography.bodyLarge, color = Tinta)
            if (keterangan != null) Text(keterangan, style = MaterialTheme.typography.bodyMedium, color = TintaRedup)
        }
    }
}

@Composable
fun JudulBagian(teks: String, modifier: Modifier = Modifier) {
    Text(
        teks.uppercase(), style = MaterialTheme.typography.labelSmall, color = TintaRedup,
        modifier = modifier.padding(top = Jarak.sedang, bottom = Jarak.mini),
    )
}

@Composable
fun Kosong(teks: String, ikon: ImageVector = Icons.Filled.Info) {
    Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(ikon, contentDescription = null, tint = TintaRedup, modifier = Modifier.size(40.dp))
        Spacer(Modifier.height(12.dp))
        Text(teks, style = MaterialTheme.typography.bodyLarge, color = TintaRedup, textAlign = TextAlign.Center)
    }
}

@Composable
fun DialogKonfirmasi(
    judul: String,
    isi: String?,
    teksYa: String,
    onYa: () -> Unit,
    onBatal: () -> Unit,
    warnaYa: Color = Aksen,
    tambahan: (@Composable ColumnScope.() -> Unit)? = null,
) {
    AlertDialog(
        onDismissRequest = onBatal,
        title = { Text(judul, style = MaterialTheme.typography.titleLarge, color = Tinta) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!isi.isNullOrBlank()) Text(isi, style = MaterialTheme.typography.bodyLarge, color = Tinta)
                tambahan?.invoke(this)
            }
        },
        confirmButton = {
            Button(
                onClick = onYa, modifier = Modifier.heightIn(min = 48.dp), shape = MaterialTheme.shapes.small,
                colors = ButtonDefaults.buttonColors(containerColor = warnaYa, contentColor = Color.White),
            ) { Text(teksYa) }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onBatal, modifier = Modifier.heightIn(min = 48.dp), shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.5.dp, GarisTegas),
            ) { Text("Batal", color = Tinta) }
        },
        shape = MaterialTheme.shapes.small,
        containerColor = Permukaan,
    )
}

enum class JenisIsian { TEKS, POLOS, ANGKA, KODE }

@Composable
private fun warnaIsian() = OutlinedTextFieldDefaults.colors(
    unfocusedBorderColor = GarisTegas, focusedBorderColor = Aksen, focusedLabelColor = Aksen,
    unfocusedContainerColor = Permukaan, focusedContainerColor = Permukaan, cursorColor = Aksen,
    errorBorderColor = Bahaya, errorLabelColor = Bahaya,
)

@Composable
fun Isian(
    label: String,
    nilai: String,
    onUbah: (String) -> Unit,
    modifier: Modifier = Modifier,
    jenis: JenisIsian = JenisIsian.TEKS,
    keterangan: String? = null,
    salah: Boolean = false,
    ikon: ImageVector? = null,
    satuBaris: Boolean = true,
    enabled: Boolean = true,
    imeAction: ImeAction = ImeAction.Default,
) {
    OutlinedTextField(
        value = nilai,
        onValueChange = onUbah,
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        leadingIcon = if (ikon != null) {
            { Icon(ikon, contentDescription = null) }
        } else {
            null
        },
        supportingText = if (keterangan != null) {
            { Text(keterangan, style = MaterialTheme.typography.bodyMedium) }
        } else {
            null
        },
        isError = salah,
        singleLine = satuBaris,
        minLines = if (satuBaris) 1 else 2,
        enabled = enabled,
        textStyle = if (jenis == JenisIsian.KODE || jenis == JenisIsian.ANGKA) Angka.isi else MaterialTheme.typography.bodyLarge,
        shape = MaterialTheme.shapes.small,
        keyboardOptions = KeyboardOptions(
            capitalization = when (jenis) {
                JenisIsian.TEKS -> KeyboardCapitalization.Sentences
                JenisIsian.KODE -> KeyboardCapitalization.Characters
                else -> KeyboardCapitalization.None
            },
            keyboardType = if (jenis == JenisIsian.ANGKA) KeyboardType.Number else KeyboardType.Text,
            imeAction = imeAction,
        ),
        colors = warnaIsian(),
    )
}

@Composable
fun IsianSandi(
    label: String,
    nilai: String,
    onUbah: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    imeAction: ImeAction = ImeAction.Done,
    onSelesai: (() -> Unit)? = null,
) {
    var lihat by rememberSaveable { mutableStateOf(false) }
    OutlinedTextField(
        value = nilai,
        onValueChange = { teks -> onUbah(teks.filterNot { it == '\n' }) },
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
        trailingIcon = {
            IconButton(onClick = { lihat = !lihat }) {
                Icon(
                    if (lihat) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                    contentDescription = if (lihat) "Sembunyikan password" else "Lihat password",
                )
            }
        },
        singleLine = true,
        enabled = enabled,
        visualTransformation = if (lihat) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = imeAction),
        keyboardActions = KeyboardActions(onDone = { onSelesai?.invoke() }),
        textStyle = MaterialTheme.typography.bodyLarge,
        shape = MaterialTheme.shapes.small,
        colors = warnaIsian(),
    )
}

@Composable
private fun KotakPilih(
    onClick: () -> Unit,
    enabled: Boolean,
    salah: Boolean,
    modifier: Modifier = Modifier,
    isi: @Composable RowScope.() -> Unit,
) {
    val bentuk = MaterialTheme.shapes.small
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(bentuk)
            .background(if (enabled) Permukaan else Redam)
            .border(if (salah) 2.dp else 1.dp, if (salah) Bahaya else GarisTegas, bentuk)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = isi,
    )
}

@Composable
fun <T> Pilihan(
    label: String,
    opsi: List<T>,
    terpilih: T?,
    teks: (T) -> String,
    onPilih: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    salah: Boolean = false,
) {
    var buka by remember { mutableStateOf(false) }
    Box(modifier.fillMaxWidth()) {
        KotakPilih(onClick = { buka = true }, enabled = enabled, salah = salah) {
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.bodyMedium, color = TintaRedup)
                Text(if (terpilih != null) teks(terpilih) else "Pilih…", style = MaterialTheme.typography.bodyLarge, color = Tinta)
            }
            Icon(Icons.Filled.ArrowDropDown, contentDescription = null, tint = Tinta)
        }
        DropdownMenu(expanded = buka, onDismissRequest = { buka = false }, containerColor = Permukaan) {
            opsi.forEach { o ->
                DropdownMenuItem(
                    text = { Text(teks(o), style = MaterialTheme.typography.bodyLarge) },
                    onClick = { onPilih(o); buka = false },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }
    }
}

@Composable
fun DialogTanggal(awal: Long?, onPilih: (Long) -> Unit, onTutup: () -> Unit) {
    val mulai = LocalDate.ofEpochDay(awal ?: Waktu.hariIni()).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val state = rememberDatePickerState(initialSelectedDateMillis = mulai)
    DatePickerDialog(
        onDismissRequest = onTutup,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { onPilih(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()) }
                onTutup()
            }) { Text("Pilih", color = Aksen) }
        },
        dismissButton = { TextButton(onClick = onTutup) { Text("Batal", color = Tinta) } },
    ) { DatePicker(state = state) }
}

@Composable
fun IsianTanggal(label: String, nilai: Long?, onPilih: (Long) -> Unit, modifier: Modifier = Modifier, keterangan: String? = null) {
    var buka by remember { mutableStateOf(false) }
    Column(modifier.fillMaxWidth()) {
        KotakPilih(onClick = { buka = true }, enabled = true, salah = false) {
            Icon(Icons.Filled.Event, contentDescription = null, tint = Tinta)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.bodyMedium, color = TintaRedup)
                Text(nilai?.let { Fmt.tanggal(it) } ?: "Pilih tanggal", style = Angka.isi, color = Tinta)
            }
        }
        if (keterangan != null) {
            Text(keterangan, style = MaterialTheme.typography.bodyMedium, color = TintaRedup, modifier = Modifier.padding(start = 16.dp, top = 4.dp))
        }
    }
    if (buka) DialogTanggal(nilai, onPilih) { buka = false }
}

@Composable
fun IsianEd(nilai: Long?, onPilih: (Long) -> Unit, salah: Boolean = false, keterangan: String? = null) {
    val tgl = nilai?.let { LocalDate.ofEpochDay(it) }
    var bulan by remember(nilai) { mutableStateOf(tgl?.monthValue) }
    var tahun by remember(nilai) { mutableStateOf(tgl?.year) }
    var kalender by remember { mutableStateOf(false) }
    val tahunIni = LocalDate.now().year
    fun kirim(b: Int?, t: Int?) {
        if (b != null && t != null) onPilih(YearMonth.of(t, b).atEndOfMonth().toEpochDay())
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Tanggal kedaluwarsa (ED)", style = MaterialTheme.typography.titleSmall, color = Tinta)
        if (keterangan != null) Text(keterangan, style = MaterialTheme.typography.bodyMedium, color = TintaRedup)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Pilihan("Bulan", (1..12).toList(), bulan, { Fmt.namaBulan(it) }, { bulan = it; kirim(it, tahun) }, Modifier.weight(1.4f), salah = salah && bulan == null)
            Pilihan("Tahun", ((tahunIni - 1)..(tahunIni + 7)).toList(), tahun, { "$it" }, { tahun = it; kirim(bulan, it) }, Modifier.weight(1f), salah = salah && tahun == null)
        }
        TextButton(onClick = { kalender = true }, modifier = Modifier.heightIn(min = 48.dp)) {
            Icon(Icons.Filled.Event, contentDescription = null, tint = Tinta)
            Spacer(Modifier.width(8.dp))
            Text(if (nilai != null) "ED tercatat ${Fmt.tanggal(nilai)}. Ubah tanggal persis" else "Ada tanggal lengkap? Pilih di kalender", color = Tinta)
        }
    }
    if (kalender) DialogTanggal(nilai, onPilih) { kalender = false }
}

@Composable
fun IsianJumlah(
    kemasan: Kemasan,
    jumlah: String,
    onJumlah: (String) -> Unit,
    tingkat: Tingkat,
    onTingkat: (Tingkat) -> Unit,
    label: String = "Jumlah",
    salah: Boolean = false,
) {
    val n = jumlah.toIntOrNull() ?: 0
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.titleSmall, color = Tinta)
        if (kemasan.pilihan().size > 1) {
            Text("Hitung dalam satuan:", style = MaterialTheme.typography.bodyMedium, color = TintaRedup)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                kemasan.pilihan().forEach { t ->
                    FilterChip(
                        selected = t == tingkat,
                        onClick = { onTingkat(t) },
                        label = {
                            Text(
                                if (t == Tingkat.KECIL) kemasan.kecil else "${kemasan.nama(t)} (isi ${kemasan.isi(t)})",
                                style = MaterialTheme.typography.labelLarge,
                            )
                        },
                        leadingIcon = if (t == tingkat) {
                            { Icon(Icons.Filled.Check, contentDescription = null) }
                        } else {
                            null
                        },
                        shape = MaterialTheme.shapes.small,
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = Permukaan, labelColor = Tinta,
                            selectedContainerColor = AksenLatar, selectedLabelColor = Tinta, selectedLeadingIconColor = Aksen,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true, selected = t == tingkat,
                            borderColor = GarisTegas, selectedBorderColor = Aksen, borderWidth = 1.dp, selectedBorderWidth = 2.dp,
                        ),
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val warnaTombol = IconButtonDefaults.filledTonalIconButtonColors(containerColor = Redam, contentColor = Tinta)
            FilledTonalIconButton(onClick = { onJumlah((n - 1).coerceAtLeast(0).toString()) }, modifier = Modifier.size(56.dp), shape = MaterialTheme.shapes.small, colors = warnaTombol) {
                Icon(Icons.Filled.Remove, contentDescription = "Kurangi satu")
            }
            OutlinedTextField(
                value = jumlah,
                onValueChange = { baru -> onJumlah(baru.filter { it.isDigit() }.take(6)) },
                modifier = Modifier.weight(1f),
                textStyle = Angka.sedang.copy(textAlign = TextAlign.Center),
                singleLine = true,
                isError = salah,
                shape = MaterialTheme.shapes.small,
                suffix = { Text(kemasan.nama(tingkat), style = MaterialTheme.typography.bodyLarge, color = TintaRedup) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                colors = warnaIsian(),
            )
            FilledTonalIconButton(onClick = { onJumlah((n + 1).toString()) }, modifier = Modifier.size(56.dp), shape = MaterialTheme.shapes.small, colors = warnaTombol) {
                Icon(Icons.Filled.Add, contentDescription = "Tambah satu")
            }
        }
        if (n > 0) {
            val total = n.toLong() * kemasan.isi(tingkat)
            Text(
                if (tingkat == Tingkat.KECIL) "Total ${Fmt.angka(n)} ${kemasan.kecil}"
                else Konversi.kalimat(n, tingkat, kemasan),
                style = Angka.judul, color = Tinta,
            )
            if (tingkat != Tingkat.KECIL && total > 0) {
                Text("Disimpan sebagai ${Fmt.angka(total.toInt())} ${kemasan.kecil}", style = MaterialTheme.typography.bodyMedium, color = TintaRedup)
            }
        }
    }
}

@Composable
fun TeksMuat(teks: String, style: TextStyle, modifier: Modifier = Modifier, minimal: TextUnit = 10.sp) {
    var gaya by remember(teks, style) { mutableStateOf(style) }
    var pas by remember(teks, style) { mutableStateOf(false) }
    Text(
        teks,
        style = gaya,
        maxLines = 1,
        softWrap = false,
        modifier = modifier.drawWithContent { if (pas) drawContent() },
        onTextLayout = { hasil ->
            if (hasil.didOverflowWidth && gaya.fontSize > minimal) gaya = gaya.copy(fontSize = gaya.fontSize * 0.92f)
            else pas = true
        },
    )
}
