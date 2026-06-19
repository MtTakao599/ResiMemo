package com.mttakao.resimemo.data.repository

import com.mttakao.resimemo.data.db.ResiMemoDatabase
import com.mttakao.resimemo.data.db.entity.ReceiptItemEntity
import com.mttakao.resimemo.util.DateUtils
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class ReceiptRepositoryCategorySummaryTest {

    private lateinit var repository: ReceiptRepository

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
        repository = ReceiptRepository(
            receiptDao = db.receiptDao(),
            storeDao = db.storeDao(),
            productDao = db.productDao()
        )
    }

    @Test
    fun categorySummary_subtractsNegativeDiscountLines() = runBlocking {
        val purchasedAt = Calendar.getInstance().apply {
            set(2026, Calendar.JUNE, 15, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(context, ResiMemoDatabase::class.java)
            .allowMainThreadQueries()
            .fallbackToDestructiveMigration()
            .build()
        val categoryRepository = com.mttakao.resimemo.data.repository.CategoryRepository(
            categoryDao = db.categoryDao(),
            receiptRepository = repository
        )
        categoryRepository.ensureInitialCategories()
        val categories = categoryRepository.getAllActiveCategories()
        val index = com.mttakao.resimemo.domain.category.CategoryIndex(categories)
        val discountCategoryId = requireNotNull(
            com.mttakao.resimemo.domain.category.DiscountCategoryRules.categoryId(index)
        )

        repository.saveReceiptWithItems(
            storeName = "ドラッグストア",
            purchasedAt = purchasedAt,
            totalAmount = 2392,
            taxAmount = null,
            note = "",
            imagePath = null,
            items = listOf(
                ReceiptItemEntity(receiptId = 0, nameRaw = "キュキュットつめかえ用", amount = 367),
                ReceiptItemEntity(receiptId = 0, nameRaw = "値引 キュキュットつめかえ用", amount = -40, categoryId = discountCategoryId),
                ReceiptItemEntity(receiptId = 0, nameRaw = "ハイドロシェービング", amount = 767),
                ReceiptItemEntity(receiptId = 0, nameRaw = "値引 ハイドロシェービング", amount = -100, categoryId = discountCategoryId),
                ReceiptItemEntity(receiptId = 0, nameRaw = "mk ボディ用", amount = 393),
                ReceiptItemEntity(receiptId = 0, nameRaw = "メリットシャンプー詰替", amount = 864),
                ReceiptItemEntity(receiptId = 0, nameRaw = "値引 メリットシャンプー詰替", amount = -120, categoryId = discountCategoryId),
                ReceiptItemEntity(receiptId = 0, nameRaw = "ピアニィ まゆ用", amount = 261)
            )
        )

        val monthStart = DateUtils.startOfMonth(purchasedAt)
        val monthEnd = DateUtils.endOfMonth(purchasedAt)
        val summary = repository.getCategorySummary(monthStart, monthEnd)

        assertEquals(2392, summary.sumOf { it.totalAmount })
        val discountSummary = summary.first { it.categoryId == discountCategoryId }
        assertEquals(-260, discountSummary.totalAmount)
    }
}
