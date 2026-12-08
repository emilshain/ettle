package io.github.emilshain.ettle.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The heading over a run of expenses: "TODAY", "YESTERDAY", or "NOV 25, 2026 WED".
 *
 * The list used to head its sections with spans ("Earlier this year"), which say how long ago
 * something was but never when it was. A date does both, and the weekday is what people actually
 * remember an expense by — but the last two days read faster as the words for them than as the
 * date they stand for.
 */
object DateHeading {
    private val format = DateTimeFormatter.ofPattern("MMM d, yyyy EEE", Locale.ENGLISH)

    fun of(date: LocalDate, today: LocalDate = LocalDate.now()): String = when (date) {
        today -> "TODAY"
        today.minusDays(1) -> "YESTERDAY"
        else -> date.format(format).uppercase(Locale.ENGLISH)
    }

    /** The same two words for a card's own line, in sentence case, and a date otherwise. */
    fun short(date: LocalDate, today: LocalDate = LocalDate.now()): String = when (date) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> dateLabel(date)
    }

    /** [short] for a moment, read in the phone's own zone. */
    fun short(instant: Instant, zone: ZoneId = ZoneId.systemDefault()): String =
        short(instant.atZone(zone).toLocalDate())
}
