package com.kensato.stokobat.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kensato.stokobat.R

// Arah desain: lihat DESIGN.md. Tampilan meniru kartu stok kertas: latar seperti kertas,
// baris dipisah garis tipis, angka memakai huruf mono, dan hanya ada SATU warna aksen.

// ============================ Token warna ============================

val Kertas = Color(0xFFF7F5EF)       // latar layar
val Permukaan = Color(0xFFFFFFFF)    // bar atas/bawah, isian, lembar, baris daftar
val Redam = Color(0xFFECE8DE)        // bidang netral: tombol -/+, data nonaktif
val Tinta = Color(0xFF1F272E)        // teks utama, ikon (sekitar 14:1 di atas Kertas)
val TintaRedup = Color(0xFF4A5560)   // keterangan (sekitar 7:1)
val Garis = Color(0xFFD9D4C7)        // garis pemisah baris, 1dp
val GarisTegas = Color(0xFF5F6B75)   // bingkai isian dan tombol kedua (sekitar 5:1)
val Aksen = Color(0xFF1B6B3A)        // HANYA tombol utama, pilihan aktif, centang
val AksenLatar = Color(0xFFE4EFE6)   // latar pilihan yang aktif
val Bahaya = Color(0xFFB3261E)       // kedaluwarsa, stok habis, selisih, tolak
val BahayaLatar = Color(0xFFFBE9E7)
val Waspada = Color(0xFF8A5300)      // ED dekat, di bawah minimum, menunggu
val WaspadaLatar = Color(0xFFFCF1DC)

private val skema = lightColorScheme(
    primary = Aksen, onPrimary = Color.White,
    primaryContainer = AksenLatar, onPrimaryContainer = Tinta,
    secondary = Tinta, onSecondary = Color.White,
    secondaryContainer = Redam, onSecondaryContainer = Tinta,
    tertiary = Waspada, onTertiary = Color.White,
    tertiaryContainer = WaspadaLatar, onTertiaryContainer = Tinta,
    error = Bahaya, onError = Color.White,
    errorContainer = BahayaLatar, onErrorContainer = Tinta,
    background = Kertas, onBackground = Tinta,
    surface = Permukaan, onSurface = Tinta,
    surfaceVariant = Redam, onSurfaceVariant = TintaRedup,
    surfaceTint = Permukaan,
    outline = GarisTegas, outlineVariant = Garis,
    surfaceContainerLowest = Permukaan,
    surfaceContainerLow = Color(0xFFFBFAF6),
    surfaceContainer = Color(0xFFF7F5EF),
    surfaceContainerHigh = Color(0xFFF1EEE6),
    surfaceContainerHighest = Color(0xFFECE8DE),
)

// ============================ Huruf ============================

/**
 * Font Atkinson Hyperlegible Next (Braille Institute, lisensi SIL OFL, lihat assets).
 * Dirancang supaya mudah dibaca, termasuk oleh orang dengan penglihatan kurang:
 * angka dan huruf yang mirip seperti 0 dan O, atau 1, l, dan I, dibuat jelas berbeda.
 */
val Atkinson = FontFamily(
    Font(R.font.atkinson_regular, FontWeight.Normal),
    Font(R.font.atkinson_semibold, FontWeight.Medium),
    Font(R.font.atkinson_semibold, FontWeight.SemiBold),
    Font(R.font.atkinson_bold, FontWeight.Bold),
)

/** Atkinson Hyperlegible Mono: setiap digit sama lebar, jadi angka di kolom selalu sejajar. */
val AtkinsonMono = FontFamily(
    Font(R.font.atkinson_mono_regular, FontWeight.Normal),
    Font(R.font.atkinson_mono_semibold, FontWeight.Medium),
    Font(R.font.atkinson_mono_semibold, FontWeight.SemiBold),
    Font(R.font.atkinson_mono_semibold, FontWeight.Bold),
)

/** Gaya angka dan kode (jumlah stok, batch, nomor dokumen, ED). Ciri khas tampilan aplikasi ini. */
object Angka {
    val besar = TextStyle(fontFamily = AtkinsonMono, fontSize = 36.sp, lineHeight = 42.sp, fontWeight = FontWeight.SemiBold)
    val sedang = TextStyle(fontFamily = AtkinsonMono, fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.SemiBold)
    val judul = TextStyle(fontFamily = AtkinsonMono, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold)
    val isi = TextStyle(fontFamily = AtkinsonMono, fontSize = 18.sp, lineHeight = 26.sp)
    val kecil = TextStyle(fontFamily = AtkinsonMono, fontSize = 16.sp, lineHeight = 22.sp)
}

// Skala sekitar 1,25: 14, 16, 18, 22, 28, 36. Isi tetap 18sp demi pengguna 40 tahun ke atas.
private val tipografi = Typography(
    displayLarge = TextStyle(fontFamily = Atkinson, fontSize = 36.sp, lineHeight = 42.sp, fontWeight = FontWeight.Bold),
    displayMedium = TextStyle(fontFamily = Atkinson, fontSize = 36.sp, lineHeight = 42.sp, fontWeight = FontWeight.Bold),
    displaySmall = TextStyle(fontFamily = Atkinson, fontSize = 36.sp, lineHeight = 42.sp, fontWeight = FontWeight.Bold),
    headlineLarge = TextStyle(fontFamily = Atkinson, fontSize = 36.sp, lineHeight = 42.sp, fontWeight = FontWeight.SemiBold),
    headlineMedium = TextStyle(fontFamily = Atkinson, fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.SemiBold),
    headlineSmall = TextStyle(fontFamily = Atkinson, fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.SemiBold),
    titleLarge = TextStyle(fontFamily = Atkinson, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontFamily = Atkinson, fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontFamily = Atkinson, fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontFamily = Atkinson, fontSize = 18.sp, lineHeight = 26.sp),
    bodyMedium = TextStyle(fontFamily = Atkinson, fontSize = 16.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontFamily = Atkinson, fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontFamily = Atkinson, fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontFamily = Atkinson, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    labelSmall = TextStyle(fontFamily = Atkinson, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp),
)

/** Satu ukuran sudut untuk semua: 6dp. */
/**
 * Jarak (kelipatan 4dp). Pengelompokan memakai jarak, bukan kotak:
 * isi satu kelompok rapat ([kecil]/[sedang]), antar-kelompok lega ([bagian]).
 */
object Jarak {
    val mini = 4.dp
    val kecil = 8.dp
    val sedang = 16.dp
    val tepi = 20.dp        // jarak isi ke tepi layar
    val isian = 20.dp       // jarak antar-isian di formulir
    val bagian = 32.dp      // jarak antar-bagian
}

private val bentuk = RoundedCornerShape(6.dp)

/**
 * Tema aplikasi. [skalaHuruf] dikalikan dengan ukuran huruf sistem HP,
 * jadi tombol "Huruf" di beranda bisa memperbesar semua tulisan tanpa mengubah setelan HP.
 */
@Composable
fun StokTheme(skalaHuruf: Float = 1f, content: @Composable () -> Unit) {
    val asli = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(asli.density, asli.fontScale * skalaHuruf)) {
        MaterialTheme(
            colorScheme = skema,
            typography = tipografi,
            shapes = Shapes(extraSmall = bentuk, small = bentuk, medium = bentuk, large = bentuk, extraLarge = bentuk),
            content = content,
        )
    }
}
