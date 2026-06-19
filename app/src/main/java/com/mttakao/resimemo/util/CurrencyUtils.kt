package com.mttakao.resimemo.util

import java.text.NumberFormat
import java.util.Locale

object CurrencyUtils {
    private val yenFormat = NumberFormat.getNumberInstance(Locale.JAPAN)

    fun formatYen(amount: Int): String =
        if (amount < 0) {
            "-¥${yenFormat.format(-amount)}"
        } else {
            "¥${yenFormat.format(amount)}"
        }

    fun formatSignedYen(amount: Int): String =
        when {
            amount > 0 -> "+${formatYen(amount)}"
            else -> formatYen(amount)
        }

    /** カレンダーセル向けの短い金額表示（¥なし） */
    fun formatCalendarCompact(amount: Int, isIncome: Boolean = false): String {
        val formatted = yenFormat.format(kotlin.math.abs(amount))
        return when {
            isIncome -> "+$formatted"
            amount < 0 -> "-$formatted"
            else -> formatted
        }
    }

    fun parseYen(text: String): Int? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return null
        val normalized = trimmed
            .replace('−', '-')
            .replace('－', '-')
            .replace('△', '-')
            .replace("¥", "")
            .replace("￥", "")
            .replace(",", "")
            .replace("，", "")
            .replace(" ", "")
            .replace("\u00A0", "")
        val negative = normalized.startsWith("-")
        val unsigned = normalized.removePrefix("-")
        val digits = unsigned.replace(Regex("""[^0-9]"""), "")
        if (digits.isEmpty()) return null
        val magnitude = digits.toLongOrNull() ?: return null
        if (magnitude > Int.MAX_VALUE) return null
        val signed = if (negative) -magnitude else magnitude
        return signed.toInt()
    }
}
