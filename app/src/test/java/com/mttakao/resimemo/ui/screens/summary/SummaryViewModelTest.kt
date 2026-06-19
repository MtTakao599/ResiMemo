package com.mttakao.resimemo.ui.screens.summary

import com.mttakao.resimemo.domain.calendar.MonthlyPeriodCalculator
import com.mttakao.resimemo.domain.export.SummaryChartData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SummaryViewModelTest {

    @Test
    fun emptyMonthState_showsZeroTotalsAndEmptyLists() {
        val period = MonthlyPeriodCalculator.forLabel(2026, 6, 1)

        val state = SummaryViewModel.emptyMonthState(period)

        assertEquals(period.startDateMillis, state.rangeStart)
        assertEquals(0, state.monthTotal)
        assertTrue(state.storeRanking.isEmpty())
        assertTrue(state.categoryTree.isEmpty())
        assertTrue(state.receipts.isEmpty())
        assertEquals(0, state.dashboard.actualSpending)
        val emptyCategoryChart = SummaryChartData.splitCategoryChartData(state.majorCategorySummaries)
        assertTrue(emptyCategoryChart.slices.isEmpty())
        assertTrue(emptyCategoryChart.adjustments.isEmpty())
        assertTrue(
            SummaryChartData.buildDailySpendingPoints(
                dailySummaries = state.dailySummaries,
                maxSpendingDayStart = null
            ).isEmpty()
        )
    }
}
