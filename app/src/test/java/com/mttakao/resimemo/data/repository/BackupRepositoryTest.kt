package com.mttakao.resimemo.data.repository

import com.mttakao.resimemo.data.db.ResiMemoDatabase
import com.mttakao.resimemo.data.db.entity.CategoryEntity
import com.mttakao.resimemo.data.db.entity.IncomeEntity
import com.mttakao.resimemo.data.db.entity.ReceiptEntity
import com.mttakao.resimemo.data.db.entity.ReceiptItemEntity
import com.mttakao.resimemo.data.preferences.AppLockPreferences
import com.mttakao.resimemo.data.preferences.AppPreferences
import com.mttakao.resimemo.domain.backup.BackupParseResult
import com.mttakao.resimemo.domain.category.CategoryIndex
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class BackupRepositoryTest {

    private lateinit var database: ResiMemoDatabase
    private lateinit var backupRepository: BackupRepository
    private lateinit var receiptRepository: ReceiptRepository
    private lateinit var categoryRepository: CategoryRepository
    private lateinit var incomeRepository: IncomeRepository
    private lateinit var preferences: AppPreferences

    @Before
    fun setUp() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        database = androidx.room.Room.inMemoryDatabaseBuilder(context, ResiMemoDatabase::class.java)
            .allowMainThreadQueries()
            .fallbackToDestructiveMigration()
            .build()
        preferences = AppPreferences(context)
        receiptRepository = ReceiptRepository(
            receiptDao = database.receiptDao(),
            storeDao = database.storeDao(),
            productDao = database.productDao()
        )
        categoryRepository = CategoryRepository(database.categoryDao(), receiptRepository)
        incomeRepository = IncomeRepository(database.incomeDao())
        backupRepository = BackupRepository(
            backupDao = database.backupDao(),
            categoryDao = database.categoryDao(),
            preferences = preferences,
            filesDir = context.filesDir
        )
    }

    @Test
    fun exportJson_roundTripsThroughRestore() = runBlocking {
        seedSampleData()

        val json = backupRepository.exportJson()
        val document = (backupRepository.parseJson(json) as BackupParseResult.Success).document

        categoryRepository.addCategory(
            name = "臨時",
            level = com.mttakao.resimemo.domain.category.CategoryManagementLevel.MAJOR,
            majorId = null,
            middleId = null
        )
        backupRepository.restore(document)

        val categories = categoryRepository.getAllCategories()
        val receipts = database.backupDao().getAllReceiptsSync()
        val items = database.backupDao().getAllReceiptItemsSync()
        val incomes = database.backupDao().getAllIncomesSync()

        assertEquals(3, categories.size)
        assertEquals(1, receipts.size)
        assertEquals(1, items.size)
        assertEquals(1, incomes.size)
        assertEquals(100L, items.single().receiptId)
        assertEquals(3L, items.single().categoryId)
        assertEquals(1L, incomes.single().categoryId)
        assertTrue(CategoryIndex(categories).pathLabel(3L).contains("野菜"))
    }

    @Test
    fun restore_replacesExistingData() = runBlocking {
        seedSampleData()
        val backupJson = backupRepository.exportJson()

        receiptRepository.saveReceiptWithItems(
            storeName = "別店舗",
            purchasedAt = 1L,
            totalAmount = 999,
            taxAmount = null,
            note = "",
            imagePath = null,
            items = listOf(
                ReceiptItemEntity(receiptId = 0, nameRaw = "別商品", amount = 999, categoryId = 1)
            )
        )

        val document = (backupRepository.parseJson(backupJson) as BackupParseResult.Success).document
        backupRepository.restore(document)

        val receipts = database.backupDao().getAllReceiptsSync()
        assertEquals(1, receipts.size)
        assertEquals("サミット", receipts.single().storeName)
    }

    @Test
    fun restore_preservesCategoryHierarchy() = runBlocking {
        seedSampleData()
        val document = (backupRepository.parseJson(backupRepository.exportJson()) as BackupParseResult.Success).document
        backupRepository.restore(document)

        val categories = categoryRepository.getAllCategories()
        val major = categories.first { it.name == "食費" }
        val middle = categories.first { it.name == "食材" }
        val minor = categories.first { it.name == "野菜" }

        assertEquals(null, major.parentId)
        assertEquals(major.id, middle.parentId)
        assertEquals(middle.id, minor.parentId)
    }

    @Test
    fun exportJson_includesMonthStartDaySetting() = runBlocking {
        seedSampleData()
        preferences.setMonthStartDay(25)
        val json = backupRepository.exportJson()
        val document = (backupRepository.parseJson(json) as BackupParseResult.Success).document
        assertEquals(25, document.settings.monthStartDay)
    }

    @Test
    fun restore_appliesMonthStartDaySetting() = runBlocking {
        seedSampleData()
        val document = (backupRepository.parseJson(backupRepository.exportJson()) as BackupParseResult.Success).document
        val withSetting = document.copy(settings = document.settings.copy(monthStartDay = 25))
        backupRepository.restore(withSetting)

        assertEquals(25, preferences.getMonthStartDay())
    }

    @Test
    fun exportJson_includesThemeModeSetting() = runBlocking {
        seedSampleData()
        preferences.setThemeMode(com.mttakao.resimemo.domain.settings.AppThemeMode.DARK)
        val json = backupRepository.exportJson()
        val document = (backupRepository.parseJson(json) as BackupParseResult.Success).document
        assertEquals(com.mttakao.resimemo.domain.settings.AppThemeMode.DARK, document.settings.themeMode)
        org.json.JSONObject(json).getJSONObject("settings").getString("themeMode").let {
            assertEquals("dark", it)
        }
    }

    @Test
    fun restore_appliesThemeModeSetting() = runBlocking {
        seedSampleData()
        val document = (backupRepository.parseJson(backupRepository.exportJson()) as BackupParseResult.Success).document
        val withSetting = document.copy(
            settings = document.settings.copy(themeMode = com.mttakao.resimemo.domain.settings.AppThemeMode.LIGHT)
        )
        backupRepository.restore(withSetting)
        assertEquals(com.mttakao.resimemo.domain.settings.AppThemeMode.LIGHT, preferences.getThemeMode())
    }

    @Test
    fun exportJson_doesNotIncludeAppLockData() = runBlocking {
        seedSampleData()
        val appLockPreferences = AppLockPreferences(
            androidx.test.core.app.ApplicationProvider.getApplicationContext()
        )
        appLockPreferences.setAppLockEnabled(true)
        appLockPreferences.savePinCredential("test-salt", "test-hash")

        val json = backupRepository.exportJson()

        assertFalse(json.contains("pinHash"))
        assertFalse(json.contains("pinSalt"))
        assertFalse(json.contains("appLockEnabled"))
        assertFalse(json.contains("app_lock"))
        assertFalse(json.contains("test-hash"))
    }

    private suspend fun seedSampleData() {
        database.backupDao().insertCategories(
            listOf(
                CategoryEntity(id = 1, name = "食費", parentId = null, sortOrder = 0, isActive = true),
                CategoryEntity(id = 2, name = "食材", parentId = 1, sortOrder = 0, isActive = true),
                CategoryEntity(id = 3, name = "野菜", parentId = 2, sortOrder = 0, isActive = true)
            )
        )
        database.backupDao().insertReceipts(
            listOf(
                ReceiptEntity(
                    id = 100,
                    storeName = "サミット",
                    purchasedAt = 1_718_496_600_000,
                    totalAmount = 1580,
                    taxAmount = 143,
                    imagePath = "/tmp/receipt_images/abc.jpg",
                    note = "",
                    createdAt = 1L,
                    updatedAt = 2L
                )
            )
        )
        database.backupDao().insertReceiptItems(
            listOf(
                ReceiptItemEntity(
                    id = 1000,
                    receiptId = 100,
                    categoryId = 3,
                    nameRaw = "にんじん",
                    amount = 178
                )
            )
        )
        database.backupDao().insertIncomes(
            listOf(
                IncomeEntity(
                    id = 2000,
                    title = "給与",
                    amount = 200_000,
                    receivedAt = 1_719_360_000_000,
                    categoryId = 1,
                    memo = "",
                    createdAt = 3L,
                    updatedAt = 4L
                )
            )
        )
        preferences.setMonthStartDay(1)
    }
}
