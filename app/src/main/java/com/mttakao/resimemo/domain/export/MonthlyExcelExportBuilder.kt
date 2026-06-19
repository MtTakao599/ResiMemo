package com.mttakao.resimemo.domain.export

import com.mttakao.resimemo.data.db.entity.CategoryEntity
import com.mttakao.resimemo.data.db.entity.IncomeEntity
import com.mttakao.resimemo.data.db.entity.ReceiptExportRow
import com.mttakao.resimemo.data.db.entity.ReceiptItemExportRow
import com.mttakao.resimemo.domain.calendar.MonthlyPeriod
import com.mttakao.resimemo.domain.category.CategoryDisplayOrder
import com.mttakao.resimemo.domain.category.CategoryIndex
import com.mttakao.resimemo.util.DateUtils
import com.mttakao.resimemo.util.MonthlyCsvExporter

object MonthlyExcelExportBuilder {

    fun build(
        period: MonthlyPeriod,
        receipts: List<ReceiptExportRow>,
        items: List<ReceiptItemExportRow>,
        categories: List<CategoryEntity>,
        incomes: List<IncomeEntity>
    ): MonthlyExcelExportData {
        val index = CategoryIndex(categories)
        val aggregation = MonthlyAggregationCalculator.compute(
            receipts = receipts,
            items = items,
            categories = categories,
            rangeStartMillis = period.startDateMillis,
            rangeEndExclusiveMillis = period.endDateExclusiveMillis,
            incomes = incomes
        )
        return MonthlyExcelExportData(
            period = period,
            detailRows = buildDetailRows(items, incomes, index),
            balanceRows = buildBalanceRows(aggregation.dashboard, incomes.size),
            categoryRows = buildCategoryRows(items, categories, index),
            storeRows = buildStoreRows(items, index),
            productRows = buildProductRows(items, index),
            incomeRows = buildIncomeRows(incomes, index),
            adjustmentRows = buildAdjustmentRows(items, index)
        )
    }

    private fun buildDetailRows(
        items: List<ReceiptItemExportRow>,
        incomes: List<IncomeEntity>,
        index: CategoryIndex
    ): List<ExcelDetailRow> {
        val expenseRows = items.map { item ->
            val purchaseMillis = MonthlyAggregation.purchaseDateForItemExport(item)
            val categoryColumns = MonthlyCsvExporter.categoryColumnsForItemExport(item.categoryId, index)
            val type = if (DiscountAggregation.isDiscountItem(item, index)) {
                EXCEL_TYPE_ADJUSTMENT
            } else {
                EXCEL_TYPE_EXPENSE
            }
            ExcelDetailRow(
                dateMillis = purchaseMillis,
                yearMonth = DateUtils.formatMonthKey(purchaseMillis),
                type = type,
                storeName = item.storeName,
                productName = item.itemName,
                amount = item.amount,
                major = categoryColumns.major,
                middle = categoryColumns.middle,
                minor = categoryColumns.minor,
                categoryPath = categoryColumns.fullPath,
                memo = combinedMemo(item.itemNote, item.receiptNote),
                receiptId = item.receiptId,
                itemId = item.itemId
            )
        }
        val incomeRows = incomes.map { income ->
            val categoryColumns = MonthlyCsvExporter.categoryColumnsForItemExport(income.categoryId, index)
            ExcelDetailRow(
                dateMillis = income.receivedAt,
                yearMonth = DateUtils.formatMonthKey(income.receivedAt),
                type = EXCEL_TYPE_INCOME,
                storeName = "",
                productName = income.title,
                amount = income.amount,
                major = categoryColumns.major,
                middle = categoryColumns.middle,
                minor = categoryColumns.minor,
                categoryPath = categoryColumns.fullPath,
                memo = income.memo,
                receiptId = 0L,
                itemId = income.id
            )
        }
        return (expenseRows + incomeRows).sortedWith(
            compareBy<ExcelDetailRow> { it.dateMillis }.thenBy { it.productName }
        )
    }

    private fun buildBalanceRows(
        dashboard: MonthlyDashboardSummary,
        incomeCount: Int
    ): List<ExcelBalanceRow> = listOf(
        ExcelBalanceRow("収入合計", dashboard.incomeTotal),
        ExcelBalanceRow("支出合計", dashboard.actualSpending),
        ExcelBalanceRow("値引・調整", dashboard.discountTotal),
        ExcelBalanceRow("収支", dashboard.balance),
        ExcelBalanceRow("レシート枚数", dashboard.receiptCount),
        ExcelBalanceRow("収入件数", incomeCount)
    )

    private fun buildCategoryRows(
        items: List<ReceiptItemExportRow>,
        categories: List<CategoryEntity>,
        index: CategoryIndex
    ): List<ExcelCategorySummaryRow> {
        val categoryById = categories.associateBy { it.id }
        return items
            .filter { item ->
                !index.isIncomeCategory(item.categoryId) &&
                    !DiscountAggregation.isDiscountItem(item, index)
            }
            .groupBy { it.categoryId }
            .map { (categoryId, rows) ->
                val columns = MonthlyCsvExporter.categoryColumnsForItemExport(categoryId, index)
                val middleEntity = categoryId?.let { findMiddleCategory(it, categoryById) }
                val minorEntity = categoryId?.let(categoryById::get)
                ExcelCategorySummaryRow(
                    major = columns.major,
                    middle = columns.middle,
                    minor = columns.minor,
                    categoryPath = columns.fullPath,
                    count = rows.size,
                    amount = rows.sumOf { it.amount },
                    sortMajorRank = CategoryDisplayOrder.majorRank(columns.major),
                    sortMiddleOrder = middleEntity?.sortOrder ?: Int.MAX_VALUE,
                    sortMinorOrder = minorEntity?.sortOrder ?: Int.MAX_VALUE
                )
            }
            .sortedWith(
                compareBy<ExcelCategorySummaryRow> { it.sortMajorRank }
                    .thenBy { it.sortMiddleOrder }
                    .thenBy { it.sortMinorOrder }
                    .thenBy { it.categoryPath }
            )
    }

    private fun buildStoreRows(
        items: List<ReceiptItemExportRow>,
        index: CategoryIndex
    ): List<ExcelStoreSummaryRow> =
        items
            .filter { !index.isIncomeCategory(it.categoryId) }
            .groupBy { row ->
                if (row.storeName.isBlank()) {
                    MonthlyAggregationCalculator.UNKNOWN_STORE_NAME
                } else {
                    row.storeName
                }
            }
            .map { (storeName, rows) ->
                ExcelStoreSummaryRow(
                    storeName = storeName,
                    count = rows.size,
                    amount = rows.sumOf { it.amount }
                )
            }
            .sortedByDescending { it.amount }

    private fun buildProductRows(
        items: List<ReceiptItemExportRow>,
        index: CategoryIndex
    ): List<ExcelProductSummaryRow> =
        items
            .filter { DiscountAggregation.isProductRankingItem(it) }
            .groupBy { it.itemName.trim() }
            .map { (name, rows) ->
                val total = rows.sumOf { it.amount }
                val count = rows.size
                val mainCategory = rows
                    .map { MonthlyCsvExporter.categoryColumnsForItemExport(it.categoryId, index).fullPath }
                    .groupingBy { it }
                    .eachCount()
                    .maxByOrNull { it.value }
                    ?.key
                    .orEmpty()
                ExcelProductSummaryRow(
                    productName = name,
                    count = count,
                    totalAmount = total,
                    averageAmount = if (count > 0) total / count else 0,
                    mainCategory = mainCategory
                )
            }
            .sortedByDescending { it.totalAmount }

    private fun buildIncomeRows(
        incomes: List<IncomeEntity>,
        index: CategoryIndex
    ): List<ExcelIncomeRow> =
        incomes
            .sortedBy { it.receivedAt }
            .map { income ->
                val columns = MonthlyCsvExporter.categoryColumnsForItemExport(income.categoryId, index)
                ExcelIncomeRow(
                    dateMillis = income.receivedAt,
                    title = income.title,
                    amount = income.amount,
                    major = columns.major,
                    middle = columns.middle,
                    minor = columns.minor,
                    categoryPath = columns.fullPath,
                    memo = income.memo,
                    incomeId = income.id
                )
            }

    private fun buildAdjustmentRows(
        items: List<ReceiptItemExportRow>,
        index: CategoryIndex
    ): List<ExcelAdjustmentRow> =
        items
            .filter { DiscountAggregation.isDiscountItem(it, index) }
            .sortedBy { MonthlyAggregation.purchaseDateForItemExport(it) }
            .map { item ->
                val categoryColumns = MonthlyCsvExporter.categoryColumnsForItemExport(item.categoryId, index)
                ExcelAdjustmentRow(
                    dateMillis = MonthlyAggregation.purchaseDateForItemExport(item),
                    storeName = item.storeName,
                    content = item.itemName,
                    amount = item.amount,
                    categoryPath = categoryColumns.fullPath,
                    receiptId = item.receiptId,
                    itemId = item.itemId
                )
            }

    private fun combinedMemo(itemNote: String, receiptNote: String): String {
        val parts = listOf(itemNote, receiptNote).filter { it.isNotBlank() }
        return parts.joinToString(" / ")
    }

    private fun findMiddleCategory(
        categoryId: Long,
        categoryById: Map<Long, CategoryEntity>
    ): CategoryEntity? {
        val leaf = categoryById[categoryId] ?: return null
        val parent = leaf.parentId?.let(categoryById::get) ?: return null
        return if (parent.parentId == null) null else parent
    }
}
