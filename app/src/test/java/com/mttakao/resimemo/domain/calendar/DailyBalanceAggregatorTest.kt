package com.mttakao.resimemo.domain.calendar

import com.mttakao.resimemo.data.db.entity.IncomeEntity
import com.mttakao.resimemo.data.db.entity.ReceiptListRowEntity
import com.mttakao.resimemo.ui.screens.calendar.CalendarViewModel
import com.mttakao.resimemo.util.DateUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Locale

class DailyBalanceAggregatorTest {

    private val june15 = dayMillis(2026, Calendar.JUNE, 15)
    private val june25 = dayMillis(2026, Calendar.JUNE, 25)

    @Test
    fun aggregate_expenseOnlyDay() {
        val balances = DailyBalanceAggregator.aggregateByDay(
            receipts = listOf(
                receipt(id = 1, day = june15, amount = 2185, store = "ココカラファイン 上北沢店")
            ),
            incomes = emptyList()
        )
        val balance = balances[DateUtils.startOfDay(june15)]!!

        assertEquals(2185, balance.expenseTotal)
        assertEquals(0, balance.incomeTotal)
        assertEquals(-2185, balance.balance)
    }

    @Test
    fun aggregate_incomeOnlyDay() {
        val balances = DailyBalanceAggregator.aggregateByDay(
            receipts = emptyList(),
            incomes = listOf(income(id = 1, day = june25, amount = 200_000, title = "給与"))
        )
        val balance = balances[DateUtils.startOfDay(june25)]!!

        assertEquals(0, balance.expenseTotal)
        assertEquals(200_000, balance.incomeTotal)
        assertEquals(200_000, balance.balance)
    }

    @Test
    fun aggregate_mixedIncomeAndExpenseOnSameDay() {
        val day = DateUtils.startOfDay(june25)
        val balances = DailyBalanceAggregator.aggregateByDay(
            receipts = listOf(receipt(id = 1, day = june25, amount = 1580, store = "サミット")),
            incomes = listOf(income(id = 1, day = june25, amount = 200_000, title = "給与"))
        )
        val balance = balances[day]!!

        assertEquals(1580, balance.expenseTotal)
        assertEquals(200_000, balance.incomeTotal)
        assertEquals(198_420, balance.balance)
    }

    @Test
    fun aggregate_discountReceiptIncludedInExpenseTotal() {
        val day = DateUtils.startOfDay(june15)
        val balances = DailyBalanceAggregator.aggregateByDay(
            receipts = listOf(
                receipt(id = 1, day = june15, amount = 2185, store = "店舗"),
                receipt(id = 2, day = june15, amount = -100, store = "値引")
            ),
            incomes = emptyList()
        )

        assertEquals(2085, balances[day]!!.expenseTotal)
    }

    @Test
    fun aggregate_incomeIsNotCountedAsExpense() {
        val balances = DailyBalanceAggregator.aggregateByDay(
            receipts = emptyList(),
            incomes = listOf(income(id = 1, day = june25, amount = 200_000, title = "給与"))
        )

        assertTrue(balances.values.all { it.expenseTotal == 0 })
    }

    @Test
    fun buildDayDetail_emptyDay() {
        val detail = CalendarViewModel.buildDayDetail(DateUtils.startOfDay(june15), balance = null)

        assertTrue(detail.isEmpty)
        assertEquals(0, detail.expenseTotal)
        assertEquals("2026年6月15日", detail.dateLabel)
    }

    @Test
    fun buildDayDetail_selectedDayMatchesBalances() {
        val day = DateUtils.startOfDay(june25)
        val balance = DayBalance(
            dayStart = day,
            expenseTotal = 1580,
            incomeTotal = 200_000,
            receiptCount = 1,
            incomeCount = 1,
            receipts = emptyList(),
            incomes = emptyList()
        )
        val detail = CalendarViewModel.buildDayDetail(day, balance)

        assertEquals(1580, detail.expenseTotal)
        assertEquals(200_000, detail.incomeTotal)
        assertTrue(detail.showExpenseSummary)
        assertTrue(detail.showIncomeSummary)
        assertEquals(false, detail.isEmpty)
    }

    private fun receipt(
        id: Long,
        day: Long,
        amount: Int,
        store: String
    ) = ReceiptListRowEntity(
        id = id,
        storeName = store,
        purchasedAt = day,
        createdAt = day,
        totalAmount = amount,
        note = "",
        categoryName = null,
        itemCount = 1
    )

    private fun income(
        id: Long,
        day: Long,
        amount: Int,
        title: String
    ) = IncomeEntity(
        id = id,
        title = title,
        amount = amount,
        receivedAt = DateUtils.startOfDay(day),
        categoryId = null,
        memo = "",
        createdAt = 1L,
        updatedAt = 1L
    )

    private fun dayMillis(year: Int, month: Int, day: Int): Long =
        Calendar.getInstance(Locale.JAPAN).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
}
