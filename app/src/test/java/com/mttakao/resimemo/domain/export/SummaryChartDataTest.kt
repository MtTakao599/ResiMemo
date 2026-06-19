package com.mttakao.resimemo.domain.export

import com.mttakao.resimemo.data.db.entity.DailySummaryRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Locale

class SummaryChartDataTest {

    private val juneStart = Calendar.getInstance(Locale.JAPAN).apply {
        set(2026, Calendar.JUNE, 1, 0, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    @Test
    fun buildDailySpendingPoints_reflectsSpendingDaysAndMaxDay() {
        val day7 = dayStart(7)
        val day15 = dayStart(15)
        val dailySummaries = listOf(
            DailySummaryRow(dayStart = day7, totalAmount = 957, receiptCount = 1),
            DailySummaryRow(dayStart = day15, totalAmount = 2185, receiptCount = 1)
        )

        val points = SummaryChartData.buildDailySpendingPoints(
            dailySummaries = dailySummaries,
            maxSpendingDayStart = day15
        )

        assertEquals(2, points.size)
        assertEquals(7, points[0].dayOfMonth)
        assertEquals(957, points[0].amount)
        assertFalse(points[0].isMax)
        assertEquals(15, points[1].dayOfMonth)
        assertEquals(2185, points[1].amount)
        assertTrue(points[1].isMax)
    }

    @Test
    fun splitCategoryChartData_excludesNegativeFromSlices() {
        val summaries = listOf(
            MajorCategorySummary("食費", 5120, 70f),
            MajorCategorySummary("日用品", 3480, 30f),
            MajorCategorySummary("調整", -620, 0f, includeInPieChart = false)
        )

        val chartData = SummaryChartData.splitCategoryChartData(summaries)

        assertEquals(2, chartData.slices.size)
        assertTrue(chartData.slices.all { it.amount > 0 })
        assertEquals(1, chartData.adjustments.size)
        assertEquals("調整", chartData.adjustments.first().categoryName)
        assertEquals(-620, chartData.adjustments.first().amount)
    }

    @Test
    fun splitCategoryChartData_emptyForNoReceiptMonth() {
        val chartData = SummaryChartData.splitCategoryChartData(emptyList())
        assertTrue(chartData.slices.isEmpty())
        assertTrue(chartData.adjustments.isEmpty())
    }

    private fun dayStart(dayOfMonth: Int): Long =
        Calendar.getInstance(Locale.JAPAN).apply {
            timeInMillis = juneStart
            set(Calendar.DAY_OF_MONTH, dayOfMonth)
        }.timeInMillis
}
