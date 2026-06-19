package com.mttakao.resimemo.domain.search

import com.mttakao.resimemo.domain.calendar.MonthlyPeriod
import com.mttakao.resimemo.domain.calendar.MonthlyPeriodCalculator
import com.mttakao.resimemo.util.DateUtils

data class SearchDateRange(
    val startMillis: Long,
    val endExclusiveMillis: Long
)

object SearchPeriodResolver {

    fun resolve(
        preset: SearchPeriodPreset,
        monthStartDay: Int,
        customStartMillis: Long? = null,
        customEndExclusiveMillis: Long? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): SearchDateRange? {
        return when (preset) {
            SearchPeriodPreset.ALL -> null
            SearchPeriodPreset.THIS_MONTH -> {
                val period = MonthlyPeriodCalculator.currentPeriod(monthStartDay, nowMillis)
                period.toRange()
            }
            SearchPeriodPreset.LAST_MONTH -> {
                val current = MonthlyPeriodCalculator.currentPeriod(monthStartDay, nowMillis)
                val lastLabel = MonthlyPeriodCalculator.addLabelMonths(current.labelYearMonth, -1)
                MonthlyPeriodCalculator.forLabel(lastLabel, monthStartDay).toRange()
            }
            SearchPeriodPreset.CUSTOM -> {
                val start = customStartMillis?.let(DateUtils::startOfDay)
                val end = customEndExclusiveMillis?.let { DateUtils.startOfDay(it) + 86_400_000L }
                    ?: customStartMillis?.let { DateUtils.startOfDay(it) + 86_400_000L }
                if (start == null || end == null) return null
                SearchDateRange(startMillis = start, endExclusiveMillis = end)
            }
        }
    }

    private fun MonthlyPeriod.toRange(): SearchDateRange =
        SearchDateRange(
            startMillis = startDateMillis,
            endExclusiveMillis = endDateExclusiveMillis
        )
}

object SearchMatcher {

    fun matchesKeyword(
        keyword: String,
        fields: List<String>,
        categoryPath: String
    ): Boolean {
        val trimmed = keyword.trim()
        if (trimmed.isEmpty()) return true
        val allFields = fields + categoryPath
        return allFields.any { field ->
            field.contains(trimmed, ignoreCase = true)
        }
    }

    fun likePattern(keyword: String): String {
        val escaped = keyword.trim()
            .replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_")
        return "%$escaped%"
    }
}
