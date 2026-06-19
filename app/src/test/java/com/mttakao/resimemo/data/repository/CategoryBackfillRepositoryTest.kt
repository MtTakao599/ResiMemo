package com.mttakao.resimemo.data.repository

import com.mttakao.resimemo.data.db.ResiMemoDatabase
import com.mttakao.resimemo.data.db.entity.CategoryEntity
import com.mttakao.resimemo.data.db.entity.ReceiptItemEntity
import com.mttakao.resimemo.util.DateUtils
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class CategoryBackfillRepositoryTest {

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
    fun backfillMissingCategories_fillsBroccoliAsVegetable() = runBlocking {
        categoryRepository.ensureInitialCategories()
        val categories = categoryRepository.getAllActiveCategories()
        val index = com.mttakao.resimemo.domain.category.CategoryIndex(categories)
        val purchasedAt = dayMillis(2026, Calendar.JUNE, 13)
        val receiptId = receiptRepository.saveReceiptWithItems(
            storeName = "京王ストア 八幡山店",
            purchasedAt = purchasedAt,
            totalAmount = 199,
            taxAmount = null,
            note = "",
            imagePath = null,
            items = listOf(
                ReceiptItemEntity(
                    receiptId = 0,
                    categoryId = null,
                    nameRaw = "ブロッコリー",
                    amount = 199
                )
            )
        )

        val updated = categoryRepository.backfillMissingItemCategories()
        val saved = receiptRepository.getReceiptWithItems(receiptId)!!.items.single()

        assertEquals(1, updated)
        assertNotNull(saved.categoryId)
        assertEquals("食費 > 食材 > 野菜", index.pathLabel(saved.categoryId))
    }

    @Test
    fun backfillMissingCategories_fillsNullCategoryFromProductName() = runBlocking {
        categoryRepository.ensureInitialCategories()
        val purchasedAt = dayMillis(2026, Calendar.JUNE, 7)
        val receiptId = receiptRepository.saveReceiptWithItems(
            storeName = "オオゼキ",
            purchasedAt = purchasedAt,
            totalAmount = 615,
            taxAmount = null,
            note = "",
            imagePath = null,
            items = listOf(
                ReceiptItemEntity(
                    receiptId = 0,
                    categoryId = null,
                    nameRaw = "特濃調製豆乳",
                    amount = 615
                )
            )
        )

        val updated = categoryRepository.backfillMissingItemCategories()
        val saved = receiptRepository.getReceiptWithItems(receiptId)!!.items.single()

        assertEquals(1, updated)
        assertNotNull(saved.categoryId)
    }

    @Test
    fun backfillMissingCategories_doesNotOverwriteManualCategory() = runBlocking {
        categoryRepository.ensureInitialCategories()
        val categories = categoryRepository.getAllActiveCategories()
        val manualCategoryId = findMinorCategoryId(categories, "食費", "食材", "野菜")
        val purchasedAt = dayMillis(2026, Calendar.JUNE, 7)
        val receiptId = receiptRepository.saveReceiptWithItems(
            storeName = "オオゼキ",
            purchasedAt = purchasedAt,
            totalAmount = 615,
            taxAmount = null,
            note = "",
            imagePath = null,
            items = listOf(
                ReceiptItemEntity(
                    receiptId = 0,
                    categoryId = manualCategoryId,
                    nameRaw = "特濃調製豆乳",
                    amount = 615
                )
            )
        )

        val updated = categoryRepository.backfillMissingItemCategories()
        val saved = receiptRepository.getReceiptWithItems(receiptId)!!.items.single()

        assertEquals(0, updated)
        assertEquals(manualCategoryId, saved.categoryId)
    }

    private suspend fun findMinorCategoryId(
        all: List<CategoryEntity>,
        majorName: String,
        middleName: String,
        minorName: String
    ): Long {
        val major = all.first { it.name == majorName && it.parentId == null }
        val middle = all.first { it.name == middleName && it.parentId == major.id }
        return all.first { it.name == minorName && it.parentId == middle.id }.id
    }

    private fun dayMillis(year: Int, month: Int, day: Int): Long =
        DateUtils.startOfDay(
            Calendar.getInstance(Locale.JAPAN).apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month)
                set(Calendar.DAY_OF_MONTH, day)
                set(Calendar.HOUR_OF_DAY, 12)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        )
}
