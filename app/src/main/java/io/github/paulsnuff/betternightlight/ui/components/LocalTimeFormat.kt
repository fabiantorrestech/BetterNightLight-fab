package io.github.paulsnuff.betternightlight.ui.components

import androidx.compose.runtime.staticCompositionLocalOf
import io.github.paulsnuff.betternightlight.data.TimeFormat
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The user's chosen clock style, provided once at the app root. */
val LocalTimeFormat = staticCompositionLocalOf { TimeFormat.TWENTY_FOUR_HOUR }

/** "21:05" for 24-hour, "9:05 PM" for 12-hour. */
fun formatClockTime(
    hour: Int,
    minute: Int,
    format: TimeFormat,
    locale: Locale = Locale.getDefault(),
): String =
    when (format) {
        TimeFormat.TWENTY_FOUR_HOUR -> String.format(locale, "%02d:%02d", hour, minute)
        TimeFormat.TWELVE_HOUR ->
            LocalTime.of(hour, minute).format(DateTimeFormatter.ofPattern("h:mm a", locale))
    }

/** Hour-only label for the timeline: "12" / "24" for 24-hour, "12 PM" / "12 AM" for 12-hour. */
fun formatTimelineHour(
    hour: Int,
    format: TimeFormat,
    locale: Locale = Locale.getDefault(),
): String =
    when (format) {
        TimeFormat.TWENTY_FOUR_HOUR -> if (hour == 0) "24" else hour.toString()
        TimeFormat.TWELVE_HOUR ->
            LocalTime.of(hour, 0).format(DateTimeFormatter.ofPattern("h a", locale))
    }
