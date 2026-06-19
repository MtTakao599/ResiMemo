package com.mttakao.resimemo.domain.recurring

import com.mttakao.resimemo.util.DateUtils
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.Locale

class RecurringDateCalculatorTest {

    @Test
    fun resolveDateForMonth_usesRequestedDay() {
        val millis = RecurringDateCalculator.resolveDateForMonth("2026-06", 25)
        val cal = Calendar.getInstance(Locale.JAPAN).apply { timeInMillis = millis }
        assertEquals(2026, cal.get(Calendar.YEAR))
        assertEquals(Calendar.JUNE, cal.get(Calendar.MONTH))
        assertEquals(25, cal.get(Calendar.DAY_OF_MONTH))
    }

    @Test
    fun resolveDateForMonth_clampsDay31InFebruary() {
        val millis = RecurringDateCalculator.resolveDateForMonth("2026-02", 31)
        val cal = Calendar.getInstance(Locale.JAPAN).apply { timeInMillis = millis }
        assertEquals(2026, cal.get(Calendar.YEAR))
        assertEquals(Calendar.FEBRUARY, cal.get(Calendar.MONTH))
        assertEquals(28, cal.get(Calendar.DAY_OF_MONTH))
        assertEquals(DateUtils.startOfDay(millis), millis)
    }

    @Test
    fun resolveDateForMonth_clampsDay31InLeapFebruary() {
        val millis = RecurringDateCalculator.resolveDateForMonth("2028-02", 31)
        val cal = Calendar.getInstance(Locale.JAPAN).apply { timeInMillis = millis }
        assertEquals(29, cal.get(Calendar.DAY_OF_MONTH))
    }

    @Test
    fun formatYearMonthFromMillis_matchesKey() {
        val juneStart = RecurringDateCalculator.resolveDateForMonth("2026-06", 1)
        assertEquals("2026-06", RecurringDateCalculator.formatYearMonthFromMillis(juneStart))
    }

    @Test
    fun resolveDateForPeriod_withStartDay25_placesEarlyDayInNextCalendarMonth() {
        val millis = RecurringDateCalculator.resolveDateForPeriod("2026-06", 5, 25)
        val cal = Calendar.getInstance(Locale.JAPAN).apply { timeInMillis = millis }
        assertEquals(Calendar.JULY, cal.get(Calendar.MONTH))
        assertEquals(5, cal.get(Calendar.DAY_OF_MONTH))
    }

    @Test
    fun resolveDateForPeriod_withStartDay25_keepsLateDayInLabelMonth() {
        val millis = RecurringDateCalculator.resolveDateForPeriod("2026-06", 25, 25)
        val cal = Calendar.getInstance(Locale.JAPAN).apply { timeInMillis = millis }
        assertEquals(Calendar.JUNE, cal.get(Calendar.MONTH))
        assertEquals(25, cal.get(Calendar.DAY_OF_MONTH))
    }

    @Test
    fun currentYearMonth_usesLabelMonthForCustomPeriod() {
        val june24 = dayMillis(2026, Calendar.JUNE, 24)
        assertEquals("2026-05", RecurringDateCalculator.currentYearMonth(25, june24))
        val june25 = dayMillis(2026, Calendar.JUNE, 25)
        assertEquals("2026-06", RecurringDateCalculator.currentYearMonth(25, june25))
    }

    private fun dayMillis(year: Int, month: Int, day: Int): Long =
        Calendar.getInstance(Locale.JAPAN).apply {
            set(year, month, day, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
}
