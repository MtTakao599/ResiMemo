package com.mttakao.resimemo.domain.export

import com.mttakao.resimemo.data.db.entity.CategoryEntity
import com.mttakao.resimemo.data.db.entity.DailySummaryRow
import com.mttakao.resimemo.data.db.entity.ReceiptExportRow
import com.mttakao.resimemo.data.db.entity.ReceiptItemExportRow
import com.mttakao.resimemo.data.db.entity.StoreSummaryRow
import com.mttakao.resimemo.domain.category.CategoryIndex
import com.mttakao.resimemo.util.DateUtils

object MonthlyAggregation {

    const val TAX_ADJUSTMENT_CATEGORY = "消費税・調整"

    fun effectiveDate(purchasedAt: Long?, createdAt: Long): Long = purchasedAt ?: createdAt

    fun monthTotal(receipts: List<ReceiptExportRow>): Int =
        receipts.sumOf { it.totalAmount }

    fun storeTotals(receipts: List<ReceiptExportRow>): List<StoreSummaryRow> =
        receipts
            .groupBy { it.storeName }
            .map { (storeName, rows) ->
                StoreSummaryRow(
                    storeName = storeName,
                    totalAmount = rows.sumOf { it.totalAmount },
                    receiptCount = rows.size
                )
            }
            .sortedByDescending { it.totalAmount }

    fun dailyTotals(receipts: List<ReceiptExportRow>): List<DailySummaryRow> =
        receipts
            .groupBy { DateUtils.receiptListDayStart(it.purchasedAt, it.createdAt) }
            .map { (dayStart, rows) ->
                DailySummaryRow(
                    dayStart = dayStart,
                    totalAmount = rows.sumOf { it.totalAmount },
                    receiptCount = rows.size
                )
            }
            .sortedByDescending { it.dayStart }

    fun sortReceipts(
        receipts: List<ReceiptExportRow>,
        ascending: Boolean
    ): List<ReceiptExportRow> {
        val comparator = compareBy<ReceiptExportRow>({ effectiveDate(it.purchasedAt, it.createdAt) }, { it.id })
        return if (ascending) {
            receipts.sortedWith(comparator)
        } else {
            receipts.sortedWith(comparator.reversed())
        }
    }

    fun purchaseDateForExport(purchasedAt: Long?, createdAt: Long): Long =
        DateUtils.startOfDay(effectiveDate(purchasedAt, createdAt))

    fun purchaseDateForItemExport(row: ReceiptItemExportRow): Long =
        purchaseDateForExport(row.purchasedAt, row.createdAt)

    fun majorCategoryTotals(
        items: List<ReceiptItemExportRow>,
        categories: List<CategoryEntity>,
        monthTotal: Int
    ): List<MajorCategorySummary> {
        if (items.isEmpty() || monthTotal <= 0) return emptyList()

        val index = CategoryIndex(categories)
        val amountByMajor = items
            .groupBy { index.majorCategoryName(it.categoryId) }
            .mapValues { (_, rows) -> rows.sumOf { it.amount } }
            .filterValues { it != 0 }

        val summaries = sortMajorCategoryNames(amountByMajor.keys, categories).map { name ->
            val amount = amountByMajor.getValue(name)
            MajorCategorySummary(
                categoryName = name,
                amount = amount,
                percentage = amount * 100f / monthTotal,
                includeInPieChart = amount > 0
            )
        }
        val categorySum = summaries.sumOf { it.amount }
        val adjustment = monthTotal - categorySum
        return if (adjustment > 0) {
            summaries + MajorCategorySummary(
                categoryName = TAX_ADJUSTMENT_CATEGORY,
                amount = adjustment,
                percentage = adjustment * 100f / monthTotal,
                includeInPieChart = true
            )
        } else {
            summaries
        }
    }

    internal fun sortMajorCategoryNames(
        names: Set<String>,
        categories: List<CategoryEntity>
    ): List<String> {
        val majorOrder = categories
            .filter { it.parentId == null }
            .sortedWith(compareBy({ it.sortOrder }, { it.id }))
            .map { it.name }
        val ordered = majorOrder.filter { it in names }
        val extras = names
            .filter { it !in majorOrder && it != CategoryIndex.UNCategorizedMajor }
            .sorted()
        val unclassified = if (CategoryIndex.UNCategorizedMajor in names) {
            listOf(CategoryIndex.UNCategorizedMajor)
        } else {
            emptyList()
        }
        return ordered + extras + unclassified
    }
}
