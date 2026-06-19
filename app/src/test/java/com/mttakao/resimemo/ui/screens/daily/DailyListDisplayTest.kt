package com.mttakao.resimemo.ui.screens.daily

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyListDisplayTest {

    @Test
    fun buildDailyGroups_doesNotExposeCategoryLabel() {
        val june7 = DailyListViewModelTestHelper.dayMillis(2026, 6, 7)
        val receipts = listOf(
            DailyListViewModelTestHelper.receipt(
                id = 1,
                purchasedAt = june7,
                createdAt = june7,
                amount = 615,
                categoryName = "豆腐・大豆製品"
            )
        )

        val display = (
            DailyListViewModel.buildDailyGroups(receipts, emptyList())
                .single()
                .entries
                .single() as DailyEntry.Receipt
            ).display

        assertEquals("", display.categoryLabel)
        assertTrue(display.note.isBlank())
    }
}

internal object DailyListViewModelTestHelper {
    fun receipt(
        id: Long,
        purchasedAt: Long?,
        createdAt: Long,
        amount: Int,
        categoryName: String?
    ) = com.mttakao.resimemo.data.db.entity.ReceiptListRowEntity(
        id = id,
        storeName = "オオゼキ",
        purchasedAt = purchasedAt,
        createdAt = createdAt,
        totalAmount = amount,
        note = "",
        categoryName = categoryName
    )

    fun dayMillis(year: Int, month: Int, day: Int): Long {
        return java.util.Calendar.getInstance(java.util.Locale.JAPAN).apply {
            set(java.util.Calendar.YEAR, year)
            set(java.util.Calendar.MONTH, month - 1)
            set(java.util.Calendar.DAY_OF_MONTH, day)
            set(java.util.Calendar.HOUR_OF_DAY, 12)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
}
