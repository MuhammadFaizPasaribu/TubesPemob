package com.kensato.stokobat.util

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kensato.stokobat.StokApp
import com.kensato.stokobat.data.Pengguna
import com.kensato.stokobat.data.Repository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Pengguna yang sedang masuk. Disimpan di memori, jadi menutup aplikasi = masuk ulang. */
object Sesi {
    private val _pengguna = MutableStateFlow<Pengguna?>(null)
    val pengguna: StateFlow<Pengguna?> = _pengguna.asStateFlow()

    /** Pengguna aktif. Dipanggil hanya dari layar setelah login. */
    val aktif: Pengguna get() = _pengguna.value ?: error("Sesi berakhir, silakan masuk lagi")

    fun masuk(p: Pengguna) { _pengguna.value = p }
    fun keluar() { _pengguna.value = null }
}

/** Ukuran huruf di dalam aplikasi (1.0 = normal), bisa diperbesar dari beranda. */
object Tampilan {
    private val _skala = MutableStateFlow(1.0f)
    val skala: StateFlow<Float> = _skala.asStateFlow()
    fun ganti() { _skala.value = if (_skala.value < 1.1f) 1.2f else 1.0f }
}

/** Saluran pesan singkat (snackbar) dari ViewModel ke layar. */
object Pesan {
    private val _aliran = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val aliran: SharedFlow<String> = _aliran.asSharedFlow()
    fun kirim(teks: String) { _aliran.tryEmit(teks) }
}

/**
 * ViewModel dasar: menjalankan aksi; kalau gagal, pesan kesalahan otomatis tampil di snackbar.
 * [akhir] selalu dipanggil (berhasil atau gagal), misalnya untuk mematikan tanda "sedang mengirim".
 */
abstract class VmDasar(protected val repo: Repository = StokApp.repo) : ViewModel() {
    protected fun <T> jalankan(aksi: suspend () -> T, akhir: () -> Unit = {}, berhasil: (T) -> Unit = {}) {
        viewModelScope.launch {
            val hasil = try {
                aksi()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Pesan.kirim(e.message ?: "Terjadi kesalahan")
                return@launch
            } finally {
                akhir()
            }
            berhasil(hasil)
        }
    }
}
