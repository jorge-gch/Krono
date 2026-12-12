package com.krono.app.core.common

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object DateTimeFormatters {
    private val spanishLocale: Locale = Locale("es", "ES")

    val ISO_DATE: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    val ISO_TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.US)

    private val shortDateFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("d MMM", spanishLocale)
    private val fullDateFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", spanishLocale)
    private val mediumDateFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("d MMM yyyy", spanishLocale)
    private val monthYearFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("MMMM yyyy", spanishLocale)
    private val backupTimestampFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyyMMdd-HHmm", Locale.US)

    fun formatIsoDate(date: LocalDate): String = date.format(ISO_DATE)

    fun parseIsoDateOrNull(raw: String?): LocalDate? =
        raw?.takeIf { it.isNotBlank() }?.let { runCatching { LocalDate.parse(it, ISO_DATE) }.getOrNull() }

    fun formatIsoTime(time: LocalTime): String = time.format(ISO_TIME)

    fun parseIsoTimeOrNull(raw: String?): LocalTime? =
        raw?.takeIf { it.isNotBlank() }?.let { runCatching { LocalTime.parse(it, ISO_TIME) }.getOrNull() }

    fun formatShortDate(date: LocalDate): String = date.format(shortDateFormatter)

    fun formatFullDate(date: LocalDate): String =
        date.format(fullDateFormatter).replaceFirstChar { it.titlecase(spanishLocale) }

    fun formatMediumDate(date: LocalDate): String = date.format(mediumDateFormatter)

    fun formatMonthYear(yearMonth: YearMonth): String =
        yearMonth.format(monthYearFormatter).replaceFirstChar { it.titlecase(spanishLocale) }

    fun formatTime(time: LocalTime): String = time.format(ISO_TIME)

    fun formatDateTimeSummary(date: LocalDate, time: LocalTime?, today: LocalDate): String {
        val dateLabel = when (date) {
            today -> "Hoy"
            today.plusDays(1) -> "Mañana"
            today.minusDays(1) -> "Ayer"
            else -> if (date.year == today.year) formatShortDate(date) else formatMediumDate(date)
        }
        return if (time != null) "$dateLabel · ${formatTime(time)}" else dateLabel
    }

    fun formatBackupFilename(instant: Instant, zoneId: ZoneId): String {
        val stamp = instant.atZone(zoneId).format(backupTimestampFormatter)
        return "krono-backup-$stamp.json"
    }
}
