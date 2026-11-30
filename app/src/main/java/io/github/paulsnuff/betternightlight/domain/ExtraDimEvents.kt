package io.github.paulsnuff.betternightlight.domain

import io.github.paulsnuff.betternightlight.domain.model.ExtraDimSchedule
import io.github.paulsnuff.betternightlight.domain.model.TimeOfDay
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Fork: one scheduled Extra Dim switch. */
data class ExtraDimEvent(
    val at: LocalDateTime,
    val turnsOn: Boolean,
)

/** Days to look back: a week, plus one for an off time that falls on the next morning. */
private const val LOOKBACK_DAYS = 8L

/**
 * The most recent scheduled Extra Dim switch at or before [now], or null when no weekday has
 * an enabled time. The automation applies this event once, so manual changes in between stay.
 */
fun latestExtraDimEvent(
    schedule: ExtraDimSchedule,
    now: LocalDateTime,
): ExtraDimEvent? {
    if (!schedule.isScheduled) return null
    val today = now.toLocalDate()
    return (0L..LOOKBACK_DAYS)
        .flatMap { daysAgo -> eventsOfDay(schedule, today.minusDays(daysAgo)) }
        .filter { !it.at.isAfter(now) }
        // On a tie, the on switch wins (sorted after the off switch).
        .maxWithOrNull(compareBy<ExtraDimEvent> { it.at }.thenBy { it.turnsOn })
}

private fun eventsOfDay(
    schedule: ExtraDimSchedule,
    date: LocalDate,
): List<ExtraDimEvent> {
    val day = schedule.day(date.dayOfWeek)
    return buildList {
        if (day.onEnabled) {
            add(ExtraDimEvent(date.atTime(day.onTime.toLocalTime()), turnsOn = true))
        }
        if (day.offEnabled) {
            val offDate = if (day.offIsNextDay) date.plusDays(1) else date
            add(ExtraDimEvent(offDate.atTime(day.offTime.toLocalTime()), turnsOn = false))
        }
    }
}

private fun TimeOfDay.toLocalTime(): LocalTime = LocalTime.of(hour, minute)
