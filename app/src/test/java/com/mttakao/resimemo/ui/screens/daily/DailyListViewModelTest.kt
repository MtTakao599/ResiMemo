package com.mttakao.resimemo.ui.screens.daily

import com.mttakao.resimemo.data.db.entity.ReceiptListRowEntity
import com.mttakao.resimemo.util.DateUtils
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.Locale

class DailyListViewModelTest {

    @Test
    fun buildDailyGroups_groupsByPurchasedAt() {
        val june7 = dayMillis(2026, Calendar.JUNE, 7)
        val june13 = dayMillis(2026, Calendar.JUNE, 13)
        val receipts = listOf(
            receipt(id = 1, purchasedAt = june7, createdAt = june13, amount = 1000),
            receipt(id = 2, purchasedAt = june7, createdAt = june13, amount = 500)
        )

        val groups = DailyListViewModel.buildDailyGroups(receipts, emptyList())

        assertEquals(1, groups.size)
        assertEquals(DateUtils.startOfDay(june7), groups.first().dayStart)
        assertEquals(1500, groups.first().expenseTotal)
    }

    @Test
    fun buildDailyGroups_movesGroupWhenPurchasedAtChanges() {
        val june7 = dayMillis(2026, Calendar.JUNE, 7)
        val june8 = dayMillis(2026, Calendar.JUNE, 8)
        val createdAt = dayMillis(2026, Calendar.JUNE, 13)

        val before = DailyListViewModel.buildDailyGroups(
            listOf(receipt(id = 1, purchasedAt = june7, createdAt = createdAt, amount = 1000)),
            emptyList()
        )
        val after = DailyListViewModel.buildDailyGroups(
            listOf(receipt(id = 1, purchasedAt = june8, createdAt = createdAt, amount = 1000)),
            emptyList()
        )

        assertEquals(DateUtils.startOfDay(june7), before.single().dayStart)
        assertEquals(DateUtils.startOfDay(june8), after.single().dayStart)
    }

    @Test
    fun buildDailyGroups_fallsBackToCreatedAtWhenPurchasedAtMissing() {
        val june7 = dayMillis(2026, Calendar.JUNE, 7)
        val june13 = dayMillis(2026, Calendar.JUNE, 13)
        val receipts = listOf(
            receipt(id = 1, purchasedAt = null, createdAt = june7, amount = 800),
            receipt(id = 2, purchasedAt = null, createdAt = june13, amount = 200)
        )

        val groups = DailyListViewModel.buildDailyGroups(receipts, emptyList())

        assertEquals(2, groups.size)
        assertEquals(DateUtils.startOfDay(june13), groups.first().dayStart)
        assertEquals(DateUtils.startOfDay(june7), groups.last().dayStart)
    }

    private fun receipt(
        id: Long,
        purchasedAt: Long?,
        createdAt: Long,
        amount: Int
    ) = ReceiptListRowEntity(
        id = id,
        storeName = "店舗$id",
        purchasedAt = purchasedAt,
        createdAt = createdAt,
        totalAmount = amount,
        note = "",
        categoryName = null
    )

    private fun dayMillis(year: Int, month: Int, day: Int): Long {
        return Calendar.getInstance(Locale.JAPAN).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
}
