package com.kensato.stokobat.util

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kensato.stokobat.StokApp
import com.kensato.stokobat.data.Pengguna
import com.kensato.stokobat.data.Repository
import com.kensato.stokobat.ui.theme.peranAktif
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

object Sesi {
    private val _pengguna = MutableStateFlow<Pengguna?>(null)
    val pengguna: StateFlow<Pengguna?> = _pengguna.asStateFlow()

    val aktif: Pengguna get() = _pengguna.value ?: error("Sesi berakhir, silakan masuk lagi")

    fun masuk(p: Pengguna) {
        peranAktif = p.peran
        _pengguna.value = p
    }

    fun keluar() {
        peranAktif = null
        _pengguna.value = null
    }

    fun perbarui(p: Pengguna?) {
        if (p == null || !p.aktif) keluar() else masuk(p)
    }
}

object Tampilan {
    private val _skala = MutableStateFlow(1.0f)
    val skala: StateFlow<Float> = _skala.asStateFlow()
    fun ganti() { _skala.value = if (_skala.value < 1.1f) 1.2f else 1.0f }
}

object Pesan {
    private val _aliran = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val aliran: SharedFlow<String> = _aliran.asSharedFlow()
    fun kirim(teks: String) { _aliran.tryEmit(teks) }
}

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
