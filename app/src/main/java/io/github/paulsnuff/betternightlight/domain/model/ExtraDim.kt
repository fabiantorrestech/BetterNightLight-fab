package io.github.paulsnuff.betternightlight.domain.model

import java.time.DayOfWeek

const val EXTRA_DIM_LEVEL_MIN = 0
const val EXTRA_DIM_LEVEL_MAX = 100

/**
 * Fork: one weekday's Extra Dim times. Each time can be switched on or off by itself.
 * The off time happens on the same weekday, except when it is not after an enabled on time:
 * then it happens the next morning (Mon on 22:00, off 06:00 = off Tue 06:00).
 */
data class ExtraDimDay(
    val onEnabled: Boolean = false,
    val onTime: TimeOfDay = TimeOfDay.of(22, 0),
    val offEnabled: Boolean = false,
    val offTime: TimeOfDay = TimeOfDay.of(6, 0),
) {
    val offIsNextDay: Boolean get() = onEnabled && offTime.minutes <= onTime.minutes

    val isScheduled: Boolean get() = onEnabled || offEnabled
}

/**
 * Fork: when the automation switches Android's Extra Dim on and off, per weekday.
 * [level] is Android's `reduce_bright_colors_level` (0 = weakest, 100 = strongest) for every day.
 */
data class ExtraDimSchedule(
    val days: Map<DayOfWeek, ExtraDimDay> = emptyMap(),
    val level: Int = EXTRA_DIM_LEVEL_MAX,
) {
    fun day(day: DayOfWeek): ExtraDimDay = days[day] ?: ExtraDimDay()

    val isScheduled: Boolean get() = days.values.any { it.isScheduled }
}
