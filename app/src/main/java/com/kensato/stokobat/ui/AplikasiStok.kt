package com.kensato.stokobat.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Approval
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavType
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.kensato.stokobat.StokApp
import com.kensato.stokobat.domain.Izin
import com.kensato.stokobat.domain.Peran
import com.kensato.stokobat.ui.akun.LayarAkun
import com.kensato.stokobat.ui.beranda.LayarBeranda
import com.kensato.stokobat.ui.theme.Aksen
import com.kensato.stokobat.ui.theme.AksenLatar
import com.kensato.stokobat.ui.theme.Garis
import com.kensato.stokobat.ui.theme.Kertas
import com.kensato.stokobat.ui.theme.Permukaan
import com.kensato.stokobat.ui.theme.TintaRedup
import com.kensato.stokobat.ui.theme.Waspada
import com.kensato.stokobat.ui.dokumen.LayarDokumen
import com.kensato.stokobat.ui.dokumen.LayarRiwayat
import com.kensato.stokobat.ui.dokumen.LayarVerifikasi
import com.kensato.stokobat.ui.keluar.LayarKeluar
import com.kensato.stokobat.ui.laporan.LayarAudit
import com.kensato.stokobat.ui.laporan.LayarLaporan
import com.kensato.stokobat.ui.master.LayarFormObat
import com.kensato.stokobat.ui.master.LayarMaster
import com.kensato.stokobat.ui.masuk.LayarMasuk
import com.kensato.stokobat.ui.opname.LayarOpname
import com.kensato.stokobat.ui.opname.LayarPilihOpname
import com.kensato.stokobat.ui.pengguna.LayarPengguna
import com.kensato.stokobat.ui.permintaan.LayarPermintaan
import com.kensato.stokobat.ui.stok.LayarDetailObat
import com.kensato.stokobat.ui.stok.LayarStok
import com.kensato.stokobat.ui.terima.LayarTerima
import com.kensato.stokobat.util.Pesan
import com.kensato.stokobat.util.Sesi
import kotlinx.coroutines.flow.collectLatest

@Composable
fun AplikasiStok() {
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        Pesan.aliran.collectLatest { teks ->
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(teks, withDismissAction = true, duration = SnackbarDuration.Long)
        }
    }
    val pengguna by Sesi.pengguna.collectAsStateWithLifecycle()
    CompositionLocalProvider(LocalSnackbar provides snackbar) {
        val p = pengguna
        if (p == null) LayarMasuk() else key(p.id) { NavigasiUtama() }
    }
}

private val argId = listOf(navArgument("id") { type = NavType.LongType })
private fun NavBackStackEntry.idArg(): Long = arguments?.getLong("id") ?: 0L

private data class TabUtama(val rute: String, val label: String, val ikon: ImageVector)

private val TAB_BERANDA = TabUtama("beranda", "Beranda", Icons.Filled.Home)
private val TAB_STOK = TabUtama("stok", "Stok", Icons.Filled.Inventory2)
private val TAB_DOKUMEN = TabUtama("riwayat", "Dokumen", Icons.AutoMirrored.Filled.ReceiptLong)
private val TAB_AKUN = TabUtama("akun", "Akun", Icons.Filled.AccountCircle)

private fun tabUntuk(peran: String?): List<TabUtama> = when (peran) {
    Peran.KEPALA -> listOf(
        TAB_BERANDA, TabUtama("verifikasi", "Persetujuan", Icons.Filled.Approval), TAB_STOK,
        TabUtama("laporan", "Laporan", Icons.Filled.Assessment), TAB_AKUN,
    )
    Peran.APOTEKER -> listOf(TAB_BERANDA, TabUtama("verifikasi", "Verifikasi", Icons.Filled.FactCheck), TAB_STOK, TAB_DOKUMEN, TAB_AKUN)
    else -> listOf(TAB_BERANDA, TAB_STOK, TAB_DOKUMEN, TAB_AKUN)
}

@Composable
private fun NavigasiUtama() {
    val nav = rememberNavController()
    val kembali: () -> Unit = { nav.popBackStack() }
    val entri by nav.currentBackStackEntryAsState()
    val saya = Sesi.pengguna.collectAsStateWithLifecycle().value
    val peran = saya?.peran
    val tabs = remember(peran) { tabUntuk(peran) }
    val bolehCatat = Izin.catatTransaksi(peran)

    fun tabDari(rute: String?): TabUtama? = tabs.firstOrNull { rute != null && rute.substringBefore("?") == it.rute }
    val tabAktif = tabDari(entri?.destination?.route)

    fun kembaliKecualiTab(rute: String): (() -> Unit)? = if (tabDari(rute) != null) null else kembali

    val menunggu by remember { StokApp.repo.dokumenMenunggu() }.collectAsStateWithLifecycle(emptyList())
    val perluKeputusan = menunggu.count { Izin.bolehPutuskan(peran, it.dokumen.status) }

    fun bukaTab(rute: String, pulihkan: Boolean = true) {
        nav.navigate(rute) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = pulihkan
        }
    }

    Scaffold(
        containerColor = Kertas,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (tabAktif != null) {
                Column {
                    HorizontalDivider(color = Garis)
                    NavigationBar(containerColor = Permukaan, tonalElevation = 0.dp) {
                        tabs.forEach { t ->
                            val badge = if (t.rute == "verifikasi") perluKeputusan else 0
                            NavigationBarItem(
                                selected = t == tabAktif,
                                onClick = { if (t != tabAktif) bukaTab(t.rute) },
                                icon = {
                                    if (badge > 0) {
                                        BadgedBox(badge = { Badge(containerColor = Waspada) { Text("$badge") } }) { Icon(t.ikon, contentDescription = null) }
                                    } else {
                                        Icon(t.ikon, contentDescription = null)
                                    }
                                },
                                label = { TeksMuat(t.label, MaterialTheme.typography.labelMedium.copy(fontSize = 14.sp, lineHeight = 18.sp)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = Aksen, selectedTextColor = Aksen, indicatorColor = AksenLatar,
                                    unselectedIconColor = TintaRedup, unselectedTextColor = TintaRedup,
                                ),
                            )
                        }
                    }
                }
            }
        },
    ) { pad ->
        NavHost(
            navController = nav,
            startDestination = "beranda",
            modifier = Modifier.padding(pad).consumeWindowInsets(pad),
        ) {
            composable("beranda") {
                LayarBeranda(buka = { rute ->
                    if (tabDari(rute) != null) bukaTab(rute, pulihkan = false) else nav.navigate(rute)
                })
            }
            composable(
                "stok?filter={filter}",
                arguments = listOf(navArgument("filter") { type = NavType.StringType; nullable = true; defaultValue = null }),
            ) { e ->
                LayarStok(
                    e.arguments?.getString("filter"),
                    onBukaObat = { nav.navigate("obat/$it") },
                    onOpname = if (bolehCatat) ({ nav.navigate("opname") }) else null,
                )
            }
            composable(
                "riwayat?saring={saring}",
                arguments = listOf(navArgument("saring") { type = NavType.StringType; nullable = true; defaultValue = null }),
            ) { e ->
                LayarRiwayat(
                    onKembali = kembaliKecualiTab("riwayat"),
                    onBuka = { nav.navigate("dokumen/$it") },
                    saringAwal = e.arguments?.getString("saring"),
                )
            }
            composable("verifikasi") { LayarVerifikasi(onKembali = kembaliKecualiTab("verifikasi"), onBuka = { nav.navigate("dokumen/$it") }) }
            composable("laporan") {
                LayarLaporan(
                    onKembali = kembaliKecualiTab("laporan"),
                    onAudit = { nav.navigate("audit") },
                    onDokumen = { nav.navigate("riwayat") },
                )
            }
            composable("akun") {
                LayarAkun(
                    onMaster = { nav.navigate("master") },
                    onAudit = { nav.navigate("audit") },
                    onPengguna = { nav.navigate("pengguna") },
                )
            }

            composable("terima") { LayarTerima(null, onKembali = kembali) }
            composable("terima/{id}", arguments = argId) { e -> LayarTerima(e.idArg(), onKembali = kembali) }
            composable("keluar") { LayarKeluar(onKembali = kembali) }
            composable("obat/{id}", arguments = argId) { e ->
                LayarDetailObat(
                    e.idArg(), onKembali = kembali,
                    onOpname = if (bolehCatat) ({ id: Long -> nav.navigate("opname/$id") }) else null,
                    bolehMinta = Izin.mintaObat(peran),
                )
            }
            composable("opname") { LayarPilihOpname(onKembali = kembali, onPilih = { nav.navigate("opname/$it") }) }
            composable("opname/{id}", arguments = argId) { e -> LayarOpname(e.idArg(), onKembali = kembali) }
            composable("dokumen/{id}", arguments = argId) { e -> LayarDokumen(e.idArg(), onKembali = kembali) }
            composable("audit") { LayarAudit(onKembali = kembali) }
            composable("master") { LayarMaster(onKembali = kembali, onObat = { nav.navigate("master/obat/$it") }) }
            composable("master/obat/{id}", arguments = argId) { e -> LayarFormObat(e.idArg(), onKembali = kembali) }
            composable("pengguna") { LayarPengguna(onKembali = kembali) }
            composable("permintaan") { LayarPermintaan(onKembali = kembali, onTerima = { nav.navigate("terima/$it") }) }
        }
    }
}
