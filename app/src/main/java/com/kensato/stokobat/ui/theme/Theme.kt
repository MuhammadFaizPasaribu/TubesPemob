package com.kensato.stokobat.ui.theme

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.kensato.stokobat.domain.Peran

val Kertas = Color(0xFFEEF1F4)
val Permukaan = Color(0xFFFFFFFF)
val Redam = Color(0xFFE6EAEE)
val Tinta = Color(0xFF1F272E)
val TintaRedup = Color(0xFF4A5560)
val Garis = Color(0xFFD5DBE1)
val GarisTegas = Color(0xFF5F6B75)
val Bahaya = Color(0xFFB3261E)
val BahayaLatar = Color(0xFFFBE9E7)
val Waspada = Color(0xFF8A5300)
val WaspadaLatar = Color(0xFFFCF1DC)

data class TemaPeran(val nama: String, val kepala: Color, val aksen: Color, val aksenLatar: Color)

object WarnaPeran {
    val Kepala = TemaPeran("Kepala instalasi", kepala = Color(0xFF3E1F5E), aksen = Color(0xFF5B2D8A), aksenLatar = Color(0xFFEEE7F6))

    val Apoteker = TemaPeran("Apoteker", kepala = Color(0xFF14532D), aksen = Color(0xFF1B6B3A), aksenLatar = Color(0xFFE2F0E6))

    val Petugas = TemaPeran("Petugas gudang", kepala = Color(0xFF173B78), aksen = Color(0xFF1F4E9C), aksenLatar = Color(0xFFE3EBF8))

    val Netral = TemaPeran("", kepala = Color(0xFF22313D), aksen = Color(0xFF2F4858), aksenLatar = Color(0xFFE3E9EE))

    fun dari(peran: String?): TemaPeran = when (peran) {
        Peran.KEPALA -> Kepala
        Peran.APOTEKER -> Apoteker
        Peran.PETUGAS -> Petugas
        else -> Netral
    }
}

var peranAktif by mutableStateOf<String?>(null)

val temaAktif: TemaPeran get() = WarnaPeran.dari(peranAktif)

val Kepala: Color get() = temaAktif.kepala

val Aksen: Color get() = temaAktif.aksen

val AksenLatar: Color get() = temaAktif.aksenLatar

private fun skema(t: TemaPeran) = lightColorScheme(
    primary = t.aksen, onPrimary = Color.White,
    primaryContainer = t.aksenLatar, onPrimaryContainer = Tinta,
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
    surfaceContainerLow = Color(0xFFF8F9FB),
    surfaceContainer = Color(0xFFF3F5F7),
    surfaceContainerHigh = Color(0xFFEEF1F4),
    surfaceContainerHighest = Color(0xFFE6EAEE),
)

val Atkinson = FontFamily(
    Font(R.font.atkinson_regular, FontWeight.Normal),
    Font(R.font.atkinson_semibold, FontWeight.Medium),
    Font(R.font.atkinson_semibold, FontWeight.SemiBold),
    Font(R.font.atkinson_bold, FontWeight.Bold),
)

val AtkinsonMono = FontFamily(
    Font(R.font.atkinson_mono_regular, FontWeight.Normal),
    Font(R.font.atkinson_mono_semibold, FontWeight.Medium),
    Font(R.font.atkinson_mono_semibold, FontWeight.SemiBold),
    Font(R.font.atkinson_mono_semibold, FontWeight.Bold),
)

object Angka {
    val besar = TextStyle(fontFamily = AtkinsonMono, fontSize = 36.sp, lineHeight = 42.sp, fontWeight = FontWeight.SemiBold)
    val sedang = TextStyle(fontFamily = AtkinsonMono, fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.SemiBold)
    val judul = TextStyle(fontFamily = AtkinsonMono, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold)
    val isi = TextStyle(fontFamily = AtkinsonMono, fontSize = 18.sp, lineHeight = 26.sp)
    val kecil = TextStyle(fontFamily = AtkinsonMono, fontSize = 16.sp, lineHeight = 22.sp)
}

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
    bodyLarge = TextStyle(fontFamily = Atkinson, fontSize = 18.sp, lineHeight = 27.sp),
    bodyMedium = TextStyle(fontFamily = Atkinson, fontSize = 16.sp, lineHeight = 24.sp),
    bodySmall = TextStyle(fontFamily = Atkinson, fontSize = 14.sp, lineHeight = 21.sp),
    labelLarge = TextStyle(fontFamily = Atkinson, fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontFamily = Atkinson, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    labelSmall = TextStyle(fontFamily = Atkinson, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp),
)

object Jarak {
    val mini = 4.dp
    val kecil = 12.dp
    val sedang = 16.dp
    val tepi = 20.dp
    val isian = 24.dp
    val bagian = 48.dp
    val atas = 24.dp
    val bawah = 40.dp

    val isiLayar = PaddingValues(start = tepi, end = tepi, top = atas, bottom = bawah)
}

private val bentuk = RoundedCornerShape(6.dp)

@Composable
fun StokTheme(skalaHuruf: Float = 1f, content: @Composable () -> Unit) {
    val asli = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(asli.density, asli.fontScale * skalaHuruf)) {
        val tema = temaAktif
        MaterialTheme(
            colorScheme = remember(tema) { skema(tema) },
            typography = tipografi,
            shapes = Shapes(extraSmall = bentuk, small = bentuk, medium = bentuk, large = bentuk, extraLarge = bentuk),
            content = content,
        )
    }
}
