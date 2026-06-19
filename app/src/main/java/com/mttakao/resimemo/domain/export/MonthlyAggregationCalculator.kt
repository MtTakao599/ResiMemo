package com.mttakao.resimemo.domain.export

import com.mttakao.resimemo.data.db.entity.CategoryEntity
import com.mttakao.resimemo.data.db.entity.DailySummaryRow
import com.mttakao.resimemo.data.db.entity.IncomeEntity
import com.mttakao.resimemo.data.db.entity.ReceiptExportRow
import com.mttakao.resimemo.data.db.entity.ReceiptItemExportRow
import com.mttakao.resimemo.data.db.entity.StoreSummaryRow
import com.mttakao.resimemo.domain.category.CategoryIndex
import com.mttakao.resimemo.domain.category.DiscountCategoryRules
import com.mttakao.resimemo.domain.category.IncomeCategoryRules
import com.mttakao.resimemo.util.DateUtils
import java.util.Calendar
import java.util.Locale

object MonthlyAggregationCalculator {

    const val UNKNOWN_STORE_NAME = "店舗不明"
    const val STORE_RANKING_LIMIT = 10
    const val TOP_PRODUCTS_LIMIT = 10

    fun compute(
        receipts: List<ReceiptExportRow>,
        items: List<ReceiptItemExportRow>,
        categories: List<CategoryEntity>,
        rangeStartMillis: Long,
        rangeEndExclusiveMillis: Long = DateUtils.endOfMonth(rangeStartMillis),
        incomes: List<IncomeEntity> = emptyList()
    ): MonthlyAggregationResult {
        val receiptTotal = MonthlyAggregation.monthTotal(receipts)
        val incomeTotal = incomes.sumOf { it.amount }
        val balance = incomeTotal - receiptTotal
        val storeRanking = storeRanking(receipts)
        val dailySummaries = MonthlyAggregation.dailyTotals(receipts)
        val index = CategoryIndex(categories)
        val discountTotal = DiscountAggregation.discountTotal(items, index)
        val positiveItemTotal = items.filter { it.amount > 0 }.sumOf { it.amount }
        val daysInMonth = daysInPeriod(rangeStartMillis, rangeEndExclusiveMillis)
        val dashboard = MonthlyDashboardSummary(
            actualSpending = receiptTotal,
            incomeTotal = incomeTotal,
            balance = balance,
            receiptCount = receipts.size,
            dailyAverage = if (daysInMonth > 0) receiptTotal / daysInMonth else 0,
            maxSpendingDay = dailySummaries.maxByOrNull { it.totalAmount },
            discountTotal = discountTotal,
            positiveItemTotal = positiveItemTotal
        )
        return MonthlyAggregationResult(
            dashboard = dashboard,
            storeRanking = storeRanking,
            dailySummaries = dailySummaries,
            categoryTree = CategoryAggregation.buildTree(items, categories),
            topProducts = ProductAggregation.topProducts(items),
            majorCategorySummaries = MonthlyAggregation.majorCategoryTotals(
                items = items,
                categories = categories,
                monthTotal = receiptTotal
            ),
            receiptTotal = receiptTotal
        )
    }

    fun storeRanking(receipts: List<ReceiptExportRow>): List<StoreSummaryRow> =
        MonthlyAggregation.storeTotals(receipts)
            .map { row ->
                if (row.storeName.isBlank()) {
                    row.copy(storeName = UNKNOWN_STORE_NAME)
                } else {
                    row
                }
            }
            .sortedByDescending { it.totalAmount }
            .take(STORE_RANKING_LIMIT)

    internal fun daysInPeriod(rangeStartMillis: Long, rangeEndExclusiveMillis: Long): Int {
        val diff = rangeEndExclusiveMillis - rangeStartMillis
        if (diff <= 0) return 0
        return (diff / 86_400_000L).toInt()
    }

    @Deprecated("Use daysInPeriod with explicit range end")
    internal fun daysInMonth(rangeStartMillis: Long): Int {
        val cal = Calendar.getInstance(Locale.JAPAN).apply {
            timeInMillis = DateUtils.startOfMonth(rangeStartMillis)
        }
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }
}

object CategoryAggregation {

    fun buildTree(
        items: List<ReceiptItemExportRow>,
        categories: List<CategoryEntity>
    ): List<CategoryAggregationNode> {
        if (items.isEmpty()) return emptyList()

        val index = CategoryIndex(categories)
        val expenseItems = items.filter { !index.isIncomeCategory(it.categoryId) }
        if (expenseItems.isEmpty()) return emptyList()

        val amountByCategoryId = expenseItems.groupBy { it.categoryId }
            .mapValues { (_, rows) -> rows.sumOf { it.amount } }

        val childrenByParent = categories.groupBy { it.parentId }

        fun subtreeAmount(categoryId: Long): Int {
            val direct = amountByCategoryId[categoryId] ?: 0
            val childAmount = childrenByParent[categoryId]
                .orEmpty()
                .sumOf { subtreeAmount(it.id) }
            return direct + childAmount
        }

        fun buildNode(category: CategoryEntity, depth: Int): CategoryAggregationNode? {
            val childCategories = childrenByParent[category.id]
                .orEmpty()
                .sortedWith(compareBy({ it.sortOrder }, { it.id }))
            val childNodes = childCategories.mapNotNull { buildNode(it, depth + 1) }
            val amount = subtreeAmount(category.id)
            if (amount == 0 && childNodes.isEmpty()) return null
            return CategoryAggregationNode(
                key = "cat:${category.id}",
                name = category.name,
                amount = amount,
                depth = depth,
                children = childNodes
            )
        }

        val majors = categories
            .filter { it.parentId == null }
            .filter { it.name != IncomeCategoryRules.MAJOR && it.name != DiscountCategoryRules.MAJOR }
            .sortedWith(compareBy({ it.sortOrder }, { it.id }))
        val tree = majors.mapNotNull { buildNode(it, depth = 0) }.toMutableList()

        val uncategorized = amountByCategoryId[null] ?: 0
        if (uncategorized != 0) {
            tree += CategoryAggregationNode(
                key = "unclassified",
                name = CategoryIndex.UNCategorizedMajor,
                amount = uncategorized,
                depth = 0
            )
        }
        return tree
    }
}

object ProductAggregation {

    fun topProducts(
        items: List<ReceiptItemExportRow>,
        limit: Int = MonthlyAggregationCalculator.TOP_PRODUCTS_LIMIT
    ): List<ProductAggregationSummary> =
        items
            .filter { DiscountAggregation.isProductRankingItem(it) }
            .groupBy { it.itemName.trim() }
            .map { (name, rows) ->
                val total = rows.sumOf { it.amount }
                val count = rows.size
                ProductAggregationSummary(
                    productName = name,
                    purchaseCount = count,
                    totalAmount = total,
                    averageAmount = if (count > 0) total / count else 0
                )
            }
            .sortedWith(compareByDescending<ProductAggregationSummary> { it.purchaseCount }.thenByDescending { it.totalAmount })
            .take(limit)
}
