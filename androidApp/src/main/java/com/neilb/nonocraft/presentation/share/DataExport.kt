package com.neilb.nonocraft.presentation.share

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

/** Offers the player's data export (a JSON file) in the system share sheet. */
object DataExport {
    /** False when the file couldn't be written (no storage left). */
    fun share(context: Context, fileName: String, json: String): Boolean {
        val uri = runCatching {
            val file = File(context.cacheDir, "share").apply { mkdirs() }.resolve(fileName)
            file.writeText(json)
            FileProvider.getUriForFile(context, "${context.packageName}.share", file)
        }.getOrNull() ?: return false
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(fileName, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, fileName))
        return true
    }
}
