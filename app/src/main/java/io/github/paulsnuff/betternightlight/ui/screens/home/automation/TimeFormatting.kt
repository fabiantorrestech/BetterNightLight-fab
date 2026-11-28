package io.github.paulsnuff.betternightlight.ui.screens.home.automation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.paulsnuff.betternightlight.domain.SunTimesCalculator
import io.github.paulsnuff.betternightlight.domain.SunTimesInfo
import io.github.paulsnuff.betternightlight.domain.currentDateFlow
import io.github.paulsnuff.betternightlight.ui.components.LocalTimeFormat
import io.github.paulsnuff.betternightlight.ui.components.formatClockTime
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

@Composable
internal fun rememberSunTimes(
    latitude: Double?,
    longitude: Double?,
): SunTimesInfo? {
    val today by currentDateFlow().collectAsStateWithLifecycle(LocalDate.now())
    val zone = remember { ZoneId.systemDefault() }
    return remember(latitude, longitude, today, zone) {
        if (latitude != null && longitude != null) {
            SunTimesCalculator.compute(latitude, longitude, today, zone)
        } else {
            null
        }
    }
}

@Composable
internal fun formatTime(
    hour: Int,
    minute: Int,
): String = formatClockTime(hour, minute, LocalTimeFormat.current)

@Composable
internal fun formatSunTime(
    dateTime: ZonedDateTime?,
    unavailable: String,
): String {
    val format = LocalTimeFormat.current
    return dateTime?.let { formatClockTime(it.hour, it.minute, format) } ?: unavailable
}

internal fun formatCoordinate(value: Double): String = String.format(Locale.US, "%.2f", value)
