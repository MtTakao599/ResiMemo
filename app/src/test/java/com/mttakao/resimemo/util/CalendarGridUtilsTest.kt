package com.mttakao.resimemo.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar
import java.util.Locale

class CalendarGridUtilsTest {

    @Test
    fun mondayFirstLeadingBlankCount_june2026StartsOnMonday() {
        val monthStart = monthStart(2026, Calendar.JUNE)
        assertEquals(0, CalendarGridUtils.mondayFirstLeadingBlankCount(monthStart))
    }

    @Test
    fun mondayFirstLeadingBlankCount_may2026StartsWithSundayTrailingToSixBlanks() {
        val monthStart = monthStart(2026, Calendar.MAY)
        assertEquals(4, CalendarGridUtils.mondayFirstLeadingBlankCount(monthStart))
    }

    @Test
    fun buildMonthGrid_june2026_hasThirtyDaysAndMondayStart() {
        val monthStart = monthStart(2026, Calendar.JUNE)
        val grid = CalendarGridUtils.buildMonthGrid(monthStart)

        assertEquals(0, grid.take(7).count { it.dayOfMonth == null })
        assertEquals(1, grid.first { it.dayOfMonth != null }.dayOfMonth)
        assertEquals(30, grid.count { it.dayOfMonth != null })
        assertEquals(0, grid.size % 7)
    }

    @Test
    fun buildMonthGrid_may2026_hasLeadingBlanks() {
        val monthStart = monthStart(2026, Calendar.MAY)
        val grid = CalendarGridUtils.buildMonthGrid(monthStart)

        assertEquals(4, grid.take(7).count { it.dayOfMonth == null })
        assertEquals(31, grid.count { it.dayOfMonth != null })
    }

    @Test
    fun buildMonthGrid_paddingCellsHaveNullDayStart() {
        val monthStart = monthStart(2026, Calendar.MAY)
        val grid = CalendarGridUtils.buildMonthGrid(monthStart)
        assertNull(grid.first().dayStart)
    }

    @Test
    fun defaultSelectedDayForMonth_usesTodayWhenInMonth() {
        val monthStart = monthStart(2026, Calendar.JUNE)
        val june15 = dayMillis(2026, Calendar.JUNE, 15)
        assertEquals(
            DateUtils.startOfDay(june15),
            CalendarGridUtils.defaultSelectedDayForMonth(monthStart, june15)
        )
    }

    @Test
    fun defaultSelectedDayForMonth_usesFirstDayWhenTodayOutsideMonth() {
        val monthStart = monthStart(2026, Calendar.JUNE)
        val july1 = dayMillis(2026, Calendar.JULY, 1)
        assertEquals(monthStart, CalendarGridUtils.defaultSelectedDayForMonth(monthStart, july1))
    }

    private fun monthStart(year: Int, month: Int): Long =
        DateUtils.startOfMonth(dayMillis(year, month, 1))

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
