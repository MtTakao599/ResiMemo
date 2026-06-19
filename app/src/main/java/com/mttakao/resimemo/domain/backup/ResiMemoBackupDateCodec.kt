package com.mttakao.resimemo.domain.backup

import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

object ResiMemoBackupDateCodec {
    private val zoneId: ZoneId = ZoneId.systemDefault()

    fun formatEpochMillis(epochMillis: Long): String =
        Instant.ofEpochMilli(epochMillis).atZone(zoneId).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)

    fun formatEpochMillisOrNull(epochMillis: Long?): String? =
        epochMillis?.let(::formatEpochMillis)

    fun parseToEpochMillis(value: String): Long? {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) return null
        return try {
            OffsetDateTime.parse(trimmed, DateTimeFormatter.ISO_OFFSET_DATE_TIME)
                .toInstant()
                .toEpochMilli()
        } catch (_: DateTimeParseException) {
            try {
                LocalDate.parse(trimmed, DateTimeFormatter.ISO_LOCAL_DATE)
                    .atStartOfDay(zoneId)
                    .toInstant()
                    .toEpochMilli()
            } catch (_: DateTimeParseException) {
                null
            }
        }
    }

    fun formatPreviewDateTime(exportedAt: String): String {
        val epoch = parseToEpochMillis(exportedAt) ?: return exportedAt
        return Instant.ofEpochMilli(epoch)
            .atZone(zoneId)
            .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
    }
}
