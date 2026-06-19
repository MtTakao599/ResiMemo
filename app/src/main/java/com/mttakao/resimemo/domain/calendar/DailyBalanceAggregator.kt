package com.mttakao.resimemo.domain.calendar

import com.mttakao.resimemo.data.db.entity.IncomeEntity
import com.mttakao.resimemo.data.db.entity.ReceiptListRowEntity
import com.mttakao.resimemo.ui.screens.daily.DailyEntry
import com.mttakao.resimemo.ui.screens.daily.DailyGroup
import com.mttakao.resimemo.ui.screens.daily.DailyIncomeDisplay
import com.mttakao.resimemo.ui.screens.daily.DailyReceiptDisplay
import com.mttakao.resimemo.util.DateUtils

data class DayBalance(
    val dayStart: Long,
    val expenseTotal: Int,
    val incomeTotal: Int,
    val receiptCount: Int,
    val incomeCount: Int,
    val receipts: List<DailyReceiptDisplay>,
    val incomes: List<DailyIncomeDisplay>
) {
    val balance: Int get() = incomeTotal - expenseTotal
}

/**
 * 日別一覧・カレンダーで共通の日次集計。
 * 支出はレシート合計（値引・割引を含む）、収入は IncomeEntity.amount の合計。
 */
object DailyBalanceAggregator {

    fun aggregateByDay(
        receipts: List<ReceiptListRowEntity>,
        incomes: List<IncomeEntity>
    ): Map<Long, DayBalance> {
        val receiptGroups = receipts.groupBy {
            DateUtils.receiptListDayStart(it.purchasedAt, it.createdAt)
        }
        val incomeGroups = incomes.groupBy { DateUtils.startOfDay(it.receivedAt) }
        val allDays = (receiptGroups.keys + incomeGroups.keys).distinct()
        return allDays.associateWith { day ->
            val dayReceipts = receiptGroups[day].orEmpty()
            val dayIncomes = incomeGroups[day].orEmpty()
            DayBalance(
                dayStart = day,
                expenseTotal = dayReceipts.sumOf { it.totalAmount },
                incomeTotal = dayIncomes.sumOf { it.amount },
                receiptCount = dayReceipts.size,
                incomeCount = dayIncomes.size,
                receipts = dayReceipts.map { receipt ->
                    DailyReceiptDisplay(
                        id = receipt.id,
                        storeName = receipt.storeName,
                        categoryLabel = "",
                        note = receipt.note,
                        amount = receipt.totalAmount,
                        itemCount = receipt.itemCount
                    )
                },
                incomes = dayIncomes.map { income ->
                    DailyIncomeDisplay(
                        id = income.id,
                        title = income.title,
                        amount = income.amount,
                        memo = income.memo
                    )
                }
            )
        }
    }

    fun buildDailyGroups(
        receipts: List<ReceiptListRowEntity>,
        incomes: List<IncomeEntity>
    ): List<DailyGroup> =
        aggregateByDay(receipts, incomes)
            .values
            .sortedByDescending { it.dayStart }
            .map { balance ->
                DailyGroup(
                    dayStart = balance.dayStart,
                    expenseTotal = balance.expenseTotal,
                    incomeTotal = balance.incomeTotal,
                    entries = buildList {
                        balance.incomes.forEach { income ->
                            add(DailyEntry.Income(income))
                        }
                        balance.receipts.forEach { receipt ->
                            add(DailyEntry.Receipt(receipt))
                        }
                    }
                )
            }
}
