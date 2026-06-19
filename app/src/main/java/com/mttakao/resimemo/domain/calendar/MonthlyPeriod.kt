package com.mttakao.resimemo.domain.calendar

/**
 * 家計簿の月別集計期間。
 *
 * @param labelYearMonth 画面上の「2026年6月」に対応する YYYY-MM
 * @param startDateMillis 期間開始日 0:00（含む）
 * @param endDateExclusiveMillis 期間終了の翌日 0:00（含まない）。DB クエリの end と一致
 */
data class MonthlyPeriod(
    val labelYearMonth: String,
    val labelYear: Int,
    val labelMonth: Int,
    val startDateMillis: Long,
    val endDateExclusiveMillis: Long,
    val monthStartDay: Int
) {
    val endDateInclusiveMillis: Long
        get() = MonthlyPeriodCalculator.millisBeforeExclusiveEnd(endDateExclusiveMillis)

    val dayCount: Int
        get() = MonthlyPeriodCalculator.daysBetween(startDateMillis, endDateExclusiveMillis)

    val monthLabel: String
        get() = MonthlyPeriodCalculator.formatMonthLabel(labelYear, labelMonth)

    val periodRangeLabel: String
        get() = MonthlyPeriodCalculator.formatPeriodRangeLabel(startDateMillis, endDateInclusiveMillis)

    val exportFileKey: String
        get() = MonthlyPeriodCalculator.formatExportFileKey(this)

    /** Excel 出力用ファイル名サフィックス（月開始日1日のときは YYYY-MM のみ） */
    val excelExportFileNameSuffix: String
        get() = if (monthStartDay == MonthlyPeriodCalculator.DEFAULT_MONTH_START_DAY) {
            labelYearMonth
        } else {
            exportFileKey
        }

    val showsPeriodRange: Boolean
        get() = monthStartDay != MonthlyPeriodCalculator.DEFAULT_MONTH_START_DAY
}
