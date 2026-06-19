package com.mttakao.resimemo.util

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

object OcrDebugShareHelper {

    private const val DEBUG_DIR = "debug"
    private const val MAX_RETAINED_FILES = 5
    const val MIME_TEXT_PLAIN = "text/plain"
    private val FILE_NAME_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss", Locale.US)

    private val KNOWN_FILE_SHARE_PACKAGES = listOf(
        "com.microsoft.appmanager",
        "com.samsung.android.app.nearbyshare",
        "com.google.android.gms",
        "com.android.bluetooth",
        "com.google.android.apps.docs",
        "com.google.android.gm"
    )

    fun buildFileName(timestamp: LocalDateTime = LocalDateTime.now()): String =
        "resimemo_ocr_debug_${timestamp.format(FILE_NAME_FORMATTER)}.txt"

    fun copyToClipboard(context: Context, text: String): Boolean {
        if (text.isBlank()) return false
        return runCatching {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("ResiMemo OCR Debug", text))
            true
        }.getOrDefault(false)
    }

    fun shareAsTextFile(context: Context, text: String): Boolean {
        if (text.isBlank()) return false
        return runCatching {
            val shareIntent = buildShareIntent(context, text)
                ?: return@runCatching false
            startShareChooser(context, shareIntent, "デバッグTXTを共有")
            true
        }.getOrDefault(false)
    }

    fun shareTextBody(context: Context, text: String): Boolean {
        if (text.isBlank()) return false
        return runCatching {
            val intent = createTextBodyShareIntent(text)
            startChooser(context, Intent.createChooser(intent, "デバッグTXT本文を共有"))
            true
        }.getOrDefault(false)
    }

    internal fun buildShareIntent(context: Context, text: String): Intent? {
        if (text.isBlank()) return null
        pruneOldDebugFiles(context)
        val file = writeDebugFile(context, text)
        val uri = getFileProviderUri(context, file)
        val shareIntent = createFileShareIntent(uri, file.name)
        grantUriReadPermissionToTargets(context, shareIntent, uri)
        grantUriToKnownShareTargets(context, uri)
        return shareIntent
    }

    internal fun createFileShareIntent(uri: Uri, fileName: String): Intent =
        Intent(Intent.ACTION_SEND).apply {
            type = MIME_TEXT_PLAIN
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            clipData = ClipData.newRawUri(fileName, uri)
        }

    internal fun createTextBodyShareIntent(
        text: String,
        subject: String = "ResiMemo OCR Debug"
    ): Intent = Intent(Intent.ACTION_SEND).apply {
        type = MIME_TEXT_PLAIN
        putExtra(Intent.EXTRA_TEXT, text)
        putExtra(Intent.EXTRA_SUBJECT, subject)
    }

    fun writeToUri(context: Context, uri: Uri, text: String): Boolean {
        if (text.isBlank()) return false
        return runCatching {
            context.contentResolver.openOutputStream(uri)?.use { output ->
                output.write(text.toByteArray(Charsets.UTF_8))
            } ?: return@runCatching false
            true
        }.getOrDefault(false)
    }

    internal fun getFileProviderUri(context: Context, file: File): Uri =
        FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )

    internal fun writeDebugFile(context: Context, text: String): File {
        val dir = File(context.cacheDir, DEBUG_DIR).apply { mkdirs() }
        val file = File(dir, buildFileName())
        file.writeText(text, Charsets.UTF_8)
        return file
    }

    fun pruneOldDebugFiles(context: Context, maxRetained: Int = MAX_RETAINED_FILES) {
        val dir = File(context.cacheDir, DEBUG_DIR)
        if (!dir.exists()) return
        dir.listFiles()
            ?.filter { it.isFile && it.name.startsWith("resimemo_ocr_debug_") }
            ?.sortedByDescending { it.lastModified() }
            ?.drop(maxRetained)
            ?.forEach { it.delete() }
    }

    private fun startShareChooser(context: Context, shareIntent: Intent, title: String) {
        val chooser = Intent.createChooser(shareIntent, title).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            shareIntent.clipData?.let { clipData = it }
        }
        @Suppress("DEPRECATION")
        val uri = shareIntent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
        if (uri != null) {
            grantUriReadPermissionToTargets(context, chooser, uri)
            grantUriToKnownShareTargets(context, uri)
        }
        startChooser(context, chooser)
    }

    private fun startChooser(context: Context, chooser: Intent) {
        if (context !is Activity) {
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun grantUriReadPermissionToTargets(context: Context, intent: Intent, uri: Uri) {
        @Suppress("DEPRECATION")
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.queryIntentActivities(
                intent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
            )
        } else {
            context.packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
        }
        resolveInfos.forEach { resolveInfo ->
            context.grantUriPermission(
                resolveInfo.activityInfo.packageName,
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
    }

    private fun grantUriToKnownShareTargets(context: Context, uri: Uri) {
        KNOWN_FILE_SHARE_PACKAGES.forEach { packageName ->
            runCatching {
                context.grantUriPermission(
                    packageName,
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
        }
    }
}
