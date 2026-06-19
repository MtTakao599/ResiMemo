package com.mttakao.resimemo.domain.export

import com.mttakao.resimemo.data.db.entity.CategoryEntity
import com.mttakao.resimemo.data.db.entity.IncomeEntity
import com.mttakao.resimemo.data.db.entity.ReceiptExportRow
import com.mttakao.resimemo.domain.calendar.MonthlyPeriodCalculator
import com.mttakao.resimemo.util.DateUtils
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.Locale

class MonthlyAggregationPeriodTest {

    private val categories = listOf(
        CategoryEntity(id = 1, name = "食費", parentId = null, sortOrder = 0, isActive = true)
    )

    @Test
    fun compute_includesExpensesInsideCustomPeriod() {
        val period = MonthlyPeriodCalculator.forLabel(2026, 6, 25)
        val receipts = listOf(
            receiptOn(ymd(2026, 6, 25), 1000),
            receiptOn(ymd(2026, 7, 24), 500)
        )

        val result = MonthlyAggregationCalculator.compute(
            receipts = receipts,
            items = emptyList(),
            categories = categories,
            rangeStartMillis = period.startDateMillis,
            rangeEndExclusiveMillis = period.endDateExclusiveMillis
        )

        assertEquals(1500, result.dashboard.actualSpending)
        assertEquals(2, result.dashboard.receiptCount)
    }

    @Test
    fun compute_excludesExpensesOutsideCustomPeriod() {
        val period = MonthlyPeriodCalculator.forLabel(2026, 6, 25)
        val receipts = listOf(
            receiptOn(ymd(2026, 6, 24), 900),
            receiptOn(ymd(2026, 7, 25), 800)
        )
        val inRange = receipts.filter { receipt ->
            MonthlyPeriodCalculator.isInPeriod(receipt.purchasedAt!!, period)
        }

        val result = MonthlyAggregationCalculator.compute(
            receipts = inRange,
            items = emptyList(),
            categories = categories,
            rangeStartMillis = period.startDateMillis,
            rangeEndExclusiveMillis = period.endDateExclusiveMillis
        )

        assertEquals(0, result.dashboard.actualSpending)
        assertEquals(0, result.dashboard.receiptCount)
    }

    @Test
    fun compute_includesIncomeInsideCustomPeriod() {
        val period = MonthlyPeriodCalculator.forLabel(2026, 6, 25)
        val incomes = listOf(
            incomeOn(ymd(2026, 7, 1), 200_000)
        )

        val result = MonthlyAggregationCalculator.compute(
            receipts = emptyList(),
            items = emptyList(),
            categories = categories,
            rangeStartMillis = period.startDateMillis,
            rangeEndExclusiveMillis = period.endDateExclusiveMillis,
            incomes = incomes
        )

        assertEquals(200_000, result.dashboard.incomeTotal)
        assertEquals(200_000, result.dashboard.balance)
    }

    @Test
    fun daysInPeriod_countsCustomRangeDays() {
        val period = MonthlyPeriodCalculator.forLabel(2026, 6, 25)
        val days = MonthlyAggregationCalculator.daysInPeriod(
            period.startDateMillis,
            period.endDateExclusiveMillis
        )
        assertEquals(period.dayCount, days)
        assertEquals(30, days)
    }

    private fun receiptOn(purchasedAt: Long, amount: Int) = ReceiptExportRow(
        id = purchasedAt,
        storeName = "店",
        purchasedAt = purchasedAt,
        createdAt = purchasedAt,
        totalAmount = amount,
        taxAmount = null,
        itemCount = 1
    )

    private fun incomeOn(receivedAt: Long, amount: Int) = IncomeEntity(
        id = receivedAt,
        title = "給与",
        amount = amount,
        receivedAt = receivedAt,
        categoryId = 1,
        memo = "",
        createdAt = 1L,
        updatedAt = 1L
    )

    private fun ymd(year: Int, month: Int, day: Int): Long =
        DateUtils.startOfDay(
            Calendar.getInstance(Locale.JAPAN).apply {
                set(year, month - 1, day, 0, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        )
}
