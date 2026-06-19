package com.mttakao.resimemo.ui.screens.calendar

import com.mttakao.resimemo.domain.calendar.DayBalance
import com.mttakao.resimemo.domain.export.MonthlyAggregationCalculator
import com.mttakao.resimemo.ui.screens.daily.DailyIncomeDisplay
import com.mttakao.resimemo.ui.screens.daily.DailyReceiptDisplay
import com.mttakao.resimemo.util.DateUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Locale

class CalendarDayDetailDisplayTest {

    private val june14 = dayStart(2026, Calendar.JUNE, 14)
    private val june25 = dayStart(2026, Calendar.JUNE, 25)

    @Test
    fun dayDetail_showsExpenseSummary() {
        val detail = CalendarViewModel.buildDayDetail(
            june14,
            DayBalance(
                dayStart = june14,
                expenseTotal = 7_661,
                incomeTotal = 0,
                receiptCount = 1,
                incomeCount = 0,
                receipts = listOf(
                    DailyReceiptDisplay(
                        id = 1,
                        storeName = "EneJet シンエネ八幡山SS",
                        categoryLabel = "",
                        note = "",
                        amount = 2_204,
                        itemCount = 1
                    )
                ),
                incomes = emptyList()
            )
        )

        assertTrue(detail.showExpenseSummary)
        assertEquals(7_661, detail.expenseTotal)
        assertEquals(1, detail.receipts.size)
    }

    @Test
    fun dayDetail_hidesIncomeSummaryWhenZero() {
        val detail = CalendarViewModel.buildDayDetail(
            june14,
            DayBalance(
                dayStart = june14,
                expenseTotal = 7_661,
                incomeTotal = 0,
                receiptCount = 1,
                incomeCount = 0,
                receipts = emptyList(),
                incomes = emptyList()
            )
        )

        assertFalse(detail.showIncomeSummary)
        assertEquals(0, detail.incomeTotal)
    }

    @Test
    fun dayDetail_showsIncomeSummaryWhenPresent() {
        val detail = CalendarViewModel.buildDayDetail(
            june25,
            DayBalance(
                dayStart = june25,
                expenseTotal = 1_580,
                incomeTotal = 200_000,
                receiptCount = 1,
                incomeCount = 1,
                receipts = emptyList(),
                incomes = listOf(
                    DailyIncomeDisplay(id = 1, title = "給与", amount = 200_000, memo = "")
                )
            )
        )

        assertTrue(detail.showIncomeSummary)
        assertEquals(200_000, detail.incomeTotal)
        assertEquals(1, detail.incomes.size)
    }

    @Test
    fun dayDetail_balanceIsNotShownInCalendarUiFlags() {
        val detail = CalendarViewModel.buildDayDetail(
            june25,
            DayBalance(
                dayStart = june25,
                expenseTotal = 1_580,
                incomeTotal = 200_000,
                receiptCount = 1,
                incomeCount = 1,
                receipts = emptyList(),
                incomes = emptyList()
            )
        )

        assertEquals(198_420, detail.balance)
        assertTrue(detail.showExpenseSummary)
        assertTrue(detail.showIncomeSummary)
    }

    @Test
    fun dayDetail_emptyDay_doesNotCrash() {
        val detail = CalendarViewModel.buildDayDetail(june14, balance = null)

        assertTrue(detail.isEmpty)
        assertFalse(detail.showExpenseSummary)
        assertFalse(detail.showIncomeSummary)
    }

    @Test
    fun dayDetail_expenseZeroWithIncomeOnly_hidesExpenseSummary() {
        val detail = CalendarViewModel.buildDayDetail(
            june25,
            DayBalance(
                dayStart = june25,
                expenseTotal = 0,
                incomeTotal = 200_000,
                receiptCount = 0,
                incomeCount = 1,
                receipts = emptyList(),
                incomes = listOf(
                    DailyIncomeDisplay(id = 1, title = "給与", amount = 200_000, memo = "")
                )
            )
        )

        assertFalse(detail.showExpenseSummary)
        assertTrue(detail.showIncomeSummary)
        assertFalse(detail.isEmpty)
    }

    @Test
    fun monthlyAggregation_stillExposesBalance() {
        val juneStart = DateUtils.startOfMonth(june25)
        val result = MonthlyAggregationCalculator.compute(
            receipts = emptyList(),
            items = emptyList(),
            categories = emptyList(),
            rangeStartMillis = juneStart,
            incomes = listOf(
                com.mttakao.resimemo.data.db.entity.IncomeEntity(
                    id = 1,
                    title = "給与",
                    amount = 200_000,
                    receivedAt = june25,
                    categoryId = null,
                    memo = "",
                    createdAt = 1L,
                    updatedAt = 1L
                )
            )
        )

        assertEquals(200_000, result.dashboard.balance)
    }

    private fun dayStart(year: Int, month: Int, day: Int): Long =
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
