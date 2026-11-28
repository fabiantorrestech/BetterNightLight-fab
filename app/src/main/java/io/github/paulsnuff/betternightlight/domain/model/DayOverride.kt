package io.github.paulsnuff.betternightlight.domain.model

import java.time.DayOfWeek

/**
 * Changes to the default schedule for one weekday. A null field means "use the default".
 *
 * A night belongs to the day it starts on: Friday's override covers Friday 22:00 to Saturday 06:00.
 */
data class DayOverride(
    /** Custom manual start time; set together with [manualEndTime]. Only used by the manual trigger. */
    val manualStartTime: TimeOfDay? = null,
    val manualEndTime: TimeOfDay? = null,
    /** Custom force-off: false = no force-off that night, true = force off at [offTime]. */
    val offEnabled: Boolean? = null,
    val offTime: TimeOfDay? = null,
) {
    val hasCustomTimes: Boolean get() = manualStartTime != null && manualEndTime != null

    val isEmpty: Boolean get() = !hasCustomTimes && offEnabled == null
}

/** The schedule that applies to the night starting on [day], with that day's override applied. */
fun AutomationSchedule.forNightOf(day: DayOfWeek): AutomationSchedule {
    val override = dayOverrides[day] ?: return this
    val customStart = override.manualStartTime
    val customEnd = override.manualEndTime
    val useCustomTimes = customStart != null && customEnd != null
    return copy(
        manualStartTime = if (useCustomTimes) customStart else manualStartTime,
        manualEndTime = if (useCustomTimes) customEnd else manualEndTime,
        offEnabled = override.offEnabled ?: offEnabled,
        offTime = if (override.offEnabled == true) override.offTime ?: offTime else offTime,
    )
}
