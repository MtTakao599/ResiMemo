package com.mttakao.resimemo.domain.export

import com.mttakao.resimemo.data.db.entity.DailySummaryRow
import java.util.Calendar
import java.util.Locale

data class DailySpendingChartPoint(
    val dayOfMonth: Int,
    val monthOfYear: Int,
    val amount: Int,
    val isMax: Boolean
) {
    val dayLabel: String get() = "$monthOfYear/$dayOfMonth"
}

data class CategoryChartData(
    val slices: List<MajorCategorySummary>,
    val adjustments: List<MajorCategorySummary>
)

object SummaryChartData {

    fun buildDailySpendingPoints(
        dailySummaries: List<DailySummaryRow>,
        maxSpendingDayStart: Long?
    ): List<DailySpendingChartPoint> =
        dailySummaries
            .map { row ->
                val calendar = Calendar.getInstance(Locale.JAPAN).apply {
                    timeInMillis = row.dayStart
                }
                DailySpendingChartPoint(
                    dayOfMonth = calendar.get(Calendar.DAY_OF_MONTH),
                    monthOfYear = calendar.get(Calendar.MONTH) + 1,
                    amount = row.totalAmount,
                    isMax = maxSpendingDayStart != null && row.dayStart == maxSpendingDayStart
                )
            }
            .sortedBy { it.dayOfMonth }

    fun splitCategoryChartData(summaries: List<MajorCategorySummary>): CategoryChartData {
        val slices = summaries.filter { it.includeInPieChart && it.amount > 0 }
        val adjustments = summaries.filter { !it.includeInPieChart || it.amount < 0 }
        return CategoryChartData(slices = slices, adjustments = adjustments)
    }
}
