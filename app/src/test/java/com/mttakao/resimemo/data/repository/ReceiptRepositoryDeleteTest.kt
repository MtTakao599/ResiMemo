package com.mttakao.resimemo.data.repository

import com.mttakao.resimemo.data.db.ResiMemoDatabase
import com.mttakao.resimemo.data.db.entity.ReceiptItemEntity
import com.mttakao.resimemo.ui.navigation.Routes
import com.mttakao.resimemo.util.DateUtils
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class ReceiptRepositoryDeleteTest {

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
    fun deleteReceipt_removesReceiptAndItems() = runBlocking {
        val receiptId = saveSampleReceipt()

        repository.deleteReceipt(receiptId)

        assertNull(repository.getReceiptWithItems(receiptId))
    }

    @Test
    fun deleteReceipt_removesFromDailyListGrouping() = runBlocking {
        val purchasedAt = dayMillis(2026, Calendar.JUNE, 7)
        val receiptId = repository.saveReceiptWithItems(
            storeName = "オオゼキ",
            purchasedAt = purchasedAt,
            totalAmount = 2145,
            taxAmount = 158,
            note = "",
            imagePath = null,
            items = listOf(
                ReceiptItemEntity(receiptId = 0, nameRaw = "牛乳", amount = 615)
            )
        )
        val monthStart = DateUtils.startOfMonth(purchasedAt)
        val monthEnd = DateUtils.endOfMonth(purchasedAt)

        val before = repository.observeReceiptListInRange(monthStart, monthEnd).first()
        assertEquals(1, before.size)

        repository.deleteReceipt(receiptId)

        val after = repository.observeReceiptListInRange(monthStart, monthEnd).first()
        assertTrue(after.isEmpty())
    }

    @Test
    fun deleteNavigationTarget_isDailyListRoute() {
        assertEquals("daily_list", Routes.DAILY_LIST)
    }

    private suspend fun saveSampleReceipt(): Long {
        val purchasedAt = dayMillis(2026, Calendar.JUNE, 7)
        return repository.saveReceiptWithItems(
            storeName = "オオゼキ",
            purchasedAt = purchasedAt,
            totalAmount = 2145,
            taxAmount = 158,
            note = "",
            imagePath = null,
            items = listOf(
                ReceiptItemEntity(receiptId = 0, nameRaw = "牛乳", amount = 615)
            )
        )
    }

    private fun dayMillis(year: Int, month: Int, day: Int): Long {
        return Calendar.getInstance(Locale.JAPAN).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
}
