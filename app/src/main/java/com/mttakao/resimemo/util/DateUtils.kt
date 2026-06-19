package com.mttakao.resimemo.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object DateUtils {
    private val locale = Locale.JAPAN
    private val dateFormat = SimpleDateFormat("yyyy年M月d日(E)", locale)
    private val monthFormat = SimpleDateFormat("yyyy年M月", locale)
    private val dateLongFormat = SimpleDateFormat("yyyy年M月d日", locale)
    private val inputFormat = SimpleDateFormat("yyyy-MM-dd", locale)

    /** 年月日部分を抽出（曜日・時刻は無視して年月日から再計算する） */
    private val japaneseReceiptDatePattern = Regex("""(\d{4})\s*年\s*(\d{1,2})\s*月\s*(\d{1,2})\s*日""")

    fun startOfDay(millis: Long): Long {
        val cal = Calendar.getInstance(locale).apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun startOfMonth(millis: Long): Long {
        val cal = Calendar.getInstance(locale).apply {
            timeInMillis = millis
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun endOfMonth(millis: Long): Long {
        val cal = Calendar.getInstance(locale).apply {
            timeInMillis = startOfMonth(millis)
            add(Calendar.MONTH, 1)
        }
        return cal.timeInMillis
    }

    fun startOfToday(): Long = startOfDay(System.currentTimeMillis())

    fun endOfToday(): Long = startOfToday() + 86_400_000L

    fun formatDate(millis: Long): String = dateFormat.format(Date(millis))

    fun formatDateLong(millis: Long): String = dateLongFormat.format(Date(millis))

    fun formatMonth(millis: Long): String = monthFormat.format(Date(millis))

    fun formatMonthKey(millis: Long): String {
        val cal = Calendar.getInstance(locale).apply { timeInMillis = millis }
        return String.format(locale, "%04d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    fun formatInputDate(millis: Long): String = inputFormat.format(Date(millis))

    fun parseInputDate(text: String): Long? = runCatching {
        inputFormat.parse(text.trim())?.time?.let(::startOfDay)
    }.getOrNull()

    /**
     * OCR の表示日付を購入日（その日の 0:00）に変換する。
     * 曜日文字列は信用せず、年月日のみから再計算する。
     */
    fun parseJapaneseReceiptDate(text: String): Long? {
        val trimmed = text.trim()
        if (trimmed.isBlank()) return null

        val aiDateTimePatterns = listOf(
            SimpleDateFormat("yyyy-MM-dd HH:mm:ss", locale),
            SimpleDateFormat("yyyy-MM-dd HH:mm", locale),
            SimpleDateFormat("yyyy/MM/dd HH:mm", locale)
        )
        for (pattern in aiDateTimePatterns) {
            val parsed = runCatching { pattern.parse(trimmed)?.time }.getOrNull()
            if (parsed != null) return startOfDay(parsed)
        }

        val normalized = normalizeReceiptDateText(trimmed)
        if (normalized.isBlank()) return null

        japaneseReceiptDatePattern.find(normalized)?.let { match ->
            val (year, month, day) = match.destructured
            return dayStartFromYmd(year.toInt(), month.toInt(), day.toInt())
        }

        val legacyPatterns = listOf(
            SimpleDateFormat("yyyy/M/d", locale),
            SimpleDateFormat("yyyy-MM-dd", locale)
        )
        for (pattern in legacyPatterns) {
            val parsed = runCatching { pattern.parse(normalized)?.time }.getOrNull()
            if (parsed != null) return startOfDay(parsed)
        }
        return null
    }

    internal fun normalizeReceiptDateText(text: String): String =
        text.trim()
            .replace('（', '(')
            .replace('）', ')')
            .replace(Regex("\\s+"), "")

    internal fun dayStartFromYmd(year: Int, month: Int, day: Int): Long? = runCatching {
        Calendar.getInstance(locale).apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }.getOrNull()

    /** 購入日の表示（purchasedAt のみ。曜日は epoch から再計算） */
    fun formatPurchaseDate(purchasedAt: Long?): String {
        if (purchasedAt == null) return "未設定"
        return formatDate(startOfDay(purchasedAt))
    }

    /** 日別一覧のグループ化に使う日付。購入日を優先し、なければ作成日。 */
    fun receiptListDayStart(purchasedAt: Long?, createdAt: Long): Long =
        startOfDay(purchasedAt ?: createdAt)

    /**
     * OCR 結果から編集画面の初期日付文字列を決める。
     * dateDisplayText を最優先（OCR の purchasedAt が誤っている場合があるため）。
     */
    fun initialDateTextFromOcr(purchasedAt: Long?, dateDisplayText: String?): String {
        dateDisplayText?.let { parseJapaneseReceiptDate(it) }?.let { return formatInputDate(it) }
        purchasedAt?.let { return formatInputDate(startOfDay(it)) }
        return formatInputDate(System.currentTimeMillis())
    }

    /** AI補助JSON取り込み後の編集画面用。未設定なら空文字（ユーザー入力を促す）。 */
    fun initialDateTextForAiImport(purchasedAt: Long?, dateDisplayText: String?): String {
        purchasedAtMillisFromOcr(purchasedAt, dateDisplayText)?.let { return formatInputDate(it) }
        return ""
    }

    fun isFuturePurchaseDate(millis: Long): Boolean =
        startOfDay(millis) > startOfToday()

    /** OCR 結果から保存用 purchasedAt（日付のみ）を決める。 */
    fun purchasedAtMillisFromOcr(purchasedAt: Long?, dateDisplayText: String?): Long? {
        dateDisplayText?.let { parseJapaneseReceiptDate(it) }?.let { return it }
        return purchasedAt?.let { startOfDay(it) }
    }

    fun addMonths(millis: Long, delta: Int): Long {
        val cal = Calendar.getInstance(locale).apply {
            timeInMillis = millis
            add(Calendar.MONTH, delta)
        }
        return cal.timeInMillis
    }
}
