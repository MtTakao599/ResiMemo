package com.mttakao.resimemo.util



import com.mttakao.resimemo.data.db.entity.DailySummaryRow

import com.mttakao.resimemo.data.db.entity.ReceiptExportRow

import com.mttakao.resimemo.data.db.entity.StoreSummaryRow

import com.mttakao.resimemo.domain.export.CategoryAggregationNode
import com.mttakao.resimemo.domain.export.MajorCategorySummary
import com.mttakao.resimemo.domain.export.MonthlyAggregation
import com.mttakao.resimemo.domain.export.MonthlyDashboardSummary

import java.util.Locale



data class MonthlyReportData(

    val monthKey: String,

    val monthLabel: String,

    val periodRangeLabel: String? = null,

    val monthTotal: Int,

    val dashboard: MonthlyDashboardSummary? = null,

    val storeSummaries: List<StoreSummaryRow>,

    val dailySummaries: List<DailySummaryRow>,

    val majorCategorySummaries: List<MajorCategorySummary> = emptyList(),

    val categoryTree: List<CategoryAggregationNode> = emptyList(),

    val receipts: List<ReceiptExportRow>

)



internal sealed interface MonthlyPdfContentItem {

    data class TextLine(val text: String, val style: TextStyle) : MonthlyPdfContentItem

    data class PieChartSection(

        val summaries: List<MajorCategorySummary>,

        val monthTotal: Int

    ) : MonthlyPdfContentItem

}



internal enum class TextStyle {

    Title,

    Section,

    Body,

    Gap

}



internal object MonthlyPdfReportContent {



    fun buildContent(data: MonthlyReportData): List<MonthlyPdfContentItem> {

        val items = mutableListOf<MonthlyPdfContentItem>()

        items += text("${data.monthLabel} 月次レポート", TextStyle.Title)

        data.periodRangeLabel?.let { rangeLabel ->
            items += text("対象期間: $rangeLabel", TextStyle.Body)
        }

        items += gap()

        data.dashboard?.let { dashboard ->
            items += text("収入: ${CurrencyUtils.formatYen(dashboard.incomeTotal)}", TextStyle.Body)
            items += text("支出: ${CurrencyUtils.formatYen(dashboard.actualSpending)}", TextStyle.Body)
            items += text("収支: ${CurrencyUtils.formatSignedYen(dashboard.balance)}", TextStyle.Body)
            items += text("レシート枚数: ${dashboard.receiptCount}件", TextStyle.Body)
            if (dashboard.discountTotal < 0) {
                items += text("値引・割引: ${CurrencyUtils.formatYen(dashboard.discountTotal)}", TextStyle.Body)
            }
            items += gap()
        } ?: run {
            items += text("支出: ${CurrencyUtils.formatYen(data.monthTotal)}", TextStyle.Body)
            items += gap()
        }

        items += MonthlyPdfContentItem.PieChartSection(

            summaries = data.majorCategorySummaries,

            monthTotal = data.monthTotal

        )

        items += gap()

        items += text("店舗別支出", TextStyle.Section)

        if (data.storeSummaries.isEmpty()) {

            items += text("データがありません", TextStyle.Body)

        } else {

            data.storeSummaries.forEachIndexed { index, row ->

                items += text(

                    "${index + 1}. ${row.storeName}  ${CurrencyUtils.formatYen(row.totalAmount)}",

                    TextStyle.Body

                )

            }

        }

        items += gap()

        items += text("日別合計", TextStyle.Section)

        if (data.dailySummaries.isEmpty()) {

            items += text("データがありません", TextStyle.Body)

        } else {

            data.dailySummaries.forEach { row ->

                items += text(

                    "${DateUtils.formatDate(row.dayStart)} (${row.receiptCount}件): " +

                        CurrencyUtils.formatYen(row.totalAmount),

                    TextStyle.Body

                )

            }

        }

        items += gap()

        items += text("カテゴリ別支出", TextStyle.Section)

        if (data.categoryTree.isEmpty() && (data.dashboard?.discountTotal ?: 0) >= 0) {

            items += text("データがありません", TextStyle.Body)

        } else {

            categoryTreeLines(data.categoryTree).forEach { line ->

                items += text(line, TextStyle.Body)

            }

            val discountTotal = data.dashboard?.discountTotal ?: 0
            if (discountTotal < 0) {
                items += text("調整", TextStyle.Body)
                items += text(
                    "値引・割引  ${CurrencyUtils.formatYen(discountTotal)}",
                    TextStyle.Body
                )
            }

        }

        items += gap()

        items += text("レシート一覧", TextStyle.Section)

        val sortedReceipts = MonthlyAggregation.sortReceipts(data.receipts, ascending = false)

        if (sortedReceipts.isEmpty()) {

            items += text("データがありません", TextStyle.Body)

        } else {

            sortedReceipts.forEach { row ->

                val purchaseDate = DateUtils.formatDate(

                    MonthlyAggregation.purchaseDateForExport(row.purchasedAt, row.createdAt)

                )

                items += text(

                    "$purchaseDate  ${row.storeName}  ${CurrencyUtils.formatYen(row.totalAmount)}",

                    TextStyle.Body

                )

            }

        }

        return items

    }



    fun buildLines(data: MonthlyReportData): List<String> =

        buildContent(data).flatMap { item ->

            when (item) {

                is MonthlyPdfContentItem.TextLine -> {

                    when (item.style) {

                        TextStyle.Gap -> listOf("")

                        else -> listOf(item.text)

                    }

                }

                is MonthlyPdfContentItem.PieChartSection -> pieChartTextLines(item)

            }

        }



    fun pieChartTextLines(section: MonthlyPdfContentItem.PieChartSection): List<String> {

        val lines = mutableListOf("カテゴリ別支出（構成比）")

        val slices = section.summaries.filter { it.includeInPieChart && it.amount > 0 }
        val adjustmentLines = section.summaries.filter { !it.includeInPieChart || it.amount < 0 }

        if (slices.isEmpty() && adjustmentLines.isEmpty() || section.monthTotal <= 0) {

            lines += "データがありません"

        } else {

            if (slices.isNotEmpty()) {
                lines += legendLines(slices)
            }
            if (adjustmentLines.isNotEmpty()) {
                lines += "調整・値引（構成比除外）"
                lines += adjustmentLines.map { line ->
                    "${line.categoryName}: ${CurrencyUtils.formatYen(line.amount)}"
                }
            }

        }

        return lines

    }



    fun legendLines(summaries: List<MajorCategorySummary>): List<String> =

        summaries.map { summary ->

            "${summary.categoryName}: ${CurrencyUtils.formatYen(summary.amount)} " +

                "(${formatPercent(summary.percentage)})"

        }



    fun formatPercent(percentage: Float): String =

        String.format(Locale.JAPAN, "%.1f%%", percentage)

    fun categoryTreeLines(nodes: List<CategoryAggregationNode>): List<String> {
        val lines = mutableListOf<String>()
        fun appendNode(node: CategoryAggregationNode) {
            val indent = "  ".repeat(node.depth)
            lines += "$indent${node.name}: ${CurrencyUtils.formatYen(node.amount)}"
            node.children.forEach { appendNode(it) }
        }
        nodes.forEach { appendNode(it) }
        return lines
    }



    private fun text(text: String, style: TextStyle): MonthlyPdfContentItem.TextLine =

        MonthlyPdfContentItem.TextLine(text, style)



    private fun gap(): MonthlyPdfContentItem.TextLine =

        MonthlyPdfContentItem.TextLine("", TextStyle.Gap)

}

