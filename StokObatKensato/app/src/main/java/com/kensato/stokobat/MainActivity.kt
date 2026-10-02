package com.kensato.stokobat

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kensato.stokobat.ui.AplikasiStok
import com.kensato.stokobat.ui.theme.StokTheme
import com.kensato.stokobat.util.Tampilan

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        setContent {
            val skala by Tampilan.skala.collectAsStateWithLifecycle()
            StokTheme(skalaHuruf = skala) { AplikasiStok() }
        }
    }
}
