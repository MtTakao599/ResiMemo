package com.mttakao.resimemo.data.repository

import android.content.ContentResolver
import android.net.Uri
import com.mttakao.resimemo.BuildConfig
import com.mttakao.resimemo.data.db.dao.BackupDao
import com.mttakao.resimemo.data.db.dao.CategoryDao
import com.mttakao.resimemo.data.preferences.AppPreferences
import com.mttakao.resimemo.domain.backup.BackupParseResult
import com.mttakao.resimemo.domain.backup.FullBackupManifest
import com.mttakao.resimemo.domain.backup.FullBackupParseResult
import com.mttakao.resimemo.domain.backup.FullBackupZipExporter
import com.mttakao.resimemo.domain.backup.FullBackupZipImporter
import com.mttakao.resimemo.domain.backup.FullBackupZipPayload
import com.mttakao.resimemo.domain.backup.HouseholdBackupFormat
import com.mttakao.resimemo.domain.backup.ResiMemoBackupDocument
import com.mttakao.resimemo.domain.backup.ResiMemoBackupExporter
import com.mttakao.resimemo.domain.backup.ResiMemoBackupParser
import com.mttakao.resimemo.domain.backup.ResiMemoBackupSettings
import com.mttakao.resimemo.util.ReceiptImagePathResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

sealed class BackupImportPayload {
    data class Json(val document: ResiMemoBackupDocument) : BackupImportPayload()
    data class FullZip(
        val payload: FullBackupZipPayload,
        val zipBytes: ByteArray
    ) : BackupImportPayload()
}

class BackupRepository(
    private val backupDao: BackupDao,
    private val categoryDao: CategoryDao,
    private val preferences: AppPreferences,
    private val filesDir: File
) {

    suspend fun exportJson(): String = withContext(Dispatchers.IO) {
        ResiMemoBackupExporter.export(
            appVersion = BuildConfig.VERSION_NAME,
            categories = categoryDao.getAllSync(),
            receipts = backupDao.getAllReceiptsSync(),
            receiptItems = backupDao.getAllReceiptItemsSync(),
            incomes = backupDao.getAllIncomesSync(),
            recurringTemplates = backupDao.getAllRecurringTemplatesSync(),
            recurringOccurrences = backupDao.getAllRecurringOccurrencesSync(),
            settings = ResiMemoBackupSettings(
                monthStartDay = preferences.getMonthStartDay(),
                themeMode = preferences.getThemeMode()
            )
        )
    }

    suspend fun exportFullZip(): ByteArray = withContext(Dispatchers.IO) {
        val json = exportJson()
        val receipts = backupDao.getAllReceiptsSync()
        val items = backupDao.getAllReceiptItemsSync()
        val incomes = backupDao.getAllIncomesSync()
        val categories = categoryDao.getAllSync()
        FullBackupZipExporter.export(
            backupJson = json,
            receipts = receipts,
            receiptImagesDir = ReceiptImagePathResolver.receiptImagesDirectory(filesDir),
            appVersion = BuildConfig.VERSION_NAME,
            receiptItemCount = items.size,
            incomeCount = incomes.size,
            categoryCount = categories.size
        ).bytes
    }

    suspend fun writeJsonToUri(contentResolver: ContentResolver, uri: Uri, json: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(json.toByteArray(Charsets.UTF_8))
                } ?: error("出力ストリームを開けませんでした")
            }
        }

    suspend fun writeFullZipToUri(contentResolver: ContentResolver, uri: Uri): Result<FullBackupManifest> =
        withContext(Dispatchers.IO) {
            runCatching {
                val zipBytes = exportFullZip()
                contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(zipBytes)
                } ?: error("出力ストリームを開けませんでした")
                val parsed = FullBackupZipImporter.parse(zipBytes) as? FullBackupParseResult.Success
                parsed?.payload?.manifest ?: error("manifest を読み取れませんでした")
            }
        }

    suspend fun readBytesFromUri(contentResolver: ContentResolver, uri: Uri): Result<ByteArray> =
        withContext(Dispatchers.IO) {
            runCatching {
                contentResolver.openInputStream(uri)?.use { stream ->
                    stream.readBytes()
                } ?: error("入力ストリームを開けませんでした")
            }
        }

    suspend fun readJsonFromUri(contentResolver: ContentResolver, uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            readBytesFromUri(contentResolver, uri).map { bytes ->
                bytes.toString(Charsets.UTF_8)
            }
        }

    suspend fun parseImportPayload(bytes: ByteArray): BackupImportPayload? = withContext(Dispatchers.IO) {
        if (FullBackupZipImporter.isZip(bytes)) {
            when (val parsed = FullBackupZipImporter.parse(bytes)) {
                is FullBackupParseResult.Success ->
                    BackupImportPayload.FullZip(parsed.payload, bytes)
                else -> null
            }
        } else {
            when (val parsed = ResiMemoBackupParser.parse(bytes.toString(Charsets.UTF_8))) {
                is BackupParseResult.Success -> BackupImportPayload.Json(parsed.document)
                else -> null
            }
        }
    }

    fun parseJson(json: String): BackupParseResult = ResiMemoBackupParser.parse(json)

    suspend fun restore(document: ResiMemoBackupDocument) = withContext(Dispatchers.IO) {
        backupDao.restoreHouseholdData(
            categories = document.categories,
            receipts = document.receipts,
            receiptItems = document.receiptItems,
            incomes = document.incomes,
            recurringTemplates = document.recurringTemplates,
            recurringOccurrences = document.recurringOccurrences
        )
        preferences.setMonthStartDay(document.settings.monthStartDay)
        preferences.setThemeMode(document.settings.themeMode)
    }

    suspend fun restoreFullZip(zipBytes: ByteArray) = withContext(Dispatchers.IO) {
        val parsed = FullBackupZipImporter.parse(zipBytes) as? FullBackupParseResult.Success
            ?: error("ZIPバックアップを読み込めませんでした")
        clearReceiptImagesDirectory()
        FullBackupZipImporter.extractImages(zipBytes, filesDir)
        val normalized = ReceiptImagePathResolver.normalizeDocumentImagePaths(
            parsed.payload.document,
            filesDir
        )
        restore(normalized)
    }

    private fun clearReceiptImagesDirectory() {
        val dir = ReceiptImagePathResolver.receiptImagesDirectory(filesDir)
        dir.listFiles()?.forEach { file -> file.delete() }
    }

    val currentFormat: HouseholdBackupFormat = HouseholdBackupFormat.JSON
}
