package com.mttakao.resimemo.util

import java.util.Calendar
import java.util.Locale

object CalendarGridUtils {
    val WEEKDAY_LABELS_MONDAY_FIRST = listOf("月", "火", "水", "木", "金", "土", "日")

    data class CalendarCell(
        val dayStart: Long?,
        val dayOfMonth: Int?
    )

    fun mondayFirstLeadingBlankCount(monthStart: Long): Int {
        val calendar = Calendar.getInstance(Locale.JAPAN).apply { timeInMillis = monthStart }
        val dayOfWeek = calendar.get(Calendar.DAY_OF_WEEK)
        return (dayOfWeek + 5) % 7
    }

    fun daysInMonth(monthStart: Long): Int {
        val calendar = Calendar.getInstance(Locale.JAPAN).apply { timeInMillis = monthStart }
        return calendar.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun dayStartForDayOfMonth(monthStart: Long, dayOfMonth: Int): Long {
        val calendar = Calendar.getInstance(Locale.JAPAN).apply {
            timeInMillis = monthStart
            set(Calendar.DAY_OF_MONTH, dayOfMonth)
        }
        return DateUtils.startOfDay(calendar.timeInMillis)
    }

    fun buildMonthGrid(monthStart: Long): List<CalendarCell> {
        val leading = mondayFirstLeadingBlankCount(monthStart)
        val days = daysInMonth(monthStart)
        val cells = mutableListOf<CalendarCell>()
        repeat(leading) { cells += CalendarCell(dayStart = null, dayOfMonth = null) }
        for (day in 1..days) {
            cells += CalendarCell(
                dayStart = dayStartForDayOfMonth(monthStart, day),
                dayOfMonth = day
            )
        }
        while (cells.size % 7 != 0) {
            cells += CalendarCell(dayStart = null, dayOfMonth = null)
        }
        return cells
    }

    fun defaultSelectedDayForMonth(monthStart: Long, nowMillis: Long = System.currentTimeMillis()): Long {
        val today = DateUtils.startOfDay(nowMillis)
        val monthEnd = DateUtils.endOfMonth(monthStart)
        return if (today in monthStart until monthEnd) today else monthStart
    }

    fun isToday(dayStart: Long, nowMillis: Long = System.currentTimeMillis()): Boolean =
        dayStart == DateUtils.startOfDay(nowMillis)
}
