package com.mttakao.resimemo.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.util.Calendar
import java.util.Locale

class DateUtilsTest {

    @Test
    fun initialDateTextForAiImport_returnsEmptyWhenMissing() {
        assertEquals("", DateUtils.initialDateTextForAiImport(null, null))
    }

    @Test
    fun initialDateTextForAiImport_formatsParsedDate() {
        val result = DateUtils.initialDateTextForAiImport(
            purchasedAt = null,
            dateDisplayText = "2026-06-14 11:35"
        )
        assertEquals("2026-06-14", result)
    }

    @Test
    fun initialDateTextFromOcr_prefersDateDisplayTextOverPurchasedAt() {
        val wrongPurchasedAt = calendarMillis(2026, Calendar.JUNE, 13)

        val result = DateUtils.initialDateTextFromOcr(
            purchasedAt = wrongPurchasedAt,
            dateDisplayText = "2026年6月7日(日)"
        )

        assertEquals("2026-06-07", result)
    }

    @Test
    fun parseJapaneseReceiptDate_parsesFullReceiptLineWithTime() {
        val parsed = DateUtils.parseJapaneseReceiptDate("2026年6月7日（日曜日）14時09分")

        assertNotNull(parsed)
        assertEquals("2026-06-07", DateUtils.formatInputDate(parsed!!))
    }

    @Test
    fun parseJapaneseReceiptDate_parsesVariantsWithoutSpaces() {
        val samples = listOf(
            "2026年6月7日(日曜日)14時09分",
            "2026年 6月 7日（日曜日）14時09分",
            "2026年6月7日（日）14時09分",
            "2026年6月7日（曜日）14時09分"
        )
        for (sample in samples) {
            val parsed = DateUtils.parseJapaneseReceiptDate(sample)
            assertNotNull("failed for: $sample", parsed)
            assertEquals("failed for: $sample", "2026-06-07", DateUtils.formatInputDate(parsed!!))
        }
    }

    @Test
    fun purchasedAtMillisFromOcr_returnsDayStartFromDateDisplayText() {
        val millis = DateUtils.purchasedAtMillisFromOcr(
            purchasedAt = calendarMillis(2026, Calendar.JUNE, 13),
            dateDisplayText = "2026年6月7日（日曜日）14時09分"
        )

        assertNotNull(millis)
        assertEquals("2026-06-07", DateUtils.formatInputDate(millis!!))
    }

    @Test
    fun formatPurchaseDate_recalculatesWeekdayFromPurchasedAt() {
        val june7 = DateUtils.dayStartFromYmd(2026, 6, 7)!!

        assertEquals("2026年6月7日(日)", DateUtils.formatPurchaseDate(june7))
    }

    @Test
    fun formatPurchaseDate_showsUnsetWhenNull() {
        assertEquals("未設定", DateUtils.formatPurchaseDate(null))
    }

    @Test
    fun receiptListDayStart_usesPurchasedAtWhenPresent() {
        val purchasedAt = calendarMillis(2026, Calendar.JUNE, 7)
        val createdAt = calendarMillis(2026, Calendar.JUNE, 13)

        assertEquals(
            DateUtils.startOfDay(purchasedAt),
            DateUtils.receiptListDayStart(purchasedAt, createdAt)
        )
    }

    @Test
    fun receiptListDayStart_fallsBackToCreatedAtWhenPurchasedAtMissing() {
        val createdAt = calendarMillis(2026, Calendar.JUNE, 13)

        assertEquals(
            DateUtils.startOfDay(createdAt),
            DateUtils.receiptListDayStart(null, createdAt)
        )
    }

    private fun calendarMillis(year: Int, month: Int, day: Int): Long {
        return Calendar.getInstance(Locale.JAPAN).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
}
