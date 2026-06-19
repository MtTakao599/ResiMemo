package com.mttakao.resimemo.ui.screens.settings

import com.mttakao.resimemo.domain.calendar.MonthlyPeriodCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MonthStartDaySettingsTest {

    @Test
    fun formatMonthStartDayLabel_showsEveryMonthDay() {
        assertEquals("毎月 1日", formatMonthStartDayLabel(1))
        assertEquals("毎月 25日", formatMonthStartDayLabel(25))
    }

    @Test
    fun summaryPeriodLabel_visibleWhenStartDayIsNotFirst() {
        val period = MonthlyPeriodCalculator.forLabel(2026, 6, 25)
        assertTrue(period.showsPeriodRange)
        assertEquals("2026/06/25〜2026/07/24", period.periodRangeLabel)
    }
}
