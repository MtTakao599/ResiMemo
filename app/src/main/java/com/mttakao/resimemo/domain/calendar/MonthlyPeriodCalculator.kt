package com.mttakao.resimemo.domain.calendar

import com.mttakao.resimemo.util.DateUtils
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object MonthlyPeriodCalculator {

    const val MIN_MONTH_START_DAY = 1
    const val MAX_MONTH_START_DAY = 28
    const val DEFAULT_MONTH_START_DAY = 1

    private val locale = Locale.JAPAN
    private val slashDateFormat = SimpleDateFormat("yyyy/MM/dd", locale)
    private val compactDateFormat = SimpleDateFormat("yyyyMMdd", locale)

    fun sanitizeMonthStartDay(raw: Int): Int =
        if (raw in MIN_MONTH_START_DAY..MAX_MONTH_START_DAY) raw else DEFAULT_MONTH_START_DAY

    fun forLabel(labelYearMonth: String, monthStartDay: Int): MonthlyPeriod {
        val (year, month) = parseYearMonth(labelYearMonth)
        return forLabel(year, month, monthStartDay)
    }

    fun forLabel(year: Int, month: Int, monthStartDay: Int): MonthlyPeriod {
        val startDay = sanitizeMonthStartDay(monthStartDay)
        val label = formatYearMonth(year, month)
        val startDateMillis = if (startDay == DEFAULT_MONTH_START_DAY) {
            dayStart(year, month, DEFAULT_MONTH_START_DAY)
        } else {
            dayStart(year, month, startDay)
        }
        val endDateExclusiveMillis = if (startDay == DEFAULT_MONTH_START_DAY) {
            DateUtils.endOfMonth(startDateMillis)
        } else {
            addCalendarMonthsStart(startDateMillis, 1)
        }
        return MonthlyPeriod(
            labelYearMonth = label,
            labelYear = year,
            labelMonth = month,
            startDateMillis = startDateMillis,
            endDateExclusiveMillis = endDateExclusiveMillis,
            monthStartDay = startDay
        )
    }

    fun periodContaining(millis: Long, monthStartDay: Int): MonthlyPeriod {
        val startDay = sanitizeMonthStartDay(monthStartDay)
        val dayStartMillis = DateUtils.startOfDay(millis)
        if (startDay == DEFAULT_MONTH_START_DAY) {
            val cal = calendarAt(dayStartMillis)
            return forLabel(
                year = cal.get(Calendar.YEAR),
                month = cal.get(Calendar.MONTH) + 1,
                monthStartDay = startDay
            )
        }
        val cal = calendarAt(dayStartMillis)
        var year = cal.get(Calendar.YEAR)
        var month = cal.get(Calendar.MONTH) + 1
        val dayOfMonth = cal.get(Calendar.DAY_OF_MONTH)
        if (dayOfMonth < startDay) {
            val previous = addLabelMonths(year, month, -1)
            year = previous.first
            month = previous.second
        }
        return forLabel(year, month, startDay)
    }

    fun currentPeriod(monthStartDay: Int, nowMillis: Long = System.currentTimeMillis()): MonthlyPeriod =
        periodContaining(nowMillis, monthStartDay)

    fun addLabelMonths(labelYearMonth: String, delta: Int): String {
        val (year, month) = parseYearMonth(labelYearMonth)
        val shifted = addLabelMonths(year, month, delta)
        return formatYearMonth(shifted.first, shifted.second)
    }

    fun parseYearMonth(labelYearMonth: String): Pair<Int, Int> {
        val parts = labelYearMonth.split("-")
        require(parts.size == 2) { "Invalid labelYearMonth: $labelYearMonth" }
        return parts[0].toInt() to parts[1].toInt()
    }

    fun formatYearMonth(year: Int, month: Int): String =
        "%04d-%02d".format(locale, year, month)

    fun formatMonthLabel(year: Int, month: Int): String =
        "${year}年${month}月"

    fun formatPeriodRangeLabel(startInclusiveMillis: Long, endInclusiveMillis: Long): String =
        "${slashDateFormat.format(startInclusiveMillis)}〜${slashDateFormat.format(endInclusiveMillis)}"

    fun formatExportFileKey(period: MonthlyPeriod): String {
        val start = compactDateFormat.format(period.startDateMillis)
        val end = compactDateFormat.format(period.endDateInclusiveMillis)
        return "${period.labelYearMonth}_${start}-$end"
    }

    fun millisBeforeExclusiveEnd(endDateExclusiveMillis: Long): Long {
        val cal = calendarAt(endDateExclusiveMillis)
        cal.add(Calendar.DAY_OF_MONTH, -1)
        return cal.timeInMillis
    }

    fun daysBetween(startInclusiveMillis: Long, endExclusiveMillis: Long): Int {
        val diff = endExclusiveMillis - startInclusiveMillis
        require(diff >= 0) { "Invalid period range" }
        return (diff / 86_400_000L).toInt()
    }

    fun isInPeriod(millis: Long, period: MonthlyPeriod): Boolean {
        val dayStart = DateUtils.startOfDay(millis)
        return dayStart >= period.startDateMillis && dayStart < period.endDateExclusiveMillis
    }

    internal fun addLabelMonths(year: Int, month: Int, delta: Int): Pair<Int, Int> {
        val cal = Calendar.getInstance(locale).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, delta)
        }
        return cal.get(Calendar.YEAR) to (cal.get(Calendar.MONTH) + 1)
    }

    internal fun dayStart(year: Int, month: Int, dayOfMonth: Int): Long {
        val cal = Calendar.getInstance(locale).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, dayOfMonth)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    private fun addCalendarMonthsStart(startMillis: Long, deltaMonths: Int): Long {
        val cal = calendarAt(startMillis)
        cal.add(Calendar.MONTH, deltaMonths)
        return cal.timeInMillis
    }

    private fun calendarAt(millis: Long): Calendar =
        Calendar.getInstance(locale).apply { timeInMillis = millis }
}
