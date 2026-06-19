package com.mttakao.resimemo.domain.backup

import com.mttakao.resimemo.data.db.entity.CategoryEntity
import com.mttakao.resimemo.data.db.entity.IncomeEntity
import com.mttakao.resimemo.data.db.entity.ReceiptEntity
import com.mttakao.resimemo.data.db.entity.ReceiptItemEntity
import com.mttakao.resimemo.data.preferences.AppLockPreferences
import com.mttakao.resimemo.data.preferences.AppPreferences
import com.mttakao.resimemo.data.repository.BackupRepository
import com.mttakao.resimemo.util.ReceiptImagePathResolver
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.zip.ZipInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class FullBackupZipTest {

    private lateinit var context: android.content.Context
    private lateinit var filesDir: File
    private lateinit var backupRepository: BackupRepository
    private lateinit var preferences: AppPreferences

    @Before
    fun setUp() {
        context = androidx.test.core.app.ApplicationProvider.getApplicationContext()
        filesDir = context.filesDir
        val db = androidx.room.Room.inMemoryDatabaseBuilder(
            context,
            com.mttakao.resimemo.data.db.ResiMemoDatabase::class.java
        )
            .allowMainThreadQueries()
            .fallbackToDestructiveMigration()
            .build()
        preferences = AppPreferences(context)
        backupRepository = BackupRepository(
            backupDao = db.backupDao(),
            categoryDao = db.categoryDao(),
            preferences = preferences,
            filesDir = filesDir
        )
    }

    @Test
    fun exportFullZip_containsBackupJsonManifestAndImages() = runBlocking {
        seedDataWithImage()

        val zipBytes = backupRepository.exportFullZip()
        val entries = readZipEntries(zipBytes)

        assertTrue(entries.contains(FullBackupManifest.ZIP_ENTRY_BACKUP_JSON))
        assertTrue(entries.contains(FullBackupManifest.ZIP_ENTRY_MANIFEST))
        assertTrue(entries.any { it.startsWith("receipt_images/") })
    }

    @Test
    fun exportFullZip_recordsMissingImages() = runBlocking {
        seedDataWithMissingImage()

        val zipBytes = backupRepository.exportFullZip()
        val parsed = FullBackupZipImporter.parse(zipBytes) as FullBackupParseResult.Success
        val manifest = parsed.payload.manifest

        assertNotNull(manifest)
        assertEquals(1, manifest!!.missingImageCount)
        assertTrue(manifest.missingImages.isNotEmpty())
    }

    @Test
    fun exportFullZip_withoutImages_doesNotCrash() = runBlocking {
        seedDataWithoutImage()
        val zipBytes = backupRepository.exportFullZip()
        assertTrue(zipBytes.isNotEmpty())
    }

    @Test
    fun restoreFullZip_restoresDatabaseAndImages() = runBlocking {
        seedDataWithImage()
        val zipBytes = backupRepository.exportFullZip()

        clearReceiptImages()
        backupRepository.restoreFullZip(zipBytes)

        val imageDir = ReceiptImagePathResolver.receiptImagesDirectory(filesDir)
        assertTrue(imageDir.listFiles()?.isNotEmpty() == true)
    }

    @Test
    fun restoreFullZip_imagePathsAreAbsolute() = runBlocking {
        seedDataWithImage()
        val zipBytes = backupRepository.exportFullZip()
        backupRepository.restoreFullZip(zipBytes)

        val parsed = FullBackupZipImporter.parse(zipBytes) as FullBackupParseResult.Success
        val normalized = ReceiptImagePathResolver.normalizeDocumentImagePaths(
            parsed.payload.document,
            filesDir
        )
        val path = normalized.receipts.single().imagePath
        assertNotNull(path)
        assertTrue(path!!.contains(filesDir.absolutePath))
        assertTrue(File(path).exists())
    }

    @Test
    fun exportJson_stillWorks() = runBlocking {
        seedDataWithoutImage()
        val json = backupRepository.exportJson()
        assertTrue(json.contains("\"receipts\""))
    }

    @Test
    fun exportFullZip_excludesPinAndAiSecrets() = runBlocking {
        seedDataWithoutImage()
        val appLockPreferences = AppLockPreferences(context)
        appLockPreferences.setAppLockEnabled(true)
        appLockPreferences.savePinCredential("salt", "hash")
        preferences.setAiParseToken("secret-token")
        preferences.setAiParseEndpoint("https://example.com")

        val zipBytes = backupRepository.exportFullZip()
        val jsonEntry = readZipText(zipBytes, FullBackupManifest.ZIP_ENTRY_BACKUP_JSON)

        assertFalse(jsonEntry.contains("pinHash"))
        assertFalse(jsonEntry.contains("secret-token"))
        assertFalse(jsonEntry.contains("https://example.com"))
    }

    @Test
    fun parseImportPayload_jsonBackupStillSupported() = runBlocking {
        seedDataWithoutImage()
        val json = backupRepository.exportJson()
        val payload = backupRepository.parseImportPayload(json.toByteArray())
        assertTrue(payload is com.mttakao.resimemo.data.repository.BackupImportPayload.Json)
    }

    private suspend fun seedDataWithImage() {
        val imageDir = ReceiptImagePathResolver.receiptImagesDirectory(filesDir).apply { mkdirs() }
        val imageFile = File(imageDir, "test_receipt.jpg")
        imageFile.writeBytes(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte()))

        val db = androidx.room.Room.inMemoryDatabaseBuilder(
            context,
            com.mttakao.resimemo.data.db.ResiMemoDatabase::class.java
        ).allowMainThreadQueries().fallbackToDestructiveMigration().build()

        backupRepository = BackupRepository(
            backupDao = db.backupDao(),
            categoryDao = db.categoryDao(),
            preferences = preferences,
            filesDir = filesDir
        )

        db.backupDao().insertCategories(
            listOf(CategoryEntity(id = 1, name = "食費", parentId = null, sortOrder = 0, isActive = true))
        )
        db.backupDao().insertReceipts(
            listOf(
                ReceiptEntity(
                    id = 10,
                    storeName = "テスト店",
                    purchasedAt = 1_700_000_000_000,
                    totalAmount = 500,
                    imagePath = imageFile.absolutePath,
                    note = "",
                    createdAt = 1L,
                    updatedAt = 2L
                )
            )
        )
        db.backupDao().insertReceiptItems(
            listOf(
                ReceiptItemEntity(
                    id = 100,
                    receiptId = 10,
                    categoryId = 1,
                    nameRaw = "商品",
                    amount = 500
                )
            )
        )
    }

    private suspend fun seedDataWithMissingImage() {
        val db = androidx.room.Room.inMemoryDatabaseBuilder(
            context,
            com.mttakao.resimemo.data.db.ResiMemoDatabase::class.java
        ).allowMainThreadQueries().fallbackToDestructiveMigration().build()
        backupRepository = BackupRepository(
            backupDao = db.backupDao(),
            categoryDao = db.categoryDao(),
            preferences = preferences,
            filesDir = filesDir
        )
        db.backupDao().insertCategories(
            listOf(CategoryEntity(id = 1, name = "食費", parentId = null, sortOrder = 0, isActive = true))
        )
        db.backupDao().insertReceipts(
            listOf(
                ReceiptEntity(
                    id = 11,
                    storeName = "欠落店",
                    purchasedAt = 1_700_000_000_000,
                    totalAmount = 100,
                    imagePath = "/missing/receipt_images/ghost.jpg",
                    note = "",
                    createdAt = 1L,
                    updatedAt = 2L
                )
            )
        )
    }

    private suspend fun seedDataWithoutImage() {
        val db = androidx.room.Room.inMemoryDatabaseBuilder(
            context,
            com.mttakao.resimemo.data.db.ResiMemoDatabase::class.java
        ).allowMainThreadQueries().fallbackToDestructiveMigration().build()
        backupRepository = BackupRepository(
            backupDao = db.backupDao(),
            categoryDao = db.categoryDao(),
            preferences = preferences,
            filesDir = filesDir
        )
        db.backupDao().insertCategories(
            listOf(CategoryEntity(id = 1, name = "食費", parentId = null, sortOrder = 0, isActive = true))
        )
        db.backupDao().insertReceipts(
            listOf(
                ReceiptEntity(
                    id = 12,
                    storeName = "0円店",
                    purchasedAt = 1_700_000_000_000,
                    totalAmount = 0,
                    imagePath = null,
                    note = "",
                    createdAt = 1L,
                    updatedAt = 2L
                )
            )
        )
    }

    private fun clearReceiptImages() {
        ReceiptImagePathResolver.receiptImagesDirectory(filesDir)
            .listFiles()
            ?.forEach { it.delete() }
    }

    private fun readZipEntries(bytes: ByteArray): List<String> {
        val names = mutableListOf<String>()
        ZipInputStream(bytes.inputStream()).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                names += entry.name
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        return names
    }

    private fun readZipText(bytes: ByteArray, entryName: String): String {
        ZipInputStream(bytes.inputStream()).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (entry.name == entryName) {
                    return zip.readBytes().toString(Charsets.UTF_8)
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        error("entry not found: $entryName")
    }
}
