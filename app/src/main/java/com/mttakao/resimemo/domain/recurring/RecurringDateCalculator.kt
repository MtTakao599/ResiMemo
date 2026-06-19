package com.mttakao.resimemo.domain.recurring

import com.mttakao.resimemo.domain.calendar.MonthlyPeriodCalculator
import com.mttakao.resimemo.util.DateUtils
import java.util.Calendar
import java.util.Locale

object RecurringDateCalculator {

    fun parseYearMonth(yearMonth: String): Pair<Int, Int> {
        val parts = yearMonth.split("-")
        require(parts.size == 2) { "Invalid yearMonth: $yearMonth" }
        return parts[0].toInt() to parts[1].toInt()
    }

    fun formatYearMonth(year: Int, month: Int): String =
        "%04d-%02d".format(year, month)

    fun currentYearMonth(
        monthStartDay: Int = MonthlyPeriodCalculator.DEFAULT_MONTH_START_DAY,
        nowMillis: Long = System.currentTimeMillis()
    ): String =
        MonthlyPeriodCalculator.currentPeriod(monthStartDay, nowMillis).labelYearMonth

    fun formatYearMonthFromMillis(monthStartMillis: Long): String {
        val cal = Calendar.getInstance(Locale.JAPAN).apply {
            timeInMillis = monthStartMillis
        }
        return formatYearMonth(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1
        )
    }

    /**
     * [dayOfMonth] は 1〜31。[yearMonth] の月に存在しない日は月末に丸める。
     */
    fun resolveDateForMonth(yearMonth: String, dayOfMonth: Int): Long {
        require(dayOfMonth in 1..31) { "dayOfMonth must be 1..31: $dayOfMonth" }
        val (year, month) = parseYearMonth(yearMonth)
        return resolveDateForMonth(year, month, dayOfMonth)
    }

    /**
     * 月の開始日設定を考慮し、[labelYearMonth] 期間内の発生日を返す。
     */
    fun resolveDateForPeriod(labelYearMonth: String, dayOfMonth: Int, monthStartDay: Int): Long {
        require(dayOfMonth in 1..31) { "dayOfMonth must be 1..31: $dayOfMonth" }
        val startDay = MonthlyPeriodCalculator.sanitizeMonthStartDay(monthStartDay)
        if (startDay == MonthlyPeriodCalculator.DEFAULT_MONTH_START_DAY) {
            return resolveDateForMonth(labelYearMonth, dayOfMonth)
        }
        val (year, month) = parseYearMonth(labelYearMonth)
        val (targetYear, targetMonth) = if (dayOfMonth >= startDay) {
            year to month
        } else {
            MonthlyPeriodCalculator.addLabelMonths(year, month, 1)
        }
        return resolveDateForMonth(targetYear, targetMonth, dayOfMonth)
    }

    fun resolveDateForMonth(year: Int, month: Int, dayOfMonth: Int): Long {
        require(dayOfMonth in 1..31) { "dayOfMonth must be 1..31: $dayOfMonth" }
        val cal = Calendar.getInstance(Locale.JAPAN).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val actualDay = minOf(dayOfMonth, maxDay)
        cal.set(Calendar.DAY_OF_MONTH, actualDay)
        return DateUtils.startOfDay(cal.timeInMillis)
    }
}
