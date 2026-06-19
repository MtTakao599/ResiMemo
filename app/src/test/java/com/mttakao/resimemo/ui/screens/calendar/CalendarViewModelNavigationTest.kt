package com.mttakao.resimemo.ui.screens.calendar

import com.mttakao.resimemo.util.CalendarGridUtils
import com.mttakao.resimemo.util.DateUtils
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.Locale

class CalendarViewModelNavigationTest {

    @Test
    fun previousMonth_changesTargetMonth() {
        val june = DateUtils.startOfMonth(dayMillis(2026, Calendar.JUNE, 10))
        val previous = DateUtils.addMonths(june, -1)
        assertEquals("2026-05", DateUtils.formatMonthKey(previous))
    }

    @Test
    fun nextMonth_changesTargetMonth() {
        val june = DateUtils.startOfMonth(dayMillis(2026, Calendar.JUNE, 10))
        val next = DateUtils.addMonths(june, 1)
        assertEquals("2026-07", DateUtils.formatMonthKey(next))
    }

    @Test
    fun monthChange_resetsSelectedDayToDefault() {
        val july = DateUtils.startOfMonth(dayMillis(2026, Calendar.JULY, 1))
        val selected = CalendarGridUtils.defaultSelectedDayForMonth(july, dayMillis(2026, Calendar.JUNE, 15))
        assertEquals(july, selected)
    }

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
