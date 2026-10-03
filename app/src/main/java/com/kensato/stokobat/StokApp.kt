package com.kensato.stokobat

import android.app.Application
import android.util.Log
import com.kensato.stokobat.data.AppDatabase
import com.kensato.stokobat.data.Repository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class StokApp : Application() {
    override fun onCreate() {
        super.onCreate()
        repo = Repository(AppDatabase.buat(this))
        latar.launch {
            runCatching { repo.siapkanDataAwal() }
                .onFailure { Log.e("StokApp", "Gagal mengisi data contoh", it) }
        }
    }

    companion object {
        lateinit var repo: Repository
            private set
        private val latar = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
