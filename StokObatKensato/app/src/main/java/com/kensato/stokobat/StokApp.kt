package com.kensato.stokobat

import android.app.Application
import com.kensato.stokobat.data.AppDatabase
import com.kensato.stokobat.data.Repository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Titik awal aplikasi: menyiapkan database, repository, dan data contoh. */
class StokApp : Application() {
    override fun onCreate() {
        super.onCreate()
        repo = Repository(AppDatabase.buat(this))
        latar.launch { runCatching { repo.siapkanDataAwal() } }
    }

    companion object {
        /** Dependency sederhana (manual) yang dipakai semua ViewModel. */
        lateinit var repo: Repository
            private set
        private val latar = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
