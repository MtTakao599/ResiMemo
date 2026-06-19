package com.mttakao.resimemo.domain.export

import com.mttakao.resimemo.data.db.entity.DailySummaryRow
import com.mttakao.resimemo.data.db.entity.ReceiptExportRow
import com.mttakao.resimemo.data.db.entity.StoreSummaryRow

data class MonthlyDashboardSummary(
    val actualSpending: Int,
    val incomeTotal: Int = 0,
    val balance: Int = 0,
    val receiptCount: Int,
    val dailyAverage: Int,
    val maxSpendingDay: DailySummaryRow?,
    val discountTotal: Int,
    val positiveItemTotal: Int
)

data class CategoryAggregationNode(
    val key: String,
    val name: String,
    val amount: Int,
    val depth: Int,
    val children: List<CategoryAggregationNode> = emptyList()
)

data class ProductAggregationSummary(
    val productName: String,
    val purchaseCount: Int,
    val totalAmount: Int,
    val averageAmount: Int
)

data class MonthlyAggregationResult(
    val dashboard: MonthlyDashboardSummary,
    val storeRanking: List<StoreSummaryRow>,
    val dailySummaries: List<DailySummaryRow>,
    val categoryTree: List<CategoryAggregationNode>,
    val topProducts: List<ProductAggregationSummary>,
    val majorCategorySummaries: List<MajorCategorySummary>,
    val receiptTotal: Int
) {
    val pieChartSlices: List<MajorCategorySummary> =
        majorCategorySummaries.filter { it.includeInPieChart && it.amount > 0 }

    val pieChartAdjustments: List<MajorCategorySummary> =
        majorCategorySummaries.filter { !it.includeInPieChart || it.amount < 0 }
}
