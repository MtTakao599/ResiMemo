package com.mttakao.resimemo.domain.calendar

import com.mttakao.resimemo.util.DateUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Locale

class MonthlyPeriodCalculatorTest {

    @Test
    fun forLabel_monthStartDay1_june2026() {
        val period = MonthlyPeriodCalculator.forLabel(2026, 6, 1)

        assertEquals("2026-06", period.labelYearMonth)
        assertEquals(ymd(2026, 6, 1), period.startDateMillis)
        assertEquals(ymd(2026, 7, 1), period.endDateExclusiveMillis)
        assertEquals(ymd(2026, 6, 30), period.endDateInclusiveMillis)
        assertEquals("2026/06/01〜2026/06/30", period.periodRangeLabel)
        assertFalse(period.showsPeriodRange)
    }

    @Test
    fun forLabel_monthStartDay25_june2026() {
        val period = MonthlyPeriodCalculator.forLabel(2026, 6, 25)

        assertEquals("2026-06", period.labelYearMonth)
        assertEquals(ymd(2026, 6, 25), period.startDateMillis)
        assertEquals(ymd(2026, 7, 25), period.endDateExclusiveMillis)
        assertEquals(ymd(2026, 7, 24), period.endDateInclusiveMillis)
        assertEquals("2026/06/25〜2026/07/24", period.periodRangeLabel)
        assertTrue(period.showsPeriodRange)
    }

    @Test
    fun forLabel_monthStartDay10_june2026() {
        val period = MonthlyPeriodCalculator.forLabel(2026, 6, 10)

        assertEquals(ymd(2026, 6, 10), period.startDateMillis)
        assertEquals(ymd(2026, 7, 10), period.endDateExclusiveMillis)
        assertEquals(ymd(2026, 7, 9), period.endDateInclusiveMillis)
    }

    @Test
    fun forLabel_februaryWithStartDay25() {
        val period = MonthlyPeriodCalculator.forLabel(2026, 2, 25)

        assertEquals(ymd(2026, 2, 25), period.startDateMillis)
        assertEquals(ymd(2026, 3, 25), period.endDateExclusiveMillis)
        assertEquals(28, period.dayCount)
    }

    @Test
    fun addLabelMonths_movesLabelMonth() {
        assertEquals(
            "2026-05",
            MonthlyPeriodCalculator.addLabelMonths("2026-06", -1)
        )
        assertEquals(
            "2026-07",
            MonthlyPeriodCalculator.addLabelMonths("2026-06", 1)
        )
    }

    @Test
    fun previousMonthPeriod_withStartDay25() {
        val june = MonthlyPeriodCalculator.forLabel(2026, 6, 25)
        val mayLabel = MonthlyPeriodCalculator.addLabelMonths(june.labelYearMonth, -1)
        val may = MonthlyPeriodCalculator.forLabel(mayLabel, 25)

        assertEquals("2026-05", may.labelYearMonth)
        assertEquals(ymd(2026, 5, 25), may.startDateMillis)
        assertEquals(ymd(2026, 6, 25), may.endDateExclusiveMillis)
        assertEquals(ymd(2026, 6, 24), may.endDateInclusiveMillis)
    }

    @Test
    fun periodContaining_assignsJuneLabel_whenOnJune26WithStartDay25() {
        val period = MonthlyPeriodCalculator.periodContaining(ymd(2026, 6, 26), 25)
        assertEquals("2026-06", period.labelYearMonth)
    }

    @Test
    fun periodContaining_assignsMayLabel_whenOnJune24WithStartDay25() {
        val period = MonthlyPeriodCalculator.periodContaining(ymd(2026, 6, 24), 25)
        assertEquals("2026-05", period.labelYearMonth)
    }

    @Test
    fun exportFileKey_includesLabelAndDateRange() {
        val period = MonthlyPeriodCalculator.forLabel(2026, 6, 25)
        assertEquals("2026-06_20260625-20260724", period.exportFileKey)
    }

    @Test
    fun sanitizeMonthStartDay_defaultsInvalidToOne() {
        assertEquals(1, MonthlyPeriodCalculator.sanitizeMonthStartDay(0))
        assertEquals(1, MonthlyPeriodCalculator.sanitizeMonthStartDay(31))
        assertEquals(1, MonthlyPeriodCalculator.sanitizeMonthStartDay(-3))
        assertEquals(25, MonthlyPeriodCalculator.sanitizeMonthStartDay(25))
    }

    @Test
    fun isInPeriod_respectsExclusiveEnd() {
        val period = MonthlyPeriodCalculator.forLabel(2026, 6, 25)
        assertTrue(MonthlyPeriodCalculator.isInPeriod(ymd(2026, 6, 25), period))
        assertTrue(MonthlyPeriodCalculator.isInPeriod(ymd(2026, 7, 24), period))
        assertFalse(MonthlyPeriodCalculator.isInPeriod(ymd(2026, 6, 24), period))
        assertFalse(MonthlyPeriodCalculator.isInPeriod(ymd(2026, 7, 25), period))
    }

    private fun ymd(year: Int, month: Int, day: Int): Long =
        DateUtils.startOfDay(
            Calendar.getInstance(Locale.JAPAN).apply {
                set(year, month - 1, day, 0, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        )
}
