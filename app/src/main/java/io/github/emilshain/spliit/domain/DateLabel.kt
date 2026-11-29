package io.github.emilshain.spliit.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * A date as a person reads it: "Nov 24, 2026", in the phone's own format.
 *
 * A list's day heading is a different job — a fixed shape for a place in a list — and lives in
 * [DateHeading]. This is one date inside a sentence, so it follows the reader's locale.
 */
fun dateLabel(date: LocalDate): String =
    DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(Locale.getDefault()).format(date)

/**
 * When something happened — a group was created, a change was recorded — in the person's own
 * time zone.
 *
 * A moment is not a day: somebody west of UTC who created a group at 23:00 local is on the
 * previous UTC day, and the date they should read is theirs, not the server's.
 */
fun dateLabel(instant: Instant): String =
    dateLabel(instant.atZone(ZoneId.systemDefault()).toLocalDate())

/**
 * An expense's date, which is a calendar day carried as midnight UTC rather than a moment.
 *
 * Read in UTC, exactly as [CalendarDay.dayOf] reads it — reading it in the device zone is what
 * used to show every expense west of UTC as the day before.
 */
fun expenseDateLabel(instant: Instant): String = dateLabel(CalendarDay.dayOf(instant))
