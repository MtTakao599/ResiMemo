package com.mttakao.resimemo.util

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.mttakao.resimemo.data.db.entity.DailySummaryRow
import com.mttakao.resimemo.data.db.entity.ReceiptExportRow
import com.mttakao.resimemo.data.db.entity.StoreSummaryRow
import com.mttakao.resimemo.domain.export.CategoryAggregationNode
import com.mttakao.resimemo.domain.export.MajorCategorySummary
import com.mttakao.resimemo.domain.export.MonthlyDashboardSummary
import com.mttakao.resimemo.domain.export.MonthlyAggregation
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class MonthlyPdfExporterTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @After
    fun tearDown() {
        MonthlyPdfExporter.renderPdfForTests = null
    }

    @Test
    fun writeMonthlyReport_producesNonEmptyFile() {
        MonthlyPdfExporter.renderPdfForTests = { _, output ->
            output.write("%PDF-1.4\n%%EOF\n".toByteArray(Charsets.US_ASCII))
        }
        val june7 = dayMillis(2026, Calendar.JUNE, 7)
        val data = sampleReportData(june7)

        val file = MonthlyPdfExporter.writeMonthlyReport(context, data)

        assertTrue(file.exists())
        assertTrue(file.length() > 0)
        assertTrue(String(file.readBytes(), Charsets.US_ASCII).startsWith("%PDF"))
    }

    @Test
    fun writeMonthlyReport_emptyMonth_producesNonEmptyFile() {
        MonthlyPdfExporter.renderPdfForTests = { _, output ->
            output.write("%PDF-1.4\n%%EOF\n".toByteArray(Charsets.US_ASCII))
        }
        val data = MonthlyReportData(
            monthKey = "2026-06",
            monthLabel = "2026年6月",
            monthTotal = 0,
            storeSummaries = emptyList(),
            dailySummaries = emptyList(),
            receipts = emptyList()
        )

        val file = MonthlyPdfExporter.writeMonthlyReport(context, data)

        assertTrue(file.exists())
        assertTrue(file.length() > 0)
    }

    @Test
    fun buildReportContent_includesAllSections() {
        val june7 = dayMillis(2026, Calendar.JUNE, 7)
        val lines = MonthlyPdfReportContent.buildLines(sampleReportData(june7))

        assertTrue(lines.any { it.contains("2026年6月 月次レポート") })
        assertTrue(lines.any { it.contains("収入:") })
        assertTrue(lines.any { it.contains("支出:") })
        assertTrue(lines.any { it.contains("収支:") })
        assertTrue(lines.any { it.contains("店舗別支出") })
        assertTrue(lines.any { it.contains("日別合計") })
        assertTrue(lines.any { it.contains("レシート一覧") })
        assertTrue(lines.any { it.contains("カテゴリ別支出") })
        assertTrue(lines.any { it.contains("1. 店舗A") })
    }

    @Test
    fun buildReportContent_includesPieChartLegend() {
        val june7 = dayMillis(2026, Calendar.JUNE, 7)
        val lines = MonthlyPdfReportContent.buildLines(
            sampleReportData(june7).copy(
                majorCategorySummaries = listOf(
                    com.mttakao.resimemo.domain.export.MajorCategorySummary(
                        categoryName = "食費",
                        amount = 1200,
                        percentage = 80f
                    ),
                    com.mttakao.resimemo.domain.export.MajorCategorySummary(
                        categoryName = "外食",
                        amount = 300,
                        percentage = 20f
                    )
                )
            )
        )

        assertTrue(lines.any { it.contains("食費:") && it.contains("80.0%") })
        assertTrue(lines.any { it.contains("外食:") && it.contains("20.0%") })
    }

    @Test
    fun buildReportContent_includesIncomeExpenseBalance() {
        val june7 = dayMillis(2026, Calendar.JUNE, 7)
        val lines = MonthlyPdfReportContent.buildLines(
            sampleReportData(june7).copy(
                dashboard = MonthlyDashboardSummary(
                    actualSpending = 12_560,
                    incomeTotal = 200_000,
                    balance = 187_440,
                    receiptCount = 5,
                    dailyAverage = 418,
                    maxSpendingDay = null,
                    discountTotal = -207,
                    positiveItemTotal = 12_767
                )
            )
        )

        assertTrue(lines.any { it.contains("収入:") && it.contains("200,000") })
        assertTrue(lines.any { it.contains("支出:") && it.contains("12,560") })
        assertTrue(lines.any { it.contains("収支:") && it.contains("+") && it.contains("187,440") })
        assertTrue(lines.any { it.contains("レシート枚数: 5件") })
        assertTrue(lines.any { it.startsWith("値引・割引:") && it.contains("207") })
    }

    @Test
    fun buildReportContent_expenseTotalMatchesDashboard() {
        val june7 = dayMillis(2026, Calendar.JUNE, 7)
        val expenseTotal = 9268
        val lines = MonthlyPdfReportContent.buildLines(
            sampleReportData(june7).copy(
                monthTotal = expenseTotal,
                dashboard = MonthlyDashboardSummary(
                    actualSpending = expenseTotal,
                    incomeTotal = 200_000,
                    balance = 190_732,
                    receiptCount = 2,
                    dailyAverage = 308,
                    maxSpendingDay = null,
                    discountTotal = -207,
                    positiveItemTotal = 9475
                )
            )
        )

        assertTrue(lines.any { it.contains("支出:") && it.contains("9,268") })
    }

    @Test
    fun buildReportContent_showsDiscountInCategorySection() {
        val june7 = dayMillis(2026, Calendar.JUNE, 7)
        val lines = MonthlyPdfReportContent.buildLines(
            sampleReportData(june7).copy(
                dashboard = MonthlyDashboardSummary(
                    actualSpending = 1500,
                    incomeTotal = 0,
                    balance = -1500,
                    receiptCount = 1,
                    dailyAverage = 50,
                    maxSpendingDay = null,
                    discountTotal = -207,
                    positiveItemTotal = 1707
                )
            )
        )

        val categoryIndex = lines.indexOfFirst { it == "カテゴリ別支出" }
        assertTrue(categoryIndex >= 0)
        val categorySection = lines.drop(categoryIndex)
        assertTrue(categorySection.any { it == "調整" })
        assertTrue(categorySection.any { it.startsWith("値引・割引") && it.contains("207") })
    }

    @Test
    fun buildReportContent_storeRankingIsNumberedWithoutIncome() {
        val june7 = dayMillis(2026, Calendar.JUNE, 7)
        val lines = MonthlyPdfReportContent.buildLines(
            sampleReportData(june7).copy(
                storeSummaries = listOf(
                    StoreSummaryRow(storeName = "オオゼキ 八幡山店", totalAmount = 4768, receiptCount = 1),
                    StoreSummaryRow(storeName = "コメダ珈琲店 調布仙川店", totalAmount = 4500, receiptCount = 1)
                )
            )
        )

        assertTrue(lines.any { it.startsWith("1. オオゼキ 八幡山店") })
        assertTrue(lines.any { it.startsWith("2. コメダ珈琲店 調布仙川店") })
        assertFalse(lines.any { it.contains("収入") && it.contains("店舗別支出") })
    }

    @Test
    fun buildReportContent_categorySectionExcludesIncomeCategories() {
        val june7 = dayMillis(2026, Calendar.JUNE, 7)
        val lines = MonthlyPdfReportContent.buildLines(
            sampleReportData(june7).copy(
                categoryTree = listOf(
                    CategoryAggregationNode(
                        key = "cat:1",
                        name = "食費",
                        amount = 1500,
                        depth = 0
                    )
                )
            )
        )

        val categoryIndex = lines.indexOfFirst { it == "カテゴリ別支出" }
        val categorySection = lines.drop(categoryIndex + 1).takeWhile { !it.startsWith("レシート一覧") }
        assertTrue(categorySection.any { it.contains("食費:") })
        assertFalse(categorySection.any { it.contains("収入:") })
    }

    @Test
    fun pieChartTextLines_excludesNegativeAdjustFromPieLegend() {
        val lines = MonthlyPdfReportContent.pieChartTextLines(
            com.mttakao.resimemo.util.MonthlyPdfContentItem.PieChartSection(
                monthTotal = 2185,
                summaries = listOf(
                    com.mttakao.resimemo.domain.export.MajorCategorySummary(
                        categoryName = "食費",
                        amount = 2185,
                        percentage = 100f,
                        includeInPieChart = true
                    ),
                    com.mttakao.resimemo.domain.export.MajorCategorySummary(
                        categoryName = "調整",
                        amount = -207,
                        percentage = -9.5f,
                        includeInPieChart = false
                    )
                )
            )
        )

        assertTrue(lines.any { it.contains("調整・値引（構成比除外）") })
        val adjustLine = lines.firstOrNull { it.startsWith("調整:") }
        assertNotNull(adjustLine)
        assertTrue(adjustLine!!.contains("-"))
        assertFalse(adjustLine.contains("%"))
    }

    @Test
    fun buildReportContent_includesTaxAdjustmentInLegend() {
        val june7 = dayMillis(2026, Calendar.JUNE, 7)
        val lines = MonthlyPdfReportContent.buildLines(
            sampleReportData(june7).copy(
                monthTotal = 3725,
                majorCategorySummaries = listOf(
                    com.mttakao.resimemo.domain.export.MajorCategorySummary(
                        categoryName = "食費",
                        amount = 3450,
                        percentage = 92.6f
                    ),
                    com.mttakao.resimemo.domain.export.MajorCategorySummary(
                        categoryName = MonthlyAggregation.TAX_ADJUSTMENT_CATEGORY,
                        amount = 275,
                        percentage = 7.4f
                    )
                )
            )
        )

        assertTrue(lines.any { it.contains("食費:") && it.contains("92.6%") })
        assertTrue(lines.any { it.contains("消費税・調整:") && it.contains("275") && it.contains("7.4%") })
    }

    @Test
    fun buildReportContent_includesPeriodRangeWhenProvided() {
        val lines = MonthlyPdfReportContent.buildLines(
            MonthlyReportData(
                monthKey = "2026-06_20260625-20260724",
                monthLabel = "2026年6月",
                periodRangeLabel = "2026/06/25〜2026/07/24",
                monthTotal = 0,
                storeSummaries = emptyList(),
                dailySummaries = emptyList(),
                receipts = emptyList()
            )
        )

        assertTrue(lines.any { it.contains("対象期間: 2026/06/25〜2026/07/24") })
    }

    @Test
    fun buildReportContent_emptyMonth_showsEmptyMessages() {
        val lines = MonthlyPdfReportContent.buildLines(
            MonthlyReportData(
                monthKey = "2026-06",
                monthLabel = "2026年6月",
                monthTotal = 0,
                storeSummaries = emptyList(),
                dailySummaries = emptyList(),
                receipts = emptyList()
            )
        )

        assertTrue(lines.count { it == "データがありません" } >= 4)
    }

    private fun sampleReportData(june7: Long) = MonthlyReportData(
        monthKey = "2026-06",
        monthLabel = "2026年6月",
        monthTotal = 1500,
        dashboard = MonthlyDashboardSummary(
            actualSpending = 1500,
            incomeTotal = 0,
            balance = -1500,
            receiptCount = 1,
            dailyAverage = 50,
            maxSpendingDay = null,
            discountTotal = 0,
            positiveItemTotal = 1500
        ),
        storeSummaries = listOf(
            StoreSummaryRow(storeName = "店舗A", totalAmount = 1500, receiptCount = 1)
        ),
        dailySummaries = listOf(
            DailySummaryRow(dayStart = DateUtils.startOfDay(june7), totalAmount = 1500, receiptCount = 1)
        ),
        categoryTree = listOf(
            CategoryAggregationNode(
                key = "cat:1",
                name = "食費",
                amount = 1500,
                depth = 0,
                children = listOf(
                    CategoryAggregationNode(
                        key = "cat:2",
                        name = "食材",
                        amount = 1500,
                        depth = 1,
                        children = listOf(
                            CategoryAggregationNode(
                                key = "cat:102",
                                name = "肉",
                                amount = 1500,
                                depth = 2
                            )
                        )
                    )
                )
            )
        ),
        majorCategorySummaries = listOf(
            com.mttakao.resimemo.domain.export.MajorCategorySummary(
                categoryName = "食費",
                amount = 1500,
                percentage = 100f
            )
        ),
        receipts = listOf(
            ReceiptExportRow(
                id = 1,
                storeName = "店舗A",
                purchasedAt = june7,
                createdAt = june7,
                totalAmount = 1500,
                taxAmount = 150,
                itemCount = 2
            )
        )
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
