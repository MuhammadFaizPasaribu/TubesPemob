package com.kensato.stokobat.util

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.kensato.stokobat.domain.Csv
import java.io.File

object BagikanFile {
    private const val FOLDER = "bagikan"

    fun csv(konteks: Context, namaFile: String, isi: String, subjek: String) {
        val folder = File(konteks.cacheDir, FOLDER).apply { mkdirs() }
        val file = File(folder, namaFile)
        file.writeText("﻿" + isi, Charsets.UTF_8)
        val uri = FileProvider.getUriForFile(konteks, "${konteks.packageName}.fileprovider", file)
        val kirim = Intent(Intent.ACTION_SEND).apply {
            type = Csv.MIME
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subjek)
            putExtra(Intent.EXTRA_TITLE, namaFile)
            clipData = ClipData.newRawUri(namaFile, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        konteks.startActivity(Intent.createChooser(kirim, "Bagikan laporan (CSV)"))
    }
}
