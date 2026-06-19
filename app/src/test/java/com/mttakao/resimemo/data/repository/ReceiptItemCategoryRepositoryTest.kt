package com.mttakao.resimemo.data.repository

import com.mttakao.resimemo.data.db.CategorySeeder
import com.mttakao.resimemo.data.db.ResiMemoDatabase
import com.mttakao.resimemo.data.db.entity.CategoryEntity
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
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class ReceiptItemCategoryRepositoryTest {

    private lateinit var receiptRepository: ReceiptRepository
    private lateinit var categoryDao: com.mttakao.resimemo.data.db.dao.CategoryDao
    private var meatCategoryId: Long = 0

    @Before
    fun setUp() = runBlocking {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val db = androidx.room.Room.inMemoryDatabaseBuilder(
            context,
            ResiMemoDatabase::class.java
        )
            .allowMainThreadQueries()
            .fallbackToDestructiveMigration()
            .build()
        categoryDao = db.categoryDao()
        CategorySeeder.ensureSeeded(categoryDao)
        meatCategoryId = findMinorCategoryId("食費", "食材", "肉")
        receiptRepository = ReceiptRepository(
            receiptDao = db.receiptDao(),
            storeDao = db.storeDao(),
            productDao = db.productDao()
        )
    }

    @Test
    fun saveReceiptWithItems_persistsItemCategory() = runBlocking {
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
                    categoryId = meatCategoryId,
                    nameRaw = "豚ロース",
                    amount = 615
                )
            )
        )

        val saved = receiptRepository.getReceiptWithItems(receiptId)!!
        assertEquals(1, saved.items.size)
        assertEquals(meatCategoryId, saved.items.first().categoryId)
    }

    @Test
    fun updateReceiptWithItems_updatesItemCategory() = runBlocking {
        val purchasedAt = dayMillis(2026, Calendar.JUNE, 7)
        val vegetableCategoryId = findMinorCategoryId("食費", "食材", "野菜")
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
                    categoryId = meatCategoryId,
                    nameRaw = "豚ロース",
                    amount = 615
                )
            )
        )

        receiptRepository.updateReceiptWithItems(
            receiptId = receiptId,
            storeName = "オオゼキ",
            purchasedAt = purchasedAt,
            totalAmount = 615,
            taxAmount = null,
            note = "",
            items = listOf(
                ReceiptItemEntity(
                    receiptId = receiptId,
                    categoryId = vegetableCategoryId,
                    nameRaw = "豚ロース",
                    amount = 615
                )
            )
        )

        val updated = receiptRepository.getReceiptWithItems(receiptId)!!
        assertEquals(vegetableCategoryId, updated.items.first().categoryId)
    }

    private suspend fun findMinorCategoryId(
        majorName: String,
        middleName: String,
        minorName: String
    ): Long {
        val all = categoryDao.getAllActiveSync()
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
