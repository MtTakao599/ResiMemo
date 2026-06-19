package com.mttakao.resimemo.domain.export

import com.mttakao.resimemo.data.db.entity.IncomeEntity
import com.mttakao.resimemo.data.db.entity.ReceiptExportRow
import com.mttakao.resimemo.data.db.entity.ReceiptItemExportRow
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.Locale

class MonthlyAggregationIncomeTest {

    private val juneStart = monthStart(2026, Calendar.JUNE)

    @Test
    fun balance_equalsIncomeMinusExpense() {
        val receipts = listOf(
            receipt(1, total = 2185, store = "ココカラファイン 上北沢店"),
            receipt(2, total = 4500, store = "コメダ")
        )
        val incomes = listOf(
            income(title = "給与", amount = 200_000, receivedAt = dayMillis(2026, Calendar.JUNE, 25))
        )

        val result = MonthlyAggregationCalculator.compute(
            receipts = receipts,
            items = emptyList(),
            categories = emptyList(),
            rangeStartMillis = juneStart,
            incomes = incomes
        )

        assertEquals(200_000, result.dashboard.incomeTotal)
        assertEquals(6685, result.dashboard.actualSpending)
        assertEquals(193_315, result.dashboard.balance)
    }

    @Test
    fun incomeOnlyMonth_showsIncomeWithoutExpense() {
        val incomes = listOf(
            income(title = "給与", amount = 200_000, receivedAt = dayMillis(2026, Calendar.JUNE, 25))
        )

        val result = MonthlyAggregationCalculator.compute(
            receipts = emptyList(),
            items = emptyList(),
            categories = emptyList(),
            rangeStartMillis = juneStart,
            incomes = incomes
        )

        assertEquals(200_000, result.dashboard.incomeTotal)
        assertEquals(0, result.dashboard.actualSpending)
        assertEquals(200_000, result.dashboard.balance)
        assertEquals(0, result.dashboard.receiptCount)
    }

    @Test
    fun expenseOnlyMonth_showsZeroIncomeAndNegativeBalance() {
        val receipts = listOf(receipt(1, total = 2185))
        val items = listOf(
            ReceiptItemExportRow(
                purchasedAt = dayMillis(2026, Calendar.JUNE, 15),
                createdAt = dayMillis(2026, Calendar.JUNE, 15),
                storeName = "店",
                itemName = "商品",
                amount = 2185
            )
        )

        val result = MonthlyAggregationCalculator.compute(
            receipts = receipts,
            items = items,
            categories = emptyList(),
            rangeStartMillis = juneStart,
            incomes = emptyList()
        )

        assertEquals(0, result.dashboard.incomeTotal)
        assertEquals(2185, result.dashboard.actualSpending)
        assertEquals(-2185, result.dashboard.balance)
    }

    @Test
    fun noIncomeNoExpenseMonth_isZero() {
        val result = MonthlyAggregationCalculator.compute(
            receipts = emptyList(),
            items = emptyList(),
            categories = emptyList(),
            rangeStartMillis = juneStart,
            incomes = emptyList()
        )

        assertEquals(0, result.dashboard.incomeTotal)
        assertEquals(0, result.dashboard.actualSpending)
        assertEquals(0, result.dashboard.balance)
    }

    private fun receipt(
        id: Long,
        total: Int,
        store: String = "店舗"
    ) = ReceiptExportRow(
        id = id,
        storeName = store,
        purchasedAt = dayMillis(2026, Calendar.JUNE, 15),
        createdAt = dayMillis(2026, Calendar.JUNE, 15),
        totalAmount = total,
        taxAmount = null,
        itemCount = 1
    )

    private fun income(
        title: String,
        amount: Int,
        receivedAt: Long
    ) = IncomeEntity(
        id = 1,
        title = title,
        amount = amount,
        receivedAt = receivedAt,
        categoryId = null,
        memo = "",
        createdAt = receivedAt,
        updatedAt = receivedAt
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

    private fun monthStart(year: Int, month: Int): Long =
        com.mttakao.resimemo.util.DateUtils.startOfMonth(dayMillis(year, month, 1))
}
