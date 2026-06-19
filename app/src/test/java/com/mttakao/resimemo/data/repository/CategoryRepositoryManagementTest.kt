package com.mttakao.resimemo.data.repository

import com.mttakao.resimemo.data.db.ResiMemoDatabase
import com.mttakao.resimemo.data.db.entity.CategoryEntity
import com.mttakao.resimemo.data.db.entity.ReceiptItemEntity
import com.mttakao.resimemo.domain.category.AddCategoryResult
import com.mttakao.resimemo.domain.category.CategoryIndex
import com.mttakao.resimemo.domain.category.CategoryManagementLevel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class CategoryRepositoryManagementTest {

    private lateinit var receiptRepository: ReceiptRepository
    private lateinit var categoryRepository: CategoryRepository

    @Before
    fun setUp() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(
            context,
            ResiMemoDatabase::class.java
        )
            .allowMainThreadQueries()
            .fallbackToDestructiveMigration()
            .build()
        receiptRepository = ReceiptRepository(
            receiptDao = db.receiptDao(),
            storeDao = db.storeDao(),
            productDao = db.productDao()
        )
        categoryRepository = CategoryRepository(db.categoryDao(), receiptRepository)
    }

    @Test
    fun addCategory_majorCanBeAddedWithoutParent() = runBlocking {
        val result = categoryRepository.addCategory(
            name = "外食",
            level = CategoryManagementLevel.MAJOR,
            majorId = null,
            middleId = null
        )

        assertEquals(AddCategoryResult.Success, result)
        val categories = categoryRepository.getAllCategories()
        assertNotNull(categories.firstOrNull { it.name == "外食" && it.parentId == null })
    }

    @Test
    fun addCategory_middleRequiresMajorParent() = runBlocking {
        categoryRepository.ensureInitialCategories()
        val majorId = categoryRepository.getAllCategories()
            .first { it.name == "食費" && it.parentId == null }
            .id

        val missingParent = categoryRepository.addCategory(
            name = "テスト中項目",
            level = CategoryManagementLevel.MIDDLE,
            majorId = null,
            middleId = null
        )
        assertEquals(AddCategoryResult.MissingParent, missingParent)

        val result = categoryRepository.addCategory(
            name = "テスト中項目",
            level = CategoryManagementLevel.MIDDLE,
            majorId = majorId,
            middleId = null
        )
        assertEquals(AddCategoryResult.Success, result)

        val index = CategoryIndex(categoryRepository.getAllCategories())
        val added = categoryRepository.getAllCategories()
            .first { it.name == "テスト中項目" && it.parentId == majorId }
        assertEquals("食費 > テスト中項目", index.pathLabel(added.id))
    }

    @Test
    fun addCategory_minorRequiresMajorAndMiddleParents() = runBlocking {
        categoryRepository.ensureInitialCategories()
        val categories = categoryRepository.getAllCategories()
        val majorId = categories.first { it.name == "食費" && it.parentId == null }.id
        val middleId = categories.first { it.name == "食材" && it.parentId == majorId }.id

        val missingMiddle = categoryRepository.addCategory(
            name = "テスト小項目",
            level = CategoryManagementLevel.MINOR,
            majorId = majorId,
            middleId = null
        )
        assertEquals(AddCategoryResult.MissingParent, missingMiddle)

        val result = categoryRepository.addCategory(
            name = "テスト小項目",
            level = CategoryManagementLevel.MINOR,
            majorId = majorId,
            middleId = middleId
        )
        assertEquals(AddCategoryResult.Success, result)

        val index = CategoryIndex(categoryRepository.getAllCategories())
        val added = categoryRepository.getAllCategories()
            .first { it.name == "テスト小項目" && it.parentId == middleId }
        assertEquals("食費 > 食材 > テスト小項目", index.pathLabel(added.id))
    }

    @Test
    fun addCategory_rejectsDuplicateSiblingName() = runBlocking {
        categoryRepository.ensureInitialCategories()
        val categories = categoryRepository.getAllCategories()
        val majorId = categories.first { it.name == "食費" && it.parentId == null }.id
        val middleId = categories.first { it.name == "食材" && it.parentId == majorId }.id

        val duplicate = categoryRepository.addCategory(
            name = "野菜",
            level = CategoryManagementLevel.MINOR,
            majorId = majorId,
            middleId = middleId
        )

        assertEquals(AddCategoryResult.Duplicate, duplicate)
    }

    @Test
    fun addCategory_allowsSameNameUnderDifferentParents() = runBlocking {
        categoryRepository.ensureInitialCategories()
        val categories = categoryRepository.getAllCategories()
        val foodMajorId = categories.first { it.name == "食費" && it.parentId == null }.id
        val dailyMajorId = categories.first { it.name == "日用品" && it.parentId == null }.id

        val foodOther = categoryRepository.addCategory(
            name = "その他",
            level = CategoryManagementLevel.MIDDLE,
            majorId = foodMajorId,
            middleId = null
        )
        val dailyOther = categoryRepository.addCategory(
            name = "その他",
            level = CategoryManagementLevel.MIDDLE,
            majorId = dailyMajorId,
            middleId = null
        )

        assertEquals(AddCategoryResult.Success, foodOther)
        assertEquals(AddCategoryResult.Success, dailyOther)

        val index = CategoryIndex(categoryRepository.getAllCategories())
        val paths = categoryRepository.getAllCategories()
            .filter { it.name == "その他" && it.parentId != null }
            .map { index.pathLabel(it.id) }
            .toSet()
        assertTrue(paths.contains("食費 > その他"))
        assertTrue(paths.contains("日用品 > その他"))
    }

    @Test
    fun ensureInitialCategories_hasStandardDiscountPath() = runBlocking {
        categoryRepository.ensureInitialCategories()

        val index = CategoryIndex(categoryRepository.getAllCategories())
        val discountMinor = categoryRepository.getAllCategories()
            .firstOrNull { category ->
                index.pathLabel(category.id) == "調整 > 値引・割引 > 値引・割引"
            }

        assertNotNull(discountMinor)
    }

    @Test
    fun dedupeExactSiblingDuplicates_removesDuplicateAndKeepsItems() = runBlocking {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(
            context,
            ResiMemoDatabase::class.java
        )
            .allowMainThreadQueries()
            .fallbackToDestructiveMigration()
            .build()
        val receiptRepo = ReceiptRepository(db.receiptDao(), db.storeDao(), db.productDao())
        val repo = CategoryRepository(db.categoryDao(), receiptRepo)

        val majorId = db.categoryDao().insert(
            CategoryEntity(name = "食費", parentId = null, sortOrder = 0, isActive = true)
        )
        val middleId = db.categoryDao().insert(
            CategoryEntity(name = "食材", parentId = majorId, sortOrder = 0, isActive = true)
        )
        val keepId = db.categoryDao().insert(
            CategoryEntity(name = "重複", parentId = middleId, sortOrder = 0, isActive = true)
        )
        val duplicateId = db.categoryDao().insert(
            CategoryEntity(name = "重複", parentId = middleId, sortOrder = 1, isActive = true)
        )

        val receiptId = receiptRepo.saveReceiptWithItems(
            storeName = "店",
            purchasedAt = 1L,
            totalAmount = 100,
            taxAmount = null,
            note = "",
            imagePath = null,
            items = listOf(
                ReceiptItemEntity(
                    receiptId = 0,
                    categoryId = duplicateId,
                    nameRaw = "テスト商品",
                    amount = 100
                )
            )
        )

        repo.dedupeExactSiblingDuplicates()

        val categories = repo.getAllCategories()
        assertEquals(1, categories.count { it.name == "重複" && it.parentId == middleId })
        assertNull(categories.firstOrNull { it.id == duplicateId })

        val item = receiptRepo.getReceiptWithItems(receiptId)!!.items.single()
        assertEquals(keepId, item.categoryId)
    }

    @Test
    fun toggleActive_doesNotBreakExistingReceiptItems() = runBlocking {
        categoryRepository.ensureInitialCategories()
        val categories = categoryRepository.getAllCategories()
        val majorId = categories.first { it.name == "食費" && it.parentId == null }.id
        val middleId = categories.first { it.name == "食材" && it.parentId == majorId }.id
        val minor = categories.first { it.name == "野菜" && it.parentId == middleId }

        val receiptId = receiptRepository.saveReceiptWithItems(
            storeName = "店",
            purchasedAt = 1L,
            totalAmount = 100,
            taxAmount = null,
            note = "",
            imagePath = null,
            items = listOf(
                ReceiptItemEntity(
                    receiptId = 0,
                    categoryId = minor.id,
                    nameRaw = "にんじん",
                    amount = 100
                )
            )
        )

        categoryRepository.toggleActive(minor, active = false)

        val saved = receiptRepository.getReceiptWithItems(receiptId)!!.items.single()
        assertEquals(minor.id, saved.categoryId)
        val index = CategoryIndex(categoryRepository.getAllCategories())
        assertEquals("食費 > 食材 > 野菜", index.pathLabel(saved.categoryId))
    }

    @Test
    fun renameCategory_updatesNameWhenNoDuplicateSibling() = runBlocking {
        categoryRepository.ensureInitialCategories()
        val categories = categoryRepository.getAllCategories()
        val majorId = categories.first { it.name == "食費" && it.parentId == null }.id
        val middleId = categories.first { it.name == "食材" && it.parentId == majorId }.id
        val minor = categories.first { it.name == "野菜" && it.parentId == middleId }

        val result = categoryRepository.renameCategory(minor.id, "葉物野菜")
        assertEquals(AddCategoryResult.Success, result)

        val index = CategoryIndex(categoryRepository.getAllCategories())
        assertEquals("食費 > 食材 > 葉物野菜", index.pathLabel(minor.id))
    }

    @Test
    fun renameCategory_rejectsDuplicateSiblingName() = runBlocking {
        categoryRepository.ensureInitialCategories()
        val categories = categoryRepository.getAllCategories()
        val majorId = categories.first { it.name == "食費" && it.parentId == null }.id
        val middleId = categories.first { it.name == "食材" && it.parentId == majorId }.id
        val minor = categories.first { it.name == "野菜" && it.parentId == middleId }

        val result = categoryRepository.renameCategory(minor.id, "肉")
        assertEquals(AddCategoryResult.Duplicate, result)
    }

    @Test
    fun toggleActive_reEnabledCategoryReturnsToActivePicker() = runBlocking {
        categoryRepository.ensureInitialCategories()
        val categories = categoryRepository.getAllCategories()
        val majorId = categories.first { it.name == "食費" && it.parentId == null }.id
        val middleId = categories.first { it.name == "食材" && it.parentId == majorId }.id
        val minor = categories.first { it.name == "野菜" && it.parentId == middleId }

        categoryRepository.toggleActive(minor, active = false)
        assertFalse(categoryRepository.getAllActiveCategories().any { it.id == minor.id })

        categoryRepository.toggleActive(minor.copy(isActive = false), active = true)
        assertTrue(categoryRepository.getAllActiveCategories().any { it.id == minor.id })

        val index = CategoryIndex(categoryRepository.getAllActiveCategories())
        assertTrue(index.fullPathPickerOptions().any { it.categoryId == minor.id })
    }
}
