package com.mttakao.resimemo.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

object ExportFileHelper {
    private const val EXPORT_DIR = "exports"

    fun exportDirectory(context: Context): File =
        File(context.filesDir, EXPORT_DIR).also { it.mkdirs() }

    fun createExportFile(context: Context, fileName: String): File =
        File(exportDirectory(context), fileName)

    fun shareFile(context: Context, file: File, mimeType: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, null))
    }
}
